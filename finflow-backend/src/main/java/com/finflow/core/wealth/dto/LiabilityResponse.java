package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.LiabilityType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
public class LiabilityResponse {
    private UUID id;
    private String name;
    private String lender;
    private LiabilityType liabilityType;
    private BigDecimal remainingBalance;
    private BigDecimal annualInterestRate;
    private BigDecimal monthlyPayment;
    private Integer dueDayOfMonth;
    private boolean remindByEmail;
    private Integer remindDaysBefore;
    private String reminderTime;
    private LocalDate endDate;
    private String notes;
}
