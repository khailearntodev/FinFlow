package com.finflow.core.wealth.dto;

import lombok.Builder;
import lombok.Data;

import java.time.ZonedDateTime;

@Data
@Builder
public class PinStatusResponse {
    private boolean hasPin;
    private boolean locked;
    private ZonedDateTime lockedUntil;
    private int remainingAttempts;
    private int autoLockMinutes;
}
