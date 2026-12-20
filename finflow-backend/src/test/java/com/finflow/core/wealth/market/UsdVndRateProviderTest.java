package com.finflow.core.wealth.market;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsdVndRateProviderTest {

    @Mock
    private RestTemplate restTemplate;

    @Test
    void getUsdVndRate_fetchesLiveAndCachesWithinTtl() {
        when(restTemplate.getForEntity("https://fx.test/USD", String.class))
                .thenReturn(ResponseEntity.ok("{\"rates\":{\"VND\":26020.268}}"));

        Clock fixed = Clock.fixed(Instant.parse("2026-12-20T03:00:00Z"), ZoneOffset.UTC);
        UsdVndRateProvider provider = new UsdVndRateProvider(
                restTemplate, "https://fx.test/USD", BigDecimal.valueOf(25400), fixed);

        assertEquals(new BigDecimal("26020.27"), provider.getUsdVndRate());
        assertEquals(new BigDecimal("26020.27"), provider.getUsdVndRate());

        verify(restTemplate, times(1)).getForEntity("https://fx.test/USD", String.class);
    }

    @Test
    void getUsdVndRate_fallsBackToEnvRateOnNetworkFailure() {
        when(restTemplate.getForEntity("https://fx.test/USD", String.class))
                .thenThrow(new RestClientException("timeout"));

        Clock fixed = Clock.fixed(Instant.parse("2026-12-20T03:00:00Z"), ZoneOffset.UTC);
        UsdVndRateProvider provider = new UsdVndRateProvider(
                restTemplate, "https://fx.test/USD", BigDecimal.valueOf(25400), fixed);

        assertEquals(new BigDecimal("25400.00"), provider.getUsdVndRate());
    }
}
