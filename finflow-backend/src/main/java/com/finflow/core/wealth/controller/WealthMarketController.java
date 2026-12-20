package com.finflow.core.wealth.controller;

import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.MarketQuoteResponse;
import com.finflow.core.wealth.dto.MarketSyncResponse;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.service.WealthMarketPriceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wealth/market")
@RequiredArgsConstructor
public class WealthMarketController {
    private final WealthAuthResolver authResolver;
    private final WealthMarketPriceService marketPriceService;

    @GetMapping("/quote")
    public ResponseEntity<MarketQuoteResponse> getQuote(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam("assetType") AssetType assetType,
            @RequestParam("symbol") String symbol) {
        authResolver.resolve(authorization);
        return ResponseEntity.ok(marketPriceService.fetchQuote(assetType, symbol));
    }

    @PostMapping("/sync-prices")
    public ResponseEntity<MarketSyncResponse> syncPrices(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        User user = authResolver.resolve(authorization);
        return ResponseEntity.ok(marketPriceService.syncUserAssetPrices(user));
    }
}
