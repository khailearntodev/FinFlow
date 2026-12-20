package com.finflow.core.wealth.market;

import com.finflow.core.exception.WealthException;
import com.finflow.core.wealth.dto.MarketQuoteResponse;
import com.finflow.core.wealth.enums.AssetType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Read-only OKX v5 Market Data client (GET /api/v5/market/ticker only).
 * Never calls trading, order, or withdrawal endpoints.
 */
@Component
public class OkxMarketClient {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Pattern SYMBOL_PATTERN = Pattern.compile("^[A-Z0-9]{1,20}$");
    private static final Set<String> USD_STABLECOINS = Set.of("USDT", "USDC", "USD");

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final boolean demo;
    private final UsdVndRateProvider usdVndRateProvider;

    @Autowired
    public OkxMarketClient(
            @Value("${finflow.market.okx.base-url:https://www.okx.com}") String baseUrl,
            @Value("${finflow.market.okx.demo:false}") boolean demo,
            UsdVndRateProvider usdVndRateProvider) {
        this(createRestTemplate(), baseUrl, demo, usdVndRateProvider);
    }

    OkxMarketClient(RestTemplate restTemplate, String baseUrl, boolean demo, BigDecimal fixedUsdVndRate) {
        this(restTemplate, baseUrl, demo, new UsdVndRateProvider(restTemplate, "", fixedUsdVndRate, java.time.Clock.systemUTC()));
    }

    OkxMarketClient(RestTemplate restTemplate, String baseUrl, boolean demo, UsdVndRateProvider usdVndRateProvider) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.demo = demo;
        this.usdVndRateProvider = usdVndRateProvider;
    }

    private static RestTemplate createRestTemplate() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(10));
        return new RestTemplate(factory);
    }

    public MarketQuoteResponse fetchCryptoQuote(String rawSymbol) {
        String symbol = normalizeSymbol(rawSymbol);
        BigDecimal usdVndRate = usdVndRateProvider.getUsdVndRate();

        if (USD_STABLECOINS.contains(symbol)) {
            return MarketQuoteResponse.builder()
                    .symbol(symbol)
                    .assetType(AssetType.CRYPTO)
                    .unitPriceVnd(usdVndRate.setScale(2, RoundingMode.HALF_UP))
                    .rawPrice(BigDecimal.ONE)
                    .rawCurrency("USDT")
                    .exchangeRateUsed(usdVndRate)
                    .source("OKX")
                    .fetchedAt(ZonedDateTime.now(VIETNAM_ZONE))
                    .build();
        }

        String instId = symbol + "-USDT";
        String url = baseUrl + "/api/v5/market/ticker?instId=" + instId;

        HttpHeaders headers = new HttpHeaders();
        headers.set("Accept", "application/json");
        if (demo) {
            headers.set("x-simulated-trading", "1");
        }

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.GET, new HttpEntity<>(headers), String.class);
            String body = response.getBody();
            if (body == null || body.isBlank()) {
                throw new WealthException("OKX chưa trả dữ liệu cho mã " + symbol + ", bạn thử lại sau nha!");
            }

            JsonNode root = MAPPER.readTree(body);
            String code = root.path("code").asText("");
            if (!"0".equals(code)) {
                throw new WealthException("Không tìm thấy mã crypto " + symbol + " trên OKX nha!");
            }

            JsonNode data = root.path("data");
            if (!data.isArray() || data.isEmpty()) {
                throw new WealthException("Không có dữ liệu giá cho mã " + symbol + " trên OKX nha!");
            }

            String lastStr = data.get(0).path("last").asText("");
            if (lastStr.isBlank()) {
                throw new WealthException("Dữ liệu giá OKX của " + symbol + " đang trống, bạn thử lại sau nha!");
            }

            BigDecimal lastUsdt = new BigDecimal(lastStr);
            BigDecimal unitPriceVnd = lastUsdt.multiply(usdVndRate).setScale(2, RoundingMode.HALF_UP);

            return MarketQuoteResponse.builder()
                    .symbol(symbol)
                    .assetType(AssetType.CRYPTO)
                    .unitPriceVnd(unitPriceVnd)
                    .rawPrice(lastUsdt)
                    .rawCurrency("USDT")
                    .exchangeRateUsed(usdVndRate)
                    .source("OKX")
                    .fetchedAt(ZonedDateTime.now(VIETNAM_ZONE))
                    .build();
        } catch (WealthException ex) {
            throw ex;
        } catch (RestClientException | IllegalArgumentException ex) {
            throw new WealthException("Không kết nối được tới OKX để lấy giá " + symbol + ", bạn thử lại sau nha!");
        } catch (Exception ex) {
            throw new WealthException("Lỗi đọc dữ liệu giá OKX cho mã " + symbol + " ròi, bạn thử lại sau nha!");
        }
    }

    private static String normalizeSymbol(String rawSymbol) {
        if (rawSymbol == null || rawSymbol.isBlank()) {
            throw new WealthException("Nhập mã crypto giúp mình nha (VD: BTC, ETH, SOL)!");
        }
        String normalized = rawSymbol.trim().toUpperCase();
        if (normalized.endsWith("-USDT")) {
            normalized = normalized.substring(0, normalized.length() - 5);
        } else if (normalized.endsWith("/USDT")) {
            normalized = normalized.substring(0, normalized.length() - 5);
        }
        if (!SYMBOL_PATTERN.matcher(normalized).matches()) {
            throw new WealthException("Mã crypto chỉ gồm chữ và số (VD: BTC, ETH, SOL) nha!");
        }
        return normalized;
    }
}
