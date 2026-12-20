package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.ReminderCategory;
import com.finflow.core.wealth.enums.ReminderFrequency;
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
public class SavingsReminderRequest {
    @NotBlank(message = "Đặt tiêu đề cho lịch nhắc giúp mình nha!")
    @Size(max = 120, message = "Tiêu đề tối đa 120 ký tự nha!")
    private String title;

    private ReminderCategory category;

    @DecimalMin(value = "0", message = "Số tiền mục tiêu không được âm nha!")
    private BigDecimal targetAmount;

    @NotNull(message = "Chọn tần suất nhắc giúp mình nha!")
    private ReminderFrequency frequency;

    private Integer dayOfMonth;
    private Integer dayOfWeek;
    private LocalDate specificDate;

    @Size(max = 500, message = "Nội dung lời nhắc tối đa 500 ký tự nha!")
    private String customMessage;

    @jakarta.validation.constraints.Pattern(
            regexp = "^([01]\\d|2[0-3]):[0-5]\\d$",
            message = "Giờ nhắc cần đúng định dạng HH:mm (VD: 08:00, 20:30) nha!"
    )
    private String reminderTime;

    private Boolean enabled;
}
