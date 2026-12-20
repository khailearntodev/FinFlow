package com.finflow.core.wealth.domain;

import com.finflow.core.wealth.enums.ReminderCategory;
import com.finflow.core.wealth.enums.ReminderFrequency;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "wealth_reminders", indexes = {
        @Index(name = "idx_wealth_reminders_user", columnList = "user_id")
})
public class SavingsReminder {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 20)
    private ReminderCategory category = ReminderCategory.SAVINGS;

    @Column(name = "target_amount", precision = 15, scale = 2)
    private BigDecimal targetAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequency", nullable = false, length = 20)
    private ReminderFrequency frequency;

    /** 1..28 cho lịch hàng tháng. */
    @Column(name = "day_of_month")
    private Integer dayOfMonth;

    /** 1 (Thứ 2) .. 7 (Chủ nhật) cho lịch hàng tuần. */
    @Column(name = "day_of_week")
    private Integer dayOfWeek;

    /** Ngày cụ thể cho lịch nhắc 1 lần (ONCE). */
    @Column(name = "specific_date")
    private LocalDate specificDate;

    /** Nội dung lời nhắc riêng do người dùng tự soạn. */
    @Column(name = "custom_message", length = 500)
    private String customMessage;

    /** Giờ gửi nhắc nhở theo giờ VN (HH:mm), mặc định 08:00. */
    @Builder.Default
    @Column(name = "reminder_time", length = 5)
    private String reminderTime = "08:00";

    @Builder.Default
    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "last_sent_date")
    private LocalDate lastSentDate;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private ZonedDateTime updatedAt;
}
