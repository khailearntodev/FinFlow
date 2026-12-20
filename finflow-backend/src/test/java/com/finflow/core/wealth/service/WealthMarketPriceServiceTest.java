package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.AssetTransaction;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.dto.MarketQuoteResponse;
import com.finflow.core.wealth.dto.MarketSyncResponse;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.enums.LiquidityLevel;
import com.finflow.core.wealth.market.DnseMarketClient;
import com.finflow.core.wealth.market.OkxMarketClient;
import com.finflow.core.wealth.repository.AssetTransactionRepository;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WealthMarketPriceServiceTest {

    @Mock
    private OkxMarketClient okxMarketClient;

    @Mock
    private DnseMarketClient dnseMarketClient;

    @Mock
    private PersonalAssetRepository assetRepository;

    @Mock
    private AssetTransactionRepository transactionRepository;

    @Mock
    private WealthAssetService assetService;

    @InjectMocks
    private WealthMarketPriceService marketPriceService;

    @Test
    void fetchQuote_rejectsUnsupportedAssetType() {
        assertThrows(WealthException.class, () -> marketPriceService.fetchQuote(AssetType.CASH, "VND"));
        verifyNoInteractions(okxMarketClient, dnseMarketClient);
    }

    @Test
    void syncUserAssetPrices_updatesCryptoAndStockAndRefreshesSnapshot() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).email("test@finflow.vn").fullName("Test").build();

        PersonalAsset btc = PersonalAsset.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .name("Bitcoin")
                .assetType(AssetType.CRYPTO)
                .symbol("BTC")
                .quantity(new BigDecimal("0.1000"))
                .costBasis(new BigDecimal("100000000.00"))
                .currentValue(new BigDecimal("110000000.00"))
                .liquidityLevel(LiquidityLevel.HIGH)
                .archived(false)
                .build();

        PersonalAsset fpt = PersonalAsset.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .name("Cổ phiếu FPT")
                .assetType(AssetType.STOCK)
                .symbol("FPT")
                .quantity(new BigDecimal("100.0000"))
                .costBasis(new BigDecimal("4000000.00"))
                .currentValue(new BigDecimal("4705000.00"))
                .liquidityLevel(LiquidityLevel.HIGH)
                .archived(false)
                .build();

        PersonalAsset cash = PersonalAsset.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .name("Tiền mặt")
                .assetType(AssetType.CASH)
                .quantity(BigDecimal.ONE)
                .costBasis(new BigDecimal("5000000.00"))
                .currentValue(new BigDecimal("5000000.00"))
                .liquidityLevel(LiquidityLevel.HIGH)
                .archived(false)
                .build();

        when(assetRepository.findByUserIdAndArchivedFalse(userId)).thenReturn(List.of(btc, fpt, cash));
        when(okxMarketClient.fetchCryptoQuote("BTC")).thenReturn(MarketQuoteResponse.builder()
                .symbol("BTC")
                .assetType(AssetType.CRYPTO)
                .unitPriceVnd(new BigDecimal("1200000000.00"))
                .source("OKX")
                .fetchedAt(ZonedDateTime.now())
                .build());
        when(dnseMarketClient.fetchStockQuote("FPT")).thenReturn(MarketQuoteResponse.builder()
                .symbol("FPT")
                .assetType(AssetType.STOCK)
                .unitPriceVnd(new BigDecimal("47050.00"))
                .source("DNSE")
                .fetchedAt(ZonedDateTime.now())
                .build());

        MarketSyncResponse result = marketPriceService.syncUserAssetPrices(user);

        assertEquals(1, result.getUpdatedCount());
        assertEquals(1, result.getUnchangedCount());
        assertEquals(0, result.getFailedCount());
        assertEquals(new BigDecimal("120000000.00"), btc.getCurrentValue());
        assertEquals(new BigDecimal("4705000.00"), fpt.getCurrentValue());
        verify(transactionRepository, times(1)).save(any(AssetTransaction.class));
        verify(assetService, times(1)).refreshSnapshot(userId);
    }
}
