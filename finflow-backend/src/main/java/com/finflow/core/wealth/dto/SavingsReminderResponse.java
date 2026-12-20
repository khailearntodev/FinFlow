package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.ReminderCategory;
import com.finflow.core.wealth.enums.ReminderFrequency;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
public class SavingsReminderResponse {
    private UUID id;
    private String title;
    private ReminderCategory category;
    private BigDecimal targetAmount;
    private ReminderFrequency frequency;
    private Integer dayOfMonth;
    private Integer dayOfWeek;
    private LocalDate specificDate;
    private String customMessage;
    private String reminderTime;
    private boolean enabled;
    private LocalDate lastSentDate;
}
