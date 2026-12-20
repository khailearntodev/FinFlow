package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.AssetTransaction;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.dto.MarketQuoteResponse;
import com.finflow.core.wealth.dto.MarketSyncResponse;
import com.finflow.core.wealth.enums.AssetTransactionType;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.market.DnseMarketClient;
import com.finflow.core.wealth.market.OkxMarketClient;
import com.finflow.core.wealth.repository.AssetTransactionRepository;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class WealthMarketPriceService {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final OkxMarketClient okxMarketClient;
    private final DnseMarketClient dnseMarketClient;
    private final PersonalAssetRepository assetRepository;
    private final AssetTransactionRepository transactionRepository;
    private final WealthAssetService assetService;

    public MarketQuoteResponse fetchQuote(AssetType assetType, String symbol) {
        if (assetType == null) {
            throw new WealthException("Chọn loại tài sản (Cổ phiếu hoặc Crypto) giúp mình nha!");
        }
        return switch (assetType) {
            case CRYPTO -> okxMarketClient.fetchCryptoQuote(symbol);
            case STOCK -> dnseMarketClient.fetchStockQuote(symbol);
            default -> throw new WealthException("Hiện tại chỉ hỗ trợ lấy giá tự động cho Cổ phiếu (DNSE) và Crypto (OKX) nha!");
        };
    }

    @Transactional
    public MarketSyncResponse syncUserAssetPrices(User user) {
        List<PersonalAsset> activeAssets = assetRepository.findByUserIdAndArchivedFalse(user.getId());
        List<PersonalAsset> eligible = activeAssets.stream()
                .filter(a -> (a.getAssetType() == AssetType.CRYPTO || a.getAssetType() == AssetType.STOCK)
                        && a.getSymbol() != null && !a.getSymbol().isBlank()
                        && a.getQuantity() != null && a.getQuantity().signum() > 0)
                .toList();

        Map<String, MarketQuoteResponse> quoteCache = new HashMap<>();
        List<MarketSyncResponse.SyncItem> items = new ArrayList<>();
        int updated = 0;
        int unchanged = 0;
        int failed = 0;
        ZonedDateTime now = ZonedDateTime.now(VIETNAM_ZONE);
        LocalDate today = now.toLocalDate();

        for (PersonalAsset asset : eligible) {
            String cacheKey = asset.getAssetType().name() + ":" + asset.getSymbol().trim().toUpperCase();
            try {
                MarketQuoteResponse quote = quoteCache.computeIfAbsent(
                        cacheKey, k -> fetchQuote(asset.getAssetType(), asset.getSymbol()));

                BigDecimal previousValue = asset.getCurrentValue().setScale(2, RoundingMode.HALF_UP);
                BigDecimal newValue = asset.getQuantity()
                        .multiply(quote.getUnitPriceVnd())
                        .setScale(2, RoundingMode.HALF_UP);
                BigDecimal delta = newValue.subtract(previousValue);

                asset.setUnitPrice(quote.getUnitPriceVnd().setScale(4, RoundingMode.HALF_UP));
                asset.setPriceUpdatedAt(now);

                if (delta.signum() != 0) {
                    asset.setCurrentValue(newValue);
                    assetRepository.save(asset);
                    transactionRepository.save(AssetTransaction.builder()
                            .assetId(asset.getId())
                            .userId(user.getId())
                            .type(AssetTransactionType.REVALUE)
                            .amountDelta(delta)
                            .valueAfter(newValue)
                            .transactionDate(today)
                            .note("Đồng bộ giá thị trường " + quote.getSource() + " (" + quote.getSymbol() + ")")
                            .build());
                    updated++;
                    items.add(MarketSyncResponse.SyncItem.builder()
                            .assetId(asset.getId())
                            .name(asset.getName())
                            .symbol(quote.getSymbol())
                            .assetType(asset.getAssetType())
                            .status("UPDATED")
                            .previousValue(previousValue)
                            .newValue(newValue)
                            .unitPriceVnd(quote.getUnitPriceVnd())
                            .source(quote.getSource())
                            .message("Đã cập nhật theo giá " + quote.getSource())
                            .build());
                } else {
                    assetRepository.save(asset);
                    unchanged++;
                    items.add(MarketSyncResponse.SyncItem.builder()
                            .assetId(asset.getId())
                            .name(asset.getName())
                            .symbol(quote.getSymbol())
                            .assetType(asset.getAssetType())
                            .status("UNCHANGED")
                            .previousValue(previousValue)
                            .newValue(newValue)
                            .unitPriceVnd(quote.getUnitPriceVnd())
                            .source(quote.getSource())
                            .message("Giá không đổi")
                            .build());
                }
            } catch (Exception ex) {
                failed++;
                items.add(MarketSyncResponse.SyncItem.builder()
                        .assetId(asset.getId())
                        .name(asset.getName())
                        .symbol(asset.getSymbol())
                        .assetType(asset.getAssetType())
                        .status("FAILED")
                        .previousValue(asset.getCurrentValue())
                        .newValue(asset.getCurrentValue())
                        .message(ex.getMessage() != null ? ex.getMessage() : "Không thể lấy giá thị trường")
                        .build());
            }
        }

        if (updated > 0) {
            assetService.refreshSnapshot(user.getId());
        }

        return MarketSyncResponse.builder()
                .updatedCount(updated)
                .unchangedCount(unchanged)
                .failedCount(failed)
                .syncedAt(now)
                .items(items)
                .build();
    }
}
