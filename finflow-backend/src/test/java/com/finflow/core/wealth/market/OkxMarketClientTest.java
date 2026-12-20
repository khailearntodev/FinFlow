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
class OkxMarketClientTest {

    @Mock
    private RestTemplate restTemplate;

    @Test
    void fetchCryptoQuote_parsesOkxTickerAndConvertsToVnd() {
        String json = """
                {
                  "code": "0",
                  "msg": "",
                  "data": [
                    { "instId": "BTC-USDT", "last": "50000.5" }
                  ]
                }
                """;
        when(restTemplate.exchange(
                eq("https://www.okx.com/api/v5/market/ticker?instId=BTC-USDT"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(String.class)
        )).thenReturn(ResponseEntity.ok(json));

        OkxMarketClient client = new OkxMarketClient(restTemplate, "https://www.okx.com", false, BigDecimal.valueOf(25400));
        MarketQuoteResponse quote = client.fetchCryptoQuote(" btc-usdt ");

        assertEquals("BTC", quote.getSymbol());
        assertEquals(AssetType.CRYPTO, quote.getAssetType());
        assertEquals(new BigDecimal("50000.5"), quote.getRawPrice());
        assertEquals(new BigDecimal("1270012700.00"), quote.getUnitPriceVnd());
        assertEquals("OKX", quote.getSource());
        assertEquals("USDT", quote.getRawCurrency());

        ArgumentCaptor<HttpMethod> methodCaptor = ArgumentCaptor.forClass(HttpMethod.class);
        verify(restTemplate).exchange(anyString(), methodCaptor.capture(), any(), eq(String.class));
        assertEquals(HttpMethod.GET, methodCaptor.getValue());
    }

    @Test
    void fetchCryptoQuote_handlesUsdtDirectlyWithoutNetworkCall() {
        OkxMarketClient client = new OkxMarketClient(restTemplate, "https://www.okx.com", false, BigDecimal.valueOf(25500));
        MarketQuoteResponse quote = client.fetchCryptoQuote("USDT");

        assertEquals("USDT", quote.getSymbol());
        assertEquals(new BigDecimal("25500.00"), quote.getUnitPriceVnd());
        verifyNoInteractions(restTemplate);
    }

    @Test
    void fetchCryptoQuote_rejectsInvalidSymbolFormat() {
        OkxMarketClient client = new OkxMarketClient(restTemplate, "https://www.okx.com", false, BigDecimal.valueOf(25400));

        assertThrows(WealthException.class, () -> client.fetchCryptoQuote("../etc/passwd"));
        assertThrows(WealthException.class, () -> client.fetchCryptoQuote("   "));
        verifyNoInteractions(restTemplate);
    }

    @Test
    void fetchCryptoQuote_throwsWhenOkxReturnsNonZeroCode() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok("{\"code\":\"51001\",\"msg\":\"Instrument ID does not exist\",\"data\":[]}"));

        OkxMarketClient client = new OkxMarketClient(restTemplate, "https://www.okx.com", false, BigDecimal.valueOf(25400));
        assertThrows(WealthException.class, () -> client.fetchCryptoQuote("UNKNOWNCOIN"));
    }
}
