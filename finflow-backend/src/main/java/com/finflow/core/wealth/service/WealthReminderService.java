package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.notification.service.EmailService;
import com.finflow.core.wealth.domain.SavingsReminder;
import com.finflow.core.wealth.dto.SavingsReminderRequest;
import com.finflow.core.wealth.dto.SavingsReminderResponse;
import com.finflow.core.wealth.enums.ReminderCategory;
import com.finflow.core.wealth.enums.ReminderFrequency;
import com.finflow.core.wealth.repository.SavingsReminderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WealthReminderService {
    private final SavingsReminderRepository reminderRepository;
    private final EmailService emailService;

    @Transactional(readOnly = true)
    public List<SavingsReminderResponse> listReminders(User user) {
        return reminderRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public SavingsReminderResponse createReminder(User user, SavingsReminderRequest request) {
        SavingsReminder reminder = SavingsReminder.builder().userId(user.getId()).build();
        applyRequest(reminder, request);
        return toResponse(reminderRepository.save(reminder));
    }

    @Transactional
    public SavingsReminderResponse updateReminder(User user, UUID id, SavingsReminderRequest request) {
        SavingsReminder reminder = reminderRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new WealthException("Hong tìm thấy lịch nhắc này đâu ròi!"));
        applyRequest(reminder, request);
        return toResponse(reminderRepository.save(reminder));
    }

    @Transactional
    public void deleteReminder(User user, UUID id) {
        SavingsReminder reminder = reminderRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new WealthException("Hong tìm thấy lịch nhắc này đâu ròi!"));
        reminderRepository.delete(reminder);
    }

    @Transactional(readOnly = true)
    public void sendTestReminder(User user, UUID id) {
        SavingsReminder reminder = reminderRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new WealthException("Hong tìm thấy lịch nhắc này đâu ròi!"));
        sendReminderEmail(user, reminder, true);
    }

    public void sendReminderEmail(User user, SavingsReminder reminder, boolean isTest) {
        ReminderCategory category = reminder.getCategory() != null ? reminder.getCategory() : ReminderCategory.SAVINGS;
        String prefix = isTest ? "[Thử nghiệm] " : "";
        String categoryLabel = categoryLabel(category);
        String subject = prefix + "FinFlow | " + categoryLabel + ": " + reminder.getTitle();
        String amountText = reminder.getTargetAmount() != null && reminder.getTargetAmount().signum() > 0
                ? formatVnd(reminder.getTargetAmount())
                : "Theo kế hoạch của bạn";

        String customNoteHtml = (reminder.getCustomMessage() != null && !reminder.getCustomMessage().isBlank())
                ? "<div style=\"margin:14px 0 0;padding:12px 16px;background-color:#faf9f4;border-left:3px solid #1b7352;font-size:14px;line-height:1.6;color:#172420;\">"
                  + escapeHtml(reminder.getCustomMessage().trim()) + "</div>"
                : "";

        String link = emailService.buildAppLink("/wealth/assets");
        String ctaHtml = link != null
                ? "<div style=\"margin:20px 0 0;\"><a href=\"" + link + "\" style=\"display:inline-block;padding:12px 20px;background-color:#1b7352;color:#ffffff;text-decoration:none;border-radius:10px;font-size:14px;font-weight:600;\">Mở FinFlow để cập nhật</a></div>"
                : "";

        String body = """
                <!DOCTYPE html>
                <html lang="vi"><body style="margin:0;padding:24px;background-color:#f6f5f0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#172420;">
                <div style="max-width:540px;margin:0 auto;background-color:#ffffff;border:1px solid #d9dfd9;border-radius:14px;overflow:hidden;">
                  <div style="background-color:#15241f;padding:22px 26px;color:#f6f5f0;">
                    <p style="margin:0;font-size:13px;color:#9eb5ab;">FinFlow | %s</p>
                    <h1 style="margin:8px 0 0;font-size:20px;color:#ffffff;">%s</h1>
                  </div>
                  <div style="padding:26px;">
                    <p style="margin:0 0 14px;font-size:15px;">Chào <b>%s</b>,</p>
                    <p style="margin:0 0 16px;font-size:14px;line-height:1.6;color:#354741;">%s</p>
                    <table style="width:100%%;border-collapse:collapse;background-color:#f2f6f3;border:1px solid #d9dfd9;border-radius:10px;">
                      <tr><td style="padding:12px 16px;font-size:13px;color:#556b63;">Số tiền dự kiến</td><td style="padding:12px 16px;font-size:14px;font-weight:700;color:#1b7352;text-align:right;">%s</td></tr>
                    </table>
                    %s
                    %s
                  </div>
                </div>
                </body></html>
                """.formatted(
                escapeHtml(categoryLabel),
                escapeHtml(reminder.getTitle()),
                escapeHtml(user.getFullName()),
                categoryIntro(category),
                amountText,
                customNoteHtml,
                ctaHtml
        );

        emailService.sendEmail(user.getEmail(), subject, body);
    }

    private void applyRequest(SavingsReminder reminder, SavingsReminderRequest request) {
        if (request.getFrequency() == ReminderFrequency.MONTHLY) {
            Integer dom = request.getDayOfMonth();
            if (dom == null || dom < 1 || dom > 28) {
                throw new WealthException("Lịch nhắc hàng tháng cần chọn ngày từ 1 đến 28 nha!");
            }
            reminder.setDayOfMonth(dom);
            reminder.setDayOfWeek(null);
            reminder.setSpecificDate(null);
        } else if (request.getFrequency() == ReminderFrequency.WEEKLY) {
            Integer dow = request.getDayOfWeek();
            if (dow == null || dow < 1 || dow > 7) {
                throw new WealthException("Lịch nhắc hàng tuần cần chọn thứ từ Thứ 2 (1) đến Chủ nhật (7) nha!");
            }
            reminder.setDayOfWeek(dow);
            reminder.setDayOfMonth(null);
            reminder.setSpecificDate(null);
        } else if (request.getFrequency() == ReminderFrequency.ONCE) {
            if (request.getSpecificDate() == null) {
                throw new WealthException("Lịch nhắc một lần cần chọn ngày gửi cụ thể nha!");
            }
            reminder.setSpecificDate(request.getSpecificDate());
            reminder.setDayOfMonth(null);
            reminder.setDayOfWeek(null);
        } else {
            throw new WealthException("Chọn tần suất nhắc hợp lệ nha!");
        }

        reminder.setTitle(request.getTitle().trim());
        reminder.setCategory(request.getCategory() != null ? request.getCategory() : ReminderCategory.SAVINGS);
        reminder.setFrequency(request.getFrequency());
        reminder.setTargetAmount(request.getTargetAmount() != null
                ? request.getTargetAmount().setScale(2, RoundingMode.HALF_UP)
                : null);
        reminder.setCustomMessage(request.getCustomMessage() != null && !request.getCustomMessage().isBlank()
                ? request.getCustomMessage().trim()
                : null);
        reminder.setReminderTime(normalizeTime(request.getReminderTime()));
        reminder.setEnabled(request.getEnabled() == null || request.getEnabled());
    }

    private SavingsReminderResponse toResponse(SavingsReminder reminder) {
        return SavingsReminderResponse.builder()
                .id(reminder.getId())
                .title(reminder.getTitle())
                .category(reminder.getCategory() != null ? reminder.getCategory() : ReminderCategory.SAVINGS)
                .targetAmount(reminder.getTargetAmount())
                .frequency(reminder.getFrequency())
                .dayOfMonth(reminder.getDayOfMonth())
                .dayOfWeek(reminder.getDayOfWeek())
                .specificDate(reminder.getSpecificDate())
                .customMessage(reminder.getCustomMessage())
                .reminderTime(reminder.getReminderTime() != null ? reminder.getReminderTime() : "08:00")
                .enabled(reminder.isEnabled())
                .lastSentDate(reminder.getLastSentDate())
                .build();
    }

    private static String categoryLabel(ReminderCategory category) {
        return switch (category) {
            case SAVINGS -> "Nhắc tiết kiệm định kỳ";
            case DEBT -> "Nhắc trả nợ / thẻ tín dụng";
            case INVESTMENT -> "Nhắc đầu tư định kỳ (DCA)";
            case CUSTOM -> "Nhắc nhở tài chính";
        };
    }

    private static String categoryIntro(ReminderCategory category) {
        return switch (category) {
            case SAVINGS -> "Đến lịch tích lũy định kỳ của bạn rồi! Đừng quên trích một phần thu nhập vào tài sản để duy trì thói quen tích sản đều đặn nhé.";
            case DEBT -> "Đến lịch thanh toán khoản nợ / thẻ tín dụng bạn đã đặt. Kiểm tra và thanh toán đúng hạn để tránh lãi phạt nha.";
            case INVESTMENT -> "Đến ngày giải ngân định kỳ (DCA) theo kế hoạch đầu tư của bạn. Kỷ luật đều đặn là chìa khóa tăng trưởng dài hạn.";
            case CUSTOM -> "Bạn có một lịch nhắc tài chính cá nhân đến hẹn hôm nay. Kiểm tra nội dung bên dưới và cập nhật lên FinFlow nha.";
        };
    }

    private static String escapeHtml(String input) {
        if (input == null) return "";
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static String normalizeTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return "08:00";
        }
        String trimmed = raw.trim();
        if (!trimmed.matches("^([01]\\d|2[0-3]):[0-5]\\d$")) {
            throw new WealthException("Giờ nhắc cần đúng định dạng HH:mm (VD: 08:00, 20:30) nha!");
        }
        return trimmed;
    }

    private static String formatVnd(BigDecimal amount) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        return nf.format(amount) + " ₫";
    }
}
