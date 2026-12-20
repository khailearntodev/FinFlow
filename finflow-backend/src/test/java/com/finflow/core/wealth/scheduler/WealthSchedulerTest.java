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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WealthSchedulerTest {

    @Mock
    private SavingsReminderRepository reminderRepository;
    @Mock
    private PersonalAssetRepository assetRepository;
    @Mock
    private PersonalLiabilityRepository liabilityRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private WealthReminderService reminderService;
    @Mock
    private WealthAssetService assetService;
    @Mock
    private EmailService emailService;

    @InjectMocks
    private WealthScheduler scheduler;

    @Test
    @DisplayName("runSavingsReminders sends email on matching dayOfMonth and skips already-sent reminder")
    void runSavingsReminders_matchesDayAndDeduplicates() {
        LocalDate today = LocalDate.of(2026, 12, 10);
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("owner@gmail.com").fullName("A").build();

        SavingsReminder due = SavingsReminder.builder()
                .id(UUID.randomUUID()).userId(userId).title("Góp lương").frequency(ReminderFrequency.MONTHLY)
                .dayOfMonth(10).enabled(true).lastSentDate(null).build();
        SavingsReminder alreadySent = SavingsReminder.builder()
                .id(UUID.randomUUID()).userId(userId).title("Đã gửi").frequency(ReminderFrequency.MONTHLY)
                .dayOfMonth(10).enabled(true).lastSentDate(today).build();

        when(reminderRepository.findByEnabledTrue()).thenReturn(List.of(due, alreadySent));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        scheduler.runSavingsReminders(today);

        verify(reminderService).sendReminderEmail(user, due, false);
        verify(reminderService, never()).sendReminderEmail(user, alreadySent, false);
        assertThat(due.getLastSentDate()).isEqualTo(today);
        verify(reminderRepository).save(due);
    }

    @Test
    @DisplayName("runMaturityReminders emails user 7 days before maturity and marks maturityReminderSentForDate")
    void runMaturityReminders_sendsAtSevenDaysBefore() {
        LocalDate today = LocalDate.of(2026, 12, 10);
        LocalDate target = today.plusDays(7);
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("owner@gmail.com").fullName("A").build();
        PersonalAsset savings = PersonalAsset.builder()
                .id(UUID.randomUUID()).userId(userId).name("Sổ MB 12T").maturityDate(target).build();

        when(assetRepository.findByArchivedFalseAndMaturityDate(target)).thenReturn(List.of(savings));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(emailService.buildAppLink("/wealth/assets")).thenReturn("https://finflow.app/wealth/assets");

        scheduler.runMaturityReminders(today);

        verify(emailService).sendEmail(eq("owner@gmail.com"), anyString(), anyString());
        assertThat(savings.getMaturityReminderSentForDate()).isEqualTo(target);
        verify(assetRepository).save(savings);
    }

    @Test
    @DisplayName("runMonthlyNetWorthSnapshots refreshes snapshots for all distinct active users")
    void runMonthlySnapshots_refreshesAllUsers() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        when(assetRepository.findDistinctActiveUserIds()).thenReturn(List.of(u1, u2));

        scheduler.runMonthlyNetWorthSnapshots();

        verify(assetService).refreshSnapshot(u1);
        verify(assetService).refreshSnapshot(u2);
    }

    @Test
    @DisplayName("runSavingsReminders sends ONCE reminder on specificDate and automatically disables it")
    void runSavingsReminders_onceDisablesAfterSend() {
        LocalDate today = LocalDate.of(2026, 12, 20);
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("owner@gmail.com").fullName("A").build();

        SavingsReminder once = SavingsReminder.builder()
                .id(UUID.randomUUID()).userId(userId).title("Đóng bảo hiểm năm")
                .frequency(ReminderFrequency.ONCE).specificDate(today).enabled(true).build();

        when(reminderRepository.findByEnabledTrue()).thenReturn(List.of(once));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        scheduler.runSavingsReminders(today);

        verify(reminderService).sendReminderEmail(user, once, false);
        assertThat(once.getLastSentDate()).isEqualTo(today);
        assertThat(once.isEnabled()).isFalse();
        verify(reminderRepository).save(once);
    }

    @Test
    @DisplayName("runLiabilityDueReminders emails within lead days, skips paid-off and already-reminded debts")
    void runLiabilityDueReminders_sendsOncePerCycleAndSkipsZeroBalance() {
        LocalDate today = LocalDate.of(2026, 12, 12);
        LocalDate dueDate = LocalDate.of(2026, 12, 15);
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("owner@gmail.com").fullName("A").build();

        PersonalLiability dueSoon = PersonalLiability.builder()
                .id(UUID.randomUUID()).userId(userId).name("Thẻ tín dụng VCB")
                .remainingBalance(new BigDecimal("8000000"))
                .monthlyPayment(new BigDecimal("2000000"))
                .dueDayOfMonth(15).remindByEmail(true).remindDaysBefore(3).build();
        PersonalLiability alreadyReminded = PersonalLiability.builder()
                .id(UUID.randomUUID()).userId(userId).name("Đã nhắc rồi")
                .remainingBalance(new BigDecimal("5000000"))
                .dueDayOfMonth(15).remindByEmail(true).remindDaysBefore(3)
                .lastDueReminderDate(dueDate).build();
        PersonalLiability paidOff = PersonalLiability.builder()
                .id(UUID.randomUUID()).userId(userId).name("Đã trả xong")
                .remainingBalance(BigDecimal.ZERO)
                .dueDayOfMonth(15).remindByEmail(true).remindDaysBefore(3).build();

        when(liabilityRepository.findByRemindByEmailTrueAndDueDayOfMonthIsNotNull())
                .thenReturn(List.of(dueSoon, alreadyReminded, paidOff));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(emailService.buildAppLink("/wealth/assets")).thenReturn("https://finflow.app/wealth/assets");

        scheduler.runLiabilityDueReminders(today);

        verify(emailService).sendEmail(eq("owner@gmail.com"), anyString(), anyString());
        assertThat(dueSoon.getLastDueReminderDate()).isEqualTo(dueDate);
        verify(liabilityRepository).save(dueSoon);
        verify(liabilityRepository, never()).save(alreadyReminded);
        verify(liabilityRepository, never()).save(paidOff);
    }

    @Test
    @DisplayName("runSavingsReminders waits until user-configured reminderTime before sending")
    void runSavingsReminders_respectsCustomReminderTime() {
        LocalDate today = LocalDate.of(2026, 12, 20);
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("owner@gmail.com").fullName("A").build();

        SavingsReminder evening = SavingsReminder.builder()
                .id(UUID.randomUUID()).userId(userId).title("Tổng kết tối")
                .frequency(ReminderFrequency.MONTHLY).dayOfMonth(20)
                .reminderTime("20:30").enabled(true).build();

        when(reminderRepository.findByEnabledTrue()).thenReturn(List.of(evening));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        // 08:00 is before 20:30 -> must NOT send yet
        scheduler.runSavingsReminders(today, LocalTime.of(8, 0));
        verify(reminderService, never()).sendReminderEmail(user, evening, false);

        // 20:35 is at/after 20:30 -> sends once
        scheduler.runSavingsReminders(today, LocalTime.of(20, 35));
        verify(reminderService).sendReminderEmail(user, evening, false);
        assertThat(evening.getLastSentDate()).isEqualTo(today);
    }
}
