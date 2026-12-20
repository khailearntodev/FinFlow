package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectionRequest {
    @Min(value = 0, message = "Số năm dự phóng phải từ 0 trở lên nha!")
    @Max(value = 30, message = "Dự phóng tối đa 30 năm thôi nha!")
    @Builder.Default
    private int years = 10;

    @DecimalMin(value = "0", message = "Số tiền góp thêm hàng tháng không được âm nha!")
    @Builder.Default
    private BigDecimal extraMonthlyContribution = BigDecimal.ZERO;

    @DecimalMin(value = "0", message = "Lạm phát không được âm nha!")
    @DecimalMax(value = "25", message = "Lạm phát tối đa 25%/năm nha!")
    @Builder.Default
    private BigDecimal inflationRate = new BigDecimal("4.0");

    /** Cho phép người dùng ghi đè tỷ suất sinh lời kỳ vọng (%/năm) theo từng loại tài sản. */
    private Map<AssetType, BigDecimal> customReturns;
}
