package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.GoalStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialGoalRequest {
    @NotBlank(message = "Đặt tên cho mục tiêu tài chính nha!")
    @Size(max = 120, message = "Tên mục tiêu tối đa 120 ký tự nha!")
    private String name;

    @NotNull(message = "Nhập số tiền mục tiêu giúp mình nha!")
    @DecimalMin(value = "1", message = "Số tiền mục tiêu phải lớn hơn 0 nha!")
    private BigDecimal targetAmount;

    @DecimalMin(value = "0", message = "Số tiền đã tích lũy không được âm nha!")
    private BigDecimal currentSavedAmount;

    @DecimalMin(value = "0", message = "Mức góp hàng tháng không được âm nha!")
    private BigDecimal monthlyContribution;

    private LocalDate targetDate;
    private List<UUID> linkedAssetIds;
    private GoalStatus status;
}
