package com.finflow.core.wealth.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.AssetRequest;
import com.finflow.core.wealth.dto.AssetResponse;
import com.finflow.core.wealth.dto.AssetTransactionRequest;
import com.finflow.core.wealth.dto.AssetTransactionResponse;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.service.WealthAssetService;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.service.WealthExportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/wealth")
@RequiredArgsConstructor
public class WealthAssetController {
    private final WealthAuthResolver authResolver;
    private final WealthAssetService assetService;
    private final WealthExportService exportService;

    @GetMapping("/export-excel")
    public ResponseEntity<byte[]> exportExcel(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        byte[] content = exportService.exportPortfolioExcel(user);
        String filename = "FinFlow_TaiSanCaNhan_" + java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE) + ".xlsx";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(content);
    }

    @GetMapping("/overview")
    public ResponseEntity<WealthOverviewResponse> getOverview(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(assetService.getOverview(user));
    }

    @GetMapping("/assets")
    public ResponseEntity<List<AssetResponse>> listAssets(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(value = "type", required = false) AssetType type,
            @RequestParam(value = "includeArchived", defaultValue = "false") boolean includeArchived) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(assetService.listAssets(user, type, includeArchived));
    }

    @PostMapping("/assets")
    public ResponseEntity<AssetResponse> createAsset(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody AssetRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(assetService.createAsset(user, request));
    }

    @PutMapping("/assets/{id}")
    public ResponseEntity<AssetResponse> updateAsset(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id,
            @Valid @RequestBody AssetRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(assetService.updateAsset(user, id, request));
    }

    @DeleteMapping("/assets/{id}")
    public ResponseEntity<Void> deleteAsset(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id,
            @RequestParam(value = "permanent", defaultValue = "false") boolean permanent) {
        User user = authResolver.resolve(authorization);
        assetService.deleteAsset(user, id, permanent);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/assets/{id}/restore")
    public ResponseEntity<AssetResponse> restoreAsset(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(assetService.restoreAsset(user, id));
    }

    @PostMapping("/assets/{id}/transactions")
    public ResponseEntity<AssetResponse> recordTransaction(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id,
            @Valid @RequestBody AssetTransactionRequest request) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(assetService.recordTransaction(user, id, request));
    }

    @GetMapping("/assets/{id}/transactions")
    public ResponseEntity<List<AssetTransactionResponse>> listTransactions(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable("id") UUID id) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(assetService.listTransactions(user, id));
    }
}
