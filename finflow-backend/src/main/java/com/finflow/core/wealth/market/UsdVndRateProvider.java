package com.finflow.core.wealth.market;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Provides live USD/VND exchange rate with a 6-hour in-memory TTL cache
 * and graceful fallback to the configured env rate when the FX API is unavailable.
 */
@Slf4j
@Component
public class UsdVndRateProvider {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Duration CACHE_TTL = Duration.ofHours(6);
    private static final BigDecimal MIN_SANITY_RATE = BigDecimal.valueOf(1000);

    private final RestTemplate restTemplate;
    private final String fxRateUrl;
    private final BigDecimal fallbackRate;
    private final Clock clock;

    private volatile BigDecimal cachedRate;
    private volatile Instant cachedAt;

    @Autowired
    public UsdVndRateProvider(
            @Value("${finflow.market.fx-rate-url:https://open.er-api.com/v6/latest/USD}") String fxRateUrl,
            @Value("${finflow.market.usd-vnd-rate:25400}") BigDecimal fallbackRate) {
        this(createRestTemplate(), fxRateUrl, fallbackRate, Clock.systemUTC());
    }

    UsdVndRateProvider(RestTemplate restTemplate, String fxRateUrl, BigDecimal fallbackRate, Clock clock) {
        this.restTemplate = restTemplate;
        this.fxRateUrl = fxRateUrl;
        this.fallbackRate = fallbackRate != null && fallbackRate.compareTo(MIN_SANITY_RATE) > 0
                ? fallbackRate.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(25400).setScale(2, RoundingMode.HALF_UP);
        this.clock = clock;
    }

    private static RestTemplate createRestTemplate() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(6));
        return new RestTemplate(factory);
    }

    public BigDecimal getUsdVndRate() {
        Instant now = clock.instant();
        if (cachedRate != null && cachedAt != null && Duration.between(cachedAt, now).compareTo(CACHE_TTL) < 0) {
            return cachedRate;
        }

        synchronized (this) {
            now = clock.instant();
            if (cachedRate != null && cachedAt != null && Duration.between(cachedAt, now).compareTo(CACHE_TTL) < 0) {
                return cachedRate;
            }

            BigDecimal liveRate = fetchLiveRate();
            if (liveRate != null) {
                cachedRate = liveRate;
                cachedAt = now;
                return liveRate;
            }

            if (cachedRate != null) {
                return cachedRate;
            }
            return fallbackRate;
        }
    }

    private BigDecimal fetchLiveRate() {
        if (fxRateUrl == null || fxRateUrl.isBlank()) {
            return null;
        }
        try {
            ResponseEntity<String> response = restTemplate.getForEntity(fxRateUrl, String.class);
            String body = response.getBody();
            if (body == null || body.isBlank()) {
                return null;
            }
            JsonNode root = MAPPER.readTree(body);
            JsonNode vnd = root.path("rates").path("VND");
            if (vnd.isNumber()) {
                BigDecimal rate = vnd.decimalValue().setScale(2, RoundingMode.HALF_UP);
                if (rate.compareTo(MIN_SANITY_RATE) > 0) {
                    return rate;
                }
            }
            return null;
        } catch (Exception ex) {
            log.warn("Không thể lấy tỷ giá USD/VND trực tiếp, dùng giá trị dự phòng: {}", ex.getMessage());
            return null;
        }
    }
}
