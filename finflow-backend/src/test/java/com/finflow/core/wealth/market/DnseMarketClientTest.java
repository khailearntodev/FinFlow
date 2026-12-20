package com.finflow.core.wealth.market;

import com.finflow.core.exception.WealthException;
import com.finflow.core.wealth.dto.MarketQuoteResponse;
import com.finflow.core.wealth.enums.AssetType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DnseMarketClientTest {

    @Mock
    private RestTemplate restTemplate;

    @Test
    void fetchStockQuote_parsesOhlcCloseAndMultipliesBy1000() {
        String ohlcJson = """
                {"t":[1797472800,1797559200],"c":[47.75,47.05]}
                """;
        when(restTemplate.exchange(
                contains("/price/ohlc?symbol=FPT&resolution=1D"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(String.class)
        )).thenReturn(ResponseEntity.ok(ohlcJson));

        DnseMarketClient client = new DnseMarketClient(
                restTemplate, "https://openapi.dnse.com.vn", "test-key", "test-secret");

        MarketQuoteResponse quote = client.fetchStockQuote(" fpt ");

        assertEquals("FPT", quote.getSymbol());
        assertEquals(AssetType.STOCK, quote.getAssetType());
        assertEquals(new BigDecimal("47.05"), quote.getRawPrice());
        assertEquals(new BigDecimal("47050.00"), quote.getUnitPriceVnd());
        assertEquals("DNSE", quote.getSource());
        assertEquals("THOUSAND_VND", quote.getRawCurrency());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<?>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(anyString(), eq(HttpMethod.GET), entityCaptor.capture(), eq(String.class));
        assertEquals("test-key", entityCaptor.getValue().getHeaders().getFirst("x-api-key"));
        assertNotNull(entityCaptor.getValue().getHeaders().getFirst("Date"));
        String sig = entityCaptor.getValue().getHeaders().getFirst("X-Signature");
        assertNotNull(sig);
        assertTrue(sig.contains("algorithm=\"hmac-sha256\""));
        assertTrue(sig.contains("nonce=\""));
    }

    @Test
    void fetchStockQuote_fallsBackToSecdefWhenOhlcEmpty() {
        when(restTemplate.exchange(
                contains("/price/ohlc"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(String.class)
        )).thenReturn(ResponseEntity.ok("{\"t\":[],\"c\":[]}"));

        when(restTemplate.exchange(
                eq("https://openapi.dnse.com.vn/price/VCB/secdef?boardId=G1"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(String.class)
        )).thenReturn(ResponseEntity.ok("[{\"symbol\":\"VCB\",\"basicPrice\":92.5}]"));

        DnseMarketClient client = new DnseMarketClient(
                restTemplate, "https://openapi.dnse.com.vn", "test-key", "test-secret");

        MarketQuoteResponse quote = client.fetchStockQuote("VCB");
        assertEquals(new BigDecimal("92500.00"), quote.getUnitPriceVnd());
    }

    @Test
    void fetchStockQuote_throwsWhenNotConfigured() {
        DnseMarketClient client = new DnseMarketClient(restTemplate, "https://openapi.dnse.com.vn", "", "");
        assertThrows(WealthException.class, () -> client.fetchStockQuote("FPT"));
        verifyNoInteractions(restTemplate);
    }

    @Test
    void fetchStockQuote_rejectsInvalidSymbol() {
        DnseMarketClient client = new DnseMarketClient(
                restTemplate, "https://openapi.dnse.com.vn", "test-key", "test-secret");
        assertThrows(WealthException.class, () -> client.fetchStockQuote("FPT?x=1"));
        verifyNoInteractions(restTemplate);
    }
}
