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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Read-only DNSE OpenAPI Market Data client.
 * Only calls GET /price/ohlc and GET /price/{symbol}/secdef.
 * Never calls order, trading-token, or account mutation endpoints.
 */
@Component
public class DnseMarketClient {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Pattern SYMBOL_PATTERN = Pattern.compile("^[A-Z0-9]{1,12}$");
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final DateTimeFormatter RFC_DATE_FORMAT =
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss '+0000'", Locale.ENGLISH)
                    .withZone(ZoneOffset.UTC);

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String apiKey;
    private final String apiSecret;

    @Autowired
    public DnseMarketClient(
            @Value("${finflow.market.dnse.base-url:https://openapi.dnse.com.vn}") String baseUrl,
            @Value("${finflow.market.dnse.api-key:}") String apiKey,
            @Value("${finflow.market.dnse.api-secret:}") String apiSecret) {
        this(createRestTemplate(), baseUrl, apiKey, apiSecret);
    }

    DnseMarketClient(RestTemplate restTemplate, String baseUrl, String apiKey, String apiSecret) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.apiSecret = apiSecret == null ? "" : apiSecret.trim();
    }

    private static RestTemplate createRestTemplate() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(10));
        return new RestTemplate(factory);
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && !apiSecret.isBlank();
    }

    public MarketQuoteResponse fetchStockQuote(String rawSymbol) {
        String symbol = normalizeSymbol(rawSymbol);
        if (!isConfigured()) {
            throw new WealthException("Hệ thống chưa cấu hình DNSE API key để lấy giá cổ phiếu nha!");
        }

        BigDecimal rawThousandVnd = fetchLatestOhlcClose(symbol);
        if (rawThousandVnd == null) {
            rawThousandVnd = fetchSecdefBasicPrice(symbol);
        }
        if (rawThousandVnd == null || rawThousandVnd.signum() <= 0) {
            throw new WealthException("Không tìm thấy dữ liệu giá cho mã cổ phiếu " + symbol + " trên DNSE nha!");
        }

        BigDecimal unitPriceVnd = rawThousandVnd.multiply(THOUSAND).setScale(2, RoundingMode.HALF_UP);
        return MarketQuoteResponse.builder()
                .symbol(symbol)
                .assetType(AssetType.STOCK)
                .unitPriceVnd(unitPriceVnd)
                .rawPrice(rawThousandVnd)
                .rawCurrency("THOUSAND_VND")
                .exchangeRateUsed(THOUSAND)
                .source("DNSE")
                .fetchedAt(ZonedDateTime.now(VIETNAM_ZONE))
                .build();
    }

    private BigDecimal fetchLatestOhlcClose(String symbol) {
        long toEpoch = Instant.now().getEpochSecond();
        long fromEpoch = toEpoch - 14L * 86400L;
        String path = "/price/ohlc";
        String url = baseUrl + path
                + "?symbol=" + symbol
                + "&resolution=1D&from=" + fromEpoch
                + "&to=" + toEpoch
                + "&type=STOCK";

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.GET, new HttpEntity<>(buildSignedHeaders("GET", path)), String.class);
            String body = response.getBody();
            if (body == null || body.isBlank()) {
                return null;
            }
            JsonNode root = MAPPER.readTree(body);
            JsonNode closes = root.path("c");
            if (closes.isArray() && !closes.isEmpty()) {
                JsonNode lastClose = closes.get(closes.size() - 1);
                if (lastClose != null && lastClose.isNumber()) {
                    return lastClose.decimalValue();
                }
            }
            return null;
        } catch (RestClientException ex) {
            return null;
        } catch (Exception ex) {
            return null;
        }
    }

    private BigDecimal fetchSecdefBasicPrice(String symbol) {
        String path = "/price/" + symbol + "/secdef";
        String url = baseUrl + path + "?boardId=G1";

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.GET, new HttpEntity<>(buildSignedHeaders("GET", path)), String.class);
            String body = response.getBody();
            if (body == null || body.isBlank()) {
                return null;
            }
            JsonNode root = MAPPER.readTree(body);
            JsonNode entry = root.isArray() && !root.isEmpty() ? root.get(0) : root;
            JsonNode basicPrice = entry.path("basicPrice");
            if (basicPrice.isNumber()) {
                return basicPrice.decimalValue();
            }
            return null;
        } catch (RestClientException ex) {
            throw new WealthException("Không kết nối được tới DNSE để lấy giá " + symbol + ", bạn thử lại sau nha!");
        } catch (Exception ex) {
            throw new WealthException("Lỗi đọc dữ liệu giá DNSE cho mã " + symbol + " ròi, bạn thử lại sau nha!");
        }
    }

    HttpHeaders buildSignedHeaders(String method, String path) {
        String dateHeader = RFC_DATE_FORMAT.format(Instant.now());
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String signature = sign(apiSecret, method, path, dateHeader, nonce);

        String signatureHeader = "Signature keyId=\"" + apiKey
                + "\",algorithm=\"hmac-sha256\",headers=\"(request-target) date\",signature=\""
                + signature + "\",nonce=\"" + nonce + "\"";

        HttpHeaders headers = new HttpHeaders();
        headers.set("Date", dateHeader);
        headers.set("X-Signature", signatureHeader);
        headers.set("x-api-key", apiKey);
        headers.set("Accept", "application/json");
        return headers;
    }

    static String sign(String secret, String method, String path, String dateValue, String nonce) {
        try {
            String signingString = "(request-target): " + method.toLowerCase(Locale.ROOT) + " " + path
                    + "\ndate: " + dateValue
                    + "\nnonce: " + nonce;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(signingString.getBytes(StandardCharsets.UTF_8));
            String base64 = Base64.getEncoder().encodeToString(digest);
            return URLEncoder.encode(base64, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new WealthException("Không thể ký yêu cầu tra cứu giá DNSE nha!");
        }
    }

    private static String normalizeSymbol(String rawSymbol) {
        if (rawSymbol == null || rawSymbol.isBlank()) {
            throw new WealthException("Nhập mã cổ phiếu giúp mình nha (VD: FPT, VCB, HPG)!");
        }
        String normalized = rawSymbol.trim().toUpperCase(Locale.ROOT);
        if (!SYMBOL_PATTERN.matcher(normalized).matches()) {
            throw new WealthException("Mã cổ phiếu chỉ gồm chữ và số (VD: FPT, VCB, HPG) nha!");
        }
        return normalized;
    }
}
