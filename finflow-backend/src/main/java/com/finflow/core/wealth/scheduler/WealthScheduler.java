package com.finflow.core.wealth.scheduler;

import com.finflow.core.family.domain.User;
import com.finflow.core.family.repository.UserRepository;
import com.finflow.core.notification.service.EmailService;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.domain.PersonalLiability;
import com.finflow.core.wealth.domain.SavingsReminder;
import com.finflow.core.wealth.enums.ReminderFrequency;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import com.finflow.core.wealth.repository.PersonalLiabilityRepository;
import com.finflow.core.wealth.repository.SavingsReminderRepository;
import com.finflow.core.wealth.service.WealthAssetService;
import com.finflow.core.wealth.service.WealthReminderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class WealthScheduler {
    static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SavingsReminderRepository reminderRepository;
    private final PersonalAssetRepository assetRepository;
    private final PersonalLiabilityRepository liabilityRepository;
    private final UserRepository userRepository;
    private final WealthReminderService reminderService;
    private final WealthAssetService assetService;
    private final EmailService emailService;

    @Scheduled(cron = "0 */5 * * * *", zone = "Asia/Ho_Chi_Minh")
    public void scheduledSavingsReminders() {
        ZonedDateTime now = ZonedDateTime.now(VIETNAM_ZONE);
        runSavingsReminders(now.toLocalDate(), now.toLocalTime());
    }

    @Scheduled(cron = "0 */5 * * * *", zone = "Asia/Ho_Chi_Minh")
    public void scheduledLiabilityDueReminders() {
        ZonedDateTime now = ZonedDateTime.now(VIETNAM_ZONE);
        runLiabilityDueReminders(now.toLocalDate(), now.toLocalTime());
    }

    @Scheduled(cron = "0 30 8 * * *", zone = "Asia/Ho_Chi_Minh")
    public void scheduledMaturityReminders() {
        runMaturityReminders(LocalDate.now(VIETNAM_ZONE));
    }

    @Scheduled(cron = "0 55 23 L * *", zone = "Asia/Ho_Chi_Minh")
    public void scheduledMonthlySnapshots() {
        runMonthlyNetWorthSnapshots();
    }

    public void runSavingsReminders(LocalDate today) {
        runSavingsReminders(today, LocalTime.of(23, 59));
    }

    public void runSavingsReminders(LocalDate today, LocalTime nowTime) {
        List<SavingsReminder> active = reminderRepository.findByEnabledTrue();
        for (SavingsReminder reminder : active) {
            if (today.equals(reminder.getLastSentDate())) {
                continue;
            }
            if (nowTime.isBefore(parseReminderTime(reminder.getReminderTime()))) {
                continue;
            }
            boolean matches = (reminder.getFrequency() == ReminderFrequency.MONTHLY
                    && reminder.getDayOfMonth() != null
                    && reminder.getDayOfMonth() == today.getDayOfMonth())
                    || (reminder.getFrequency() == ReminderFrequency.WEEKLY
                    && reminder.getDayOfWeek() != null
                    && reminder.getDayOfWeek() == today.getDayOfWeek().getValue())
                    || (reminder.getFrequency() == ReminderFrequency.ONCE
                    && reminder.getSpecificDate() != null
                    && reminder.getSpecificDate().equals(today));
            if (!matches) {
                continue;
            }
            userRepository.findById(reminder.getUserId()).ifPresent(user -> {
                try {
                    reminderService.sendReminderEmail(user, reminder, false);
                    reminder.setLastSentDate(today);
                    if (reminder.getFrequency() == ReminderFrequency.ONCE) {
                        reminder.setEnabled(false);
                    }
                    reminderRepository.save(reminder);
                } catch (Exception ex) {
                    log.error("Lỗi gửi email nhắc lịch cho user {}: {}", user.getEmail(), ex.getMessage());
                }
            });
        }
    }

    public void runLiabilityDueReminders(LocalDate today) {
        runLiabilityDueReminders(today, LocalTime.of(23, 59));
    }

    public void runLiabilityDueReminders(LocalDate today, LocalTime nowTime) {
        if (liabilityRepository == null) {
            return;
        }
        List<PersonalLiability> liabilities = liabilityRepository.findByRemindByEmailTrueAndDueDayOfMonthIsNotNull();
        for (PersonalLiability liability : liabilities) {
            if (liability.getRemainingBalance() == null || liability.getRemainingBalance().signum() <= 0) {
                continue;
            }
            if (nowTime.isBefore(parseReminderTime(liability.getReminderTime()))) {
                continue;
            }
            LocalDate nextDue = computeNextDueDate(today, liability.getDueDayOfMonth());
            long daysUntilDue = ChronoUnit.DAYS.between(today, nextDue);
            int leadDays = liability.getRemindDaysBefore() != null ? Math.max(0, liability.getRemindDaysBefore()) : 3;

            if (daysUntilDue > leadDays) {
                continue;
            }
            if (nextDue.equals(liability.getLastDueReminderDate())) {
                continue;
            }

            userRepository.findById(liability.getUserId()).ifPresent(user -> {
                try {
                    sendLiabilityDueEmail(user, liability, nextDue, daysUntilDue);
                    liability.setLastDueReminderDate(nextDue);
                    liabilityRepository.save(liability);
                } catch (Exception ex) {
                    log.error("Lỗi gửi email nhắc nợ cho user {}: {}", user.getEmail(), ex.getMessage());
                }
            });
        }
    }

    public void runMaturityReminders(LocalDate today) {
        LocalDate targetMaturity = today.plusDays(7);
        List<PersonalAsset> maturingAssets = assetRepository.findByArchivedFalseAndMaturityDate(targetMaturity);
        for (PersonalAsset asset : maturingAssets) {
            if (targetMaturity.equals(asset.getMaturityReminderSentForDate())) {
                continue;
            }
            userRepository.findById(asset.getUserId()).ifPresent(user -> {
                try {
                    sendMaturityEmail(user, asset, targetMaturity);
                    asset.setMaturityReminderSentForDate(targetMaturity);
                    assetRepository.save(asset);
                } catch (Exception ex) {
                    log.error("Lỗi gửi email nhắc đáo hạn cho user {}: {}", user.getEmail(), ex.getMessage());
                }
            });
        }
    }

    public void runMonthlyNetWorthSnapshots() {
        List<UUID> userIds = assetRepository.findDistinctActiveUserIds();
        for (UUID userId : userIds) {
            try {
                assetService.refreshSnapshot(userId);
            } catch (Exception ex) {
                log.error("Lỗi chụp NetWorthSnapshot cuối tháng cho user {}: {}", userId, ex.getMessage());
            }
        }
    }

    static LocalDate computeNextDueDate(LocalDate today, int dueDay) {
        int clamped = Math.min(Math.max(dueDay, 1), YearMonth.from(today).lengthOfMonth());
        LocalDate candidate = today.withDayOfMonth(clamped);
        if (candidate.isBefore(today)) {
            YearMonth nextMonth = YearMonth.from(today).plusMonths(1);
            candidate = nextMonth.atDay(Math.min(Math.max(dueDay, 1), nextMonth.lengthOfMonth()));
        }
        return candidate;
    }

    private void sendLiabilityDueEmail(User user, PersonalLiability liability, LocalDate dueDate, long daysUntilDue) {
        String formattedDate = dueDate.format(DATE_FORMATTER);
        String timingText = daysUntilDue == 0 ? "hôm nay" : "sau " + daysUntilDue + " ngày";
        String subject = "FinFlow | Nhắc hạn trả nợ (" + timingText + "): " + liability.getName();
        String paymentText = liability.getMonthlyPayment() != null && liability.getMonthlyPayment().signum() > 0
                ? formatVnd(liability.getMonthlyPayment())
                : formatVnd(liability.getRemainingBalance());
        String balanceText = formatVnd(liability.getRemainingBalance());
        String link = emailService.buildAppLink("/wealth/assets");
        String cta = link != null
                ? "<div style=\"margin:20px 0 0;\"><a href=\"" + link + "\" style=\"display:inline-block;padding:12px 20px;background-color:#1b7352;color:#ffffff;text-decoration:none;border-radius:10px;font-size:14px;font-weight:600;\">Mở Khoản nợ để ghi nhận đã trả</a></div>"
                : "";
        String body = """
                <!DOCTYPE html>
                <html lang="vi"><body style="margin:0;padding:24px;background-color:#f6f5f0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#172420;">
                <div style="max-width:540px;margin:0 auto;background-color:#ffffff;border:1px solid #d9dfd9;border-radius:14px;overflow:hidden;">
                  <div style="background-color:#15241f;padding:22px 26px;color:#f6f5f0;">
                    <p style="margin:0;font-size:13px;color:#9eb5ab;">FinFlow | Nhắc hạn thanh toán nợ</p>
                    <h1 style="margin:8px 0 0;font-size:20px;color:#ffffff;">%s đến hạn %s</h1>
                  </div>
                  <div style="padding:26px;">
                    <p style="margin:0 0 14px;font-size:15px;">Chào <b>%s</b>,</p>
                    <p style="margin:0 0 16px;font-size:14px;line-height:1.6;color:#354741;">
                      Khoản nợ <b>%s</b> đến hạn thanh toán vào ngày <b>%s</b> (%s). Nhớ thanh toán đúng hạn để tránh phí phạt và lãi quá hạn nha.
                    </p>
                    <table style="width:100%%;border-collapse:collapse;background-color:#f2f6f3;border:1px solid #d9dfd9;border-radius:10px;">
                      <tr><td style="padding:10px 16px;font-size:13px;color:#556b63;">Cần trả kỳ này</td><td style="padding:10px 16px;font-size:14px;font-weight:700;color:#1b7352;text-align:right;">%s</td></tr>
                      <tr><td style="padding:10px 16px;font-size:13px;color:#556b63;">Tổng dư nợ còn lại</td><td style="padding:10px 16px;font-size:14px;font-weight:600;color:#172420;text-align:right;">%s</td></tr>
                    </table>
                    %s
                  </div>
                </div>
                </body></html>
                """.formatted(
                liability.getName(), timingText, user.getFullName(),
                liability.getName(), formattedDate, timingText,
                paymentText, balanceText, cta
        );
        emailService.sendEmail(user.getEmail(), subject, body);
    }

    private void sendMaturityEmail(User user, PersonalAsset asset, LocalDate maturityDate) {
        String formattedDate = maturityDate.format(DATE_FORMATTER);
        String subject = "FinFlow | Sắp đáo hạn sau 7 ngày: " + asset.getName();
        String link = emailService.buildAppLink("/wealth/assets");
        String cta = link != null
                ? "<div style=\"margin:20px 0 0;\"><a href=\"" + link + "\" style=\"display:inline-block;padding:12px 20px;background-color:#1b7352;color:#ffffff;text-decoration:none;border-radius:10px;font-size:14px;font-weight:600;\">Kiểm tra danh mục tài sản</a></div>"
                : "";
        String body = """
                <!DOCTYPE html>
                <html lang="vi"><body style="margin:0;padding:24px;background-color:#f6f5f0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#172420;">
                <div style="max-width:540px;margin:0 auto;background-color:#ffffff;border:1px solid #d9dfd9;border-radius:14px;overflow:hidden;">
                  <div style="background-color:#15241f;padding:22px 26px;color:#f6f5f0;">
                    <p style="margin:0;font-size:13px;color:#9eb5ab;">FinFlow | Cảnh báo đáo hạn</p>
                    <h1 style="margin:8px 0 0;font-size:20px;color:#ffffff;">%s sắp đáo hạn</h1>
                  </div>
                  <div style="padding:26px;">
                    <p style="margin:0 0 14px;font-size:15px;">Chào <b>%s</b>,</p>
                    <p style="margin:0 0 16px;font-size:14px;line-height:1.6;color:#354741;">
                      Tài sản <b>%s</b> sẽ đến hạn vào ngày <b>%s</b> (còn 7 ngày nữa). Hãy kiểm tra lãi suất tái tục hoặc phương án tái đầu tư phù hợp nha.
                    </p>
                    %s
                  </div>
                </div>
                </body></html>
                """.formatted(asset.getName(), user.getFullName(), asset.getName(), formattedDate, cta);
        emailService.sendEmail(user.getEmail(), subject, body);
    }

    static LocalTime parseReminderTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return LocalTime.of(8, 0);
        }
        try {
            return LocalTime.parse(raw.trim());
        } catch (Exception ex) {
            return LocalTime.of(8, 0);
        }
    }

    private static String formatVnd(BigDecimal amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        return nf.format(amount) + " ₫";
    }
}
