package com.finflow.core.wealth.service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.ai.LlmProviderClient;
import com.finflow.core.wealth.domain.AiAdviceRecord;
import com.finflow.core.wealth.dto.AiAdviceResponse;
import com.finflow.core.wealth.dto.FinancialGoalResponse;
import com.finflow.core.wealth.dto.RiskProfileResponse;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.repository.AiAdviceRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class WealthAiAdvisorService {
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String SYSTEM_PROMPT = """
            Bạn là trợ lý phân tích sức khỏe tài chính cá nhân cho ứng dụng FinFlow tại Việt Nam.
            Nhiệm vụ: dựa trên dữ liệu danh mục đã ẩn danh, đánh giá ngắn gọn, khách quan bằng tiếng Việt có dấu.
            QUY TẮC BẮT BUỘC:
            - Chỉ nhận xét về phân bổ tài sản, thanh khoản, tỷ lệ nợ/tài sản, quỹ dự phòng và độ lệch so với khẩu vị rủi ro.
            - TUYỆT ĐỐI KHÔNG khuyến nghị mua hoặc bán bất kỳ mã cổ phiếu, mã coin hay dự án cụ thể nào.
            - Chỉ trả về JSON hợp lệ theo đúng cấu trúc sau (không kèm chữ thừa ngoài JSON):
            {
              "healthScore": 75,
              "summary": "Nhận xét tổng quan 2-3 câu ngắn gọn.",
              "strengths": ["Điểm mạnh 1", "Điểm mạnh 2", "Điểm mạnh 3"],
              "risks": ["Rủi ro 1", "Rủi ro 2", "Rủi ro 3"],
              "actionPlan": ["Hành động tháng tới 1", "Hành động tháng tới 2", "Hành động tháng tới 3"]
            }
            """;

    private final List<LlmProviderClient> providers;
    private final AiAdviceRecordRepository adviceRepository;
    private final WealthAssetService assetService;
    private final WealthRiskProfileService riskProfileService;
    private final WealthGoalService goalService;

    @Value("${finflow.ai.daily-limit:3}")
    private int dailyLimit = 3;

    @Transactional(readOnly = true)
    public AiAdviceResponse getAdvisorOverview(User user) {
        List<AiAdviceResponse.AdviceItem> history = adviceRepository
                .findTop10ByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toItem)
                .toList();

        int usedToday = countUsedToday(user);
        int remaining = dailyLimit <= 0 ? 99 : Math.max(0, dailyLimit - usedToday);
        boolean anyConfigured = providers.stream().anyMatch(LlmProviderClient::isConfigured);

        return AiAdviceResponse.builder()
                .dailyLimit(dailyLimit)
                .usedToday(usedToday)
                .remainingToday(remaining)
                .anyProviderConfigured(anyConfigured)
                .latest(history.isEmpty() ? null : history.get(0))
                .history(history)
                .build();
    }

    @Transactional
    public AiAdviceResponse.AdviceItem analyze(User user) {
        if (dailyLimit > 0) {
            int usedToday = countUsedToday(user);
            if (usedToday >= dailyLimit) {
                throw new WealthException("Hôm nay bạn đã dùng hết " + dailyLimit + " lượt phân tích AI ròi, mai quay lại nha!");
            }
        }

        List<LlmProviderClient> configuredProviders = providers.stream()
                .filter(LlmProviderClient::isConfigured)
                .toList();
        if (configuredProviders.isEmpty()) {
            throw new WealthException("Cố vấn AI chưa được cấu hình khóa API (GEMINI_API_KEY / GROQ_API_KEY / OPENROUTER_API_KEY) trong .env nha!");
        }

        String anonymizedSnapshot = buildAnonymizedSnapshotJson(user);
        String userPrompt = "Hãy phân tích danh mục tài chính cá nhân sau (đơn vị VND, đã ẩn danh):\n" + anonymizedSnapshot;

        ParsedAdvice parsed = null;
        String usedProvider = null;
        String usedModel = null;

        for (LlmProviderClient client : configuredProviders) {
            try {
                String raw = client.generateStructuredJson(SYSTEM_PROMPT, userPrompt);
                parsed = parseAdviceJson(raw);
                usedProvider = client.providerName();
                usedModel = client.modelName();
                break;
            } catch (Exception ex) {
                log.warn("LLM provider {} thất bại, đang chuyển sang nhà cung cấp dự phòng: {}",
                        client.providerName(), ex.getMessage());
            }
        }

        if (parsed == null) {
            throw new WealthException("Các dịch vụ Cố vấn AI hiện đang bận hết ròi, bạn thử lại sau ít phút nha!");
        }

        AiAdviceRecord record = AiAdviceRecord.builder()
                .userId(user.getId())
                .healthScore(parsed.healthScore())
                .summary(parsed.summary())
                .strengthsJson(writeJsonList(parsed.strengths()))
                .risksJson(writeJsonList(parsed.risks()))
                .actionPlanJson(writeJsonList(parsed.actionPlan()))
                .portfolioSnapshotJson(anonymizedSnapshot)
                .providerUsed(usedProvider)
                .modelUsed(usedModel)
                .build();

        return toItem(adviceRepository.save(record));
    }

    /**
     * Dựng bản tóm tắt danh mục đã ẩn danh hóa 100%: tuyệt đối không đưa tên, email, SĐT, số tài khoản.
     */
    String buildAnonymizedSnapshotJson(User user) {
        WealthOverviewResponse overview = assetService.getOverview(user);
        RiskProfileResponse risk = riskProfileService.getProfile(user);
        List<FinancialGoalResponse> goals = goalService.listGoals(user);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("totalAssetsVnd", overview.getTotalAssets());
        payload.put("totalLiabilitiesVnd", overview.getTotalLiabilities());
        payload.put("netWorthVnd", overview.getNetWorth());
        payload.put("debtToAssetRatioPct", overview.getDebtToAssetRatio());
        payload.put("profitLossPct", overview.getProfitLossPercent());
        payload.put("liquidAssetsVnd", overview.getLiquidAssets());
        payload.put("assetCount", overview.getAssetCount());
        payload.put("allocationByGroupPct", overview.getByGroup());

        if (risk != null && risk.isConfigured()) {
            payload.put("riskProfile", Map.of(
                    "mascot", risk.getMascotName(),
                    "label", risk.getProfileLabel(),
                    "score", risk.getRiskScore(),
                    "rebalanceNeeded", risk.isRebalanceNeeded(),
                    "targetAllocationPct", risk.getTargetAllocation(),
                    "driftsPct", risk.getDrifts()
            ));
        }
        if (goals != null && !goals.isEmpty()) {
            payload.put("goalsCount", goals.size());
            payload.put("goalsBehindSchedule", goals.stream().filter(FinancialGoalResponse::isBehindSchedule).count());
        }

        try {
            return MAPPER.writeValueAsString(payload);
        } catch (Exception ex) {
            return "{}";
        }
    }

    static ParsedAdvice parseAdviceJson(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Empty AI output");
        }
        String cleaned = raw.trim();
        if (cleaned.startsWith("```")) {
            int firstNewline = cleaned.indexOf('\n');
            if (firstNewline > 0) {
                cleaned = cleaned.substring(firstNewline + 1);
            }
            if (cleaned.endsWith("```")) {
                cleaned = cleaned.substring(0, cleaned.length() - 3);
            }
            cleaned = cleaned.trim();
        }
        try {
            JsonNode root = MAPPER.readTree(cleaned);
            int score = Math.max(0, Math.min(100, root.path("healthScore").asInt(50)));
            String summary = root.path("summary").asText("").trim();
            if (summary.isBlank()) {
                throw new IllegalArgumentException("Missing summary in AI response");
            }
            return new ParsedAdvice(
                    score,
                    summary,
                    readStringArray(root.path("strengths")),
                    readStringArray(root.path("risks")),
                    readStringArray(root.path("actionPlan"))
            );
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid JSON from AI provider", ex);
        }
    }

    private int countUsedToday(User user) {
        ZonedDateTime startOfDay = LocalDate.now(VN).atStartOfDay(VN);
        return (int) adviceRepository.countByUserIdAndCreatedAtAfter(user.getId(), startOfDay);
    }

    private AiAdviceResponse.AdviceItem toItem(AiAdviceRecord record) {
        return AiAdviceResponse.AdviceItem.builder()
                .id(record.getId())
                .healthScore(record.getHealthScore())
                .summary(record.getSummary())
                .strengths(readJsonList(record.getStrengthsJson()))
                .risks(readJsonList(record.getRisksJson()))
                .actionPlan(readJsonList(record.getActionPlanJson()))
                .providerUsed(record.getProviderUsed())
                .modelUsed(record.getModelUsed())
                .createdAt(record.getCreatedAt())
                .build();
    }

    private static List<String> readStringArray(JsonNode node) {
        List<String> list = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode child : node) {
                String text = child.asText("").trim();
                if (!text.isEmpty()) list.add(text);
            }
        }
        return list;
    }

    private static String writeJsonList(List<String> items) {
        try {
            return MAPPER.writeValueAsString(items);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private static List<String> readJsonList(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            return MAPPER.readValue(raw, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    record ParsedAdvice(
            int healthScore,
            String summary,
            List<String> strengths,
            List<String> risks,
            List<String> actionPlan
    ) {}
}
