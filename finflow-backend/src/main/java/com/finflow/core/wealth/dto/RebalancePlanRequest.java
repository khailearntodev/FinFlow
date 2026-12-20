package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetAllocationGroup;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RebalancePlanRequest {
    @NotNull(message = "Nhập số tiền dự kiến nạp thêm giúp mình nha!")
    @DecimalMin(value = "0", message = "Số tiền nạp thêm không được âm nha!")
    private BigDecimal newCash;
}
