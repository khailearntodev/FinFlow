package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetAllocationGroup;
import jakarta.validation.constraints.DecimalMin;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskProfileRequest {
    /** 7 đáp án trắc nghiệm (mỗi câu điểm từ 0 đến 4). Có thể null nếu chỉ cập nhật tỷ trọng mục tiêu hoặc chi tiêu nền. */
    private List<Integer> answers;

    /** Tỷ trọng mục tiêu tùy chỉnh cho 4 trụ cột (tổng phải bằng 100). */
    private Map<AssetAllocationGroup, BigDecimal> customTargetAllocation;

    @DecimalMin(value = "0", message = "Mức chi tiêu nền không được âm nha!")
    private BigDecimal monthlyExpenseBaseline;
}
