package com.finflow.core.wealth.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LiabilityPaymentRequest {
    @NotNull(message = "Nhập số tiền đã trả giúp mình nha!")
    @DecimalMin(value = "1", message = "Số tiền trả phải lớn hơn 0 nha!")
    private BigDecimal amount;
}
