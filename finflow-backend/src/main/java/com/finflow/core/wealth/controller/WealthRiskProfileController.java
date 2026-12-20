package com.finflow.core.wealth.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.RebalancePlanRequest;
import com.finflow.core.wealth.dto.RebalancePlanResponse;
import com.finflow.core.wealth.dto.RiskProfileRequest;
import com.finflow.core.wealth.dto.RiskProfileResponse;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.service.WealthRiskProfileService;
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
@RequestMapping("/api/wealth/risk-profile")
@RequiredArgsConstructor
public class WealthRiskProfileController {
    private final WealthAuthResolver authResolver;
    private final WealthRiskProfileService riskProfileService;

    @GetMapping
    public ResponseEntity<RiskProfileResponse> getProfile(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(riskProfileService.getProfile(user));
    }

    @PutMapping
    public ResponseEntity<RiskProfileResponse> saveProfile(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody RiskProfileRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(riskProfileService.saveProfile(user, request));
    }

    @PostMapping("/rebalance-plan")
    public ResponseEntity<RebalancePlanResponse> calculateRebalancePlan(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody RebalancePlanRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(riskProfileService.calculateRebalancePlan(user, request.getNewCash()));
    }
}
