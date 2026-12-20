package com.finflow.core.wealth.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.LiabilityPaymentRequest;
import com.finflow.core.wealth.dto.LiabilityRequest;
import com.finflow.core.wealth.dto.LiabilityResponse;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.service.WealthLiabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/wealth/liabilities")
@RequiredArgsConstructor
public class WealthLiabilityController {
    private final WealthAuthResolver authResolver;
    private final WealthLiabilityService liabilityService;

    @GetMapping
    public ResponseEntity<List<LiabilityResponse>> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(liabilityService.listLiabilities(user));
    }

    @PostMapping
    public ResponseEntity<LiabilityResponse> create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody LiabilityRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(liabilityService.createLiability(user, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LiabilityResponse> update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id,
            @Valid @RequestBody LiabilityRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(liabilityService.updateLiability(user, id, request));
    }

    @PostMapping("/{id}/pay")
    public ResponseEntity<LiabilityResponse> pay(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id,
            @Valid @RequestBody LiabilityPaymentRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(liabilityService.recordPayment(user, id, request.getAmount()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id) {
        User user = authResolver.resolve(authorization);
        liabilityService.deleteLiability(user, id);
        return ResponseEntity.noContent().build();
    }
}
