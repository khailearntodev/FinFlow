package com.finflow.core.wealth.domain;

import com.finflow.core.wealth.enums.LiabilityType;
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
@Table(name = "wealth_liabilities", indexes = {
        @Index(name = "idx_wealth_liabilities_user", columnList = "user_id")
})
public class PersonalLiability {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "lender", length = 100)
    private String lender;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "liability_type", nullable = false, length = 30)
    private LiabilityType liabilityType = LiabilityType.OTHER;

    @Column(name = "remaining_balance", nullable = false, precision = 18, scale = 2)
    private BigDecimal remainingBalance;

    @Column(name = "annual_interest_rate", precision = 7, scale = 3)
    private BigDecimal annualInterestRate;

    @Column(name = "monthly_payment", precision = 15, scale = 2)
    private BigDecimal monthlyPayment;

    @Column(name = "due_day_of_month")
    private Integer dueDayOfMonth;

    @Builder.Default
    @Column(name = "remind_by_email", nullable = false)
    private boolean remindByEmail = true;

    @Builder.Default
    @Column(name = "remind_days_before")
    private Integer remindDaysBefore = 3;

    @Builder.Default
    @Column(name = "reminder_time", length = 5)
    private String reminderTime = "08:00";

    @Column(name = "last_due_reminder_date")
    private LocalDate lastDueReminderDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "notes", length = 500)
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private ZonedDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private ZonedDateTime updatedAt;
}
