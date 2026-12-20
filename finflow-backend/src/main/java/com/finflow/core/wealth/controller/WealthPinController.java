package com.finflow.core.wealth.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.PinChangeRequest;
import com.finflow.core.wealth.dto.PinResetRequest;
import com.finflow.core.wealth.dto.PinSetupRequest;
import com.finflow.core.wealth.dto.PinStatusResponse;
import com.finflow.core.wealth.dto.PinVerifyRequest;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.service.WealthPinService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wealth/pin")
@RequiredArgsConstructor
public class WealthPinController {
    private final WealthAuthResolver authResolver;
    private final WealthPinService pinService;

    @GetMapping("/status")
    public ResponseEntity<PinStatusResponse> getStatus(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(pinService.getStatus(user));
    }

    @PostMapping("/setup")
    public ResponseEntity<PinStatusResponse> setup(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody PinSetupRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(pinService.setupPin(user, request));
    }

    @PostMapping("/verify")
    public ResponseEntity<PinStatusResponse> verify(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody PinVerifyRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(pinService.verifyPin(user, request));
    }

    @PutMapping("/change")
    public ResponseEntity<PinStatusResponse> change(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody PinChangeRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(pinService.changePin(user, request));
    }

    @PostMapping("/reset")
    public ResponseEntity<PinStatusResponse> reset(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody PinResetRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(pinService.resetOrDisablePin(user, request));
    }
}
