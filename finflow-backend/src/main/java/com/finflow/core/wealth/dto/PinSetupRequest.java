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
public class PinSetupRequest {
    @NotBlank(message = "Nhập mã khóa 6 số giúp mình nha!")
    @Pattern(regexp = "^\\d{6}$", message = "Mã khóa phải gồm đúng 6 chữ số nha!")
    private String pin;

    private Integer autoLockMinutes;
}
