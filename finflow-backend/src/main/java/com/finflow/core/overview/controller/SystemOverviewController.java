package com.finflow.core.overview.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.overview.dto.SystemOverviewResponse;
import com.finflow.core.overview.service.SystemOverviewService;
import com.finflow.core.wealth.service.WealthAuthResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/overview")
@RequiredArgsConstructor
public class SystemOverviewController {
    private final WealthAuthResolver authResolver;
    private final SystemOverviewService systemOverviewService;

    @GetMapping("/summary")
    public ResponseEntity<SystemOverviewResponse> getSummary(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(systemOverviewService.getSummary(user));
    }
}
