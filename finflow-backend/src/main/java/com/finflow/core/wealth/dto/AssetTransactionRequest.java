package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.AssetTransactionType;
import jakarta.validation.constraints.DecimalMin;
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
public class AssetTransactionRequest {
    @NotNull(message = "Chọn loại thao tác giúp mình nha!")
    private AssetTransactionType type;

    /** Nạp/Rút/Lãi: số tiền biến động. Cập nhật giá trị: giá trị mới của tài sản. */
    @NotNull(message = "Nhập số tiền giúp mình nha!")
    @DecimalMin(value = "0", message = "Số tiền không được âm nha!")
    private BigDecimal amount;

    /** Tùy chọn: số lượng mua thêm (DEPOSIT) hoặc bán bớt (WITHDRAW) cho tài sản có số lượng. */
    @DecimalMin(value = "0", message = "Số lượng thay đổi không được âm nha!")
    private BigDecimal quantityDelta;

    private LocalDate transactionDate;

    @Size(max = 500, message = "Ghi chú tối đa 500 ký tự nha!")
    private String note;
}
