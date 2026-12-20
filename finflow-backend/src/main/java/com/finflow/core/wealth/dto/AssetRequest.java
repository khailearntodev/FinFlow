package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.enums.LiquidityLevel;
import jakarta.validation.constraints.DecimalMax;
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

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssetRequest {
    @NotBlank(message = "Đặt tên cho tài sản nha, để trống hong được đâu!")
    @Size(max = 120, message = "Tên tài sản dài quá ròi, tối đa 120 ký tự thôi nha!")
    private String name;

    @NotNull(message = "Chọn loại tài sản giúp mình nha!")
    private AssetType assetType;

    @Size(max = 100, message = "Nơi lưu giữ tối đa 100 ký tự nha!")
    private String institution;

    @Size(max = 20, message = "Mã tài sản tối đa 20 ký tự nha!")
    private String symbol;

    @DecimalMin(value = "0", message = "Số lượng không được âm nha!")
    private BigDecimal quantity;

    @Size(max = 20, message = "Đơn vị tối đa 20 ký tự nha!")
    private String unit;

    @DecimalMin(value = "0", message = "Đơn giá không được âm nha!")
    private BigDecimal unitPrice;

    @DecimalMin(value = "0", message = "Giá vốn không được âm nha!")
    private BigDecimal costBasis;

    @NotNull(message = "Nhập giá trị hiện tại của tài sản giúp mình nha!")
    @DecimalMin(value = "0", message = "Giá trị hiện tại không được âm nha!")
    private BigDecimal currentValue;

    @DecimalMin(value = "0", message = "Lãi suất không được âm nha!")
    @DecimalMax(value = "100", message = "Lãi suất tối đa 100%/năm thôi nha!")
    private BigDecimal annualInterestRate;

    @DecimalMin(value = "-100", message = "Tỷ suất kỳ vọng thấp nhất là -100% nha!")
    @DecimalMax(value = "1000", message = "Tỷ suất kỳ vọng cao quá ròi nha!")
    private BigDecimal expectedReturnRate;

    @DecimalMin(value = "0", message = "Khoản góp hàng tháng không được âm nha!")
    private BigDecimal monthlyContribution;

    private LiquidityLevel liquidityLevel;

    private Integer termMonths;
    private LocalDate startDate;
    private LocalDate maturityDate;
    private Boolean autoRenew;

    @Size(max = 500, message = "Ghi chú tối đa 500 ký tự nha!")
    private String notes;
}
