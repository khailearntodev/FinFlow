package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.LiabilityType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class LiabilityRequest {
    @NotBlank(message = "Đặt tên cho khoản nợ giúp mình nha!")
    @Size(max = 120, message = "Tên khoản nợ tối đa 120 ký tự nha!")
    private String name;

    @Size(max = 100, message = "Tên bên cho vay tối đa 100 ký tự nha!")
    private String lender;

    private LiabilityType liabilityType;

    @NotNull(message = "Nhập dư nợ còn lại giúp mình nha!")
    @DecimalMin(value = "0", message = "Dư nợ không được âm nha!")
    private BigDecimal remainingBalance;

    @DecimalMin(value = "0", message = "Lãi suất không được âm nha!")
    @DecimalMax(value = "100", message = "Lãi suất tối đa 100%/năm nha!")
    private BigDecimal annualInterestRate;

    @DecimalMin(value = "0", message = "Số tiền trả hàng tháng không được âm nha!")
    private BigDecimal monthlyPayment;

    @Min(value = 1, message = "Ngày đến hạn từ 1 đến 28 nha!")
    @Max(value = 28, message = "Ngày đến hạn từ 1 đến 28 nha!")
    private Integer dueDayOfMonth;

    private Boolean remindByEmail;

    @Min(value = 0, message = "Số ngày nhắc trước từ 0 đến 14 ngày nha!")
    @Max(value = 14, message = "Số ngày nhắc trước từ 0 đến 14 ngày nha!")
    private Integer remindDaysBefore;

    @jakarta.validation.constraints.Pattern(
            regexp = "^([01]\\d|2[0-3]):[0-5]\\d$",
            message = "Giờ nhắc cần đúng định dạng HH:mm (VD: 08:00, 20:30) nha!"
    )
    private String reminderTime;

    private LocalDate endDate;

    @Size(max = 500, message = "Ghi chú tối đa 500 ký tự nha!")
    private String notes;
}
