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
public class PinChangeRequest {
    @NotBlank(message = "Nhập mã khóa cũ giúp mình nha!")
    @Pattern(regexp = "^\\d{6}$", message = "Mã khóa cũ phải gồm đúng 6 chữ số nha!")
    private String oldPin;

    @NotBlank(message = "Nhập mã khóa mới 6 số giúp mình nha!")
    @Pattern(regexp = "^\\d{6}$", message = "Mã khóa mới phải gồm đúng 6 chữ số nha!")
    private String newPin;
}
