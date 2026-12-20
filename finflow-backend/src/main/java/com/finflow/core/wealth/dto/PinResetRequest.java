package com.finflow.core.wealth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PinResetRequest {
    @NotBlank(message = "Nhập mật khẩu tài khoản để xác nhận giúp mình nha!")
    private String accountPassword;

    /** Để trống hoặc null nếu muốn tắt hẳn mã khóa; nhập 6 số nếu muốn đặt mã mới. */
    @Pattern(regexp = "^\\d{6}$", message = "Mã khóa mới phải gồm đúng 6 chữ số nha!")
    private String newPin;
}
