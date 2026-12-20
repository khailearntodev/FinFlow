package com.finflow.core.wealth.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.dto.ProjectionRequest;
import com.finflow.core.wealth.dto.ProjectionResponse;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.util.WealthProjectionCalculator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/wealth/projection")
@RequiredArgsConstructor
public class WealthProjectionController {
    private final WealthAuthResolver authResolver;
    private final PersonalAssetRepository assetRepository;

    @PostMapping
    public ResponseEntity<ProjectionResponse> project(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ProjectionRequest request) {
        User user = authResolver.resolve(authorization);
        List<PersonalAsset> activeAssets = assetRepository.findByUserIdAndArchivedFalse(user.getId());
        return ResponseEntity.ok(WealthProjectionCalculator.calculate(activeAssets, request));
    }
}
