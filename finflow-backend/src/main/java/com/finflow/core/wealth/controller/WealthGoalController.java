package com.finflow.core.wealth.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.FinancialGoalRequest;
import com.finflow.core.wealth.dto.FinancialGoalResponse;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.service.WealthGoalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/wealth/goals")
@RequiredArgsConstructor
public class WealthGoalController {
    private final WealthAuthResolver authResolver;
    private final WealthGoalService goalService;

    @GetMapping
    public ResponseEntity<List<FinancialGoalResponse>> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(goalService.listGoals(user));
    }

    @PostMapping
    public ResponseEntity<FinancialGoalResponse> create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody FinancialGoalRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(goalService.createGoal(user, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<FinancialGoalResponse> update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id,
            @Valid @RequestBody FinancialGoalRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(goalService.updateGoal(user, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id) {
        User user = authResolver.resolve(authorization);
        goalService.deleteGoal(user, id);
        return ResponseEntity.noContent().build();
    }
}
