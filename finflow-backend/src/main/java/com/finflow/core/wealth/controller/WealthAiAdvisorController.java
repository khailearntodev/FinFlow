package com.finflow.core.wealth.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.AiAdviceResponse;
import com.finflow.core.wealth.service.WealthAiAdvisorService;
import com.finflow.core.wealth.service.WealthAuthResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/wealth/advisor")
@RequiredArgsConstructor
public class WealthAiAdvisorController {
    private final WealthAuthResolver authResolver;
    private final WealthAiAdvisorService advisorService;

    @GetMapping
    public ResponseEntity<AiAdviceResponse> getOverview(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(advisorService.getAdvisorOverview(user));
    }

    @PostMapping("/analyze")
    public ResponseEntity<AiAdviceResponse.AdviceItem> analyze(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(advisorService.analyze(user));
    }
}
