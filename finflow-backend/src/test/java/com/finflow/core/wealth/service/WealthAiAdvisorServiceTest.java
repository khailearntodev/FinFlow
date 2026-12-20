package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.ai.LlmProviderClient;
import com.finflow.core.wealth.domain.AiAdviceRecord;
import com.finflow.core.wealth.dto.AiAdviceResponse;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.repository.AiAdviceRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WealthAiAdvisorServiceTest {

    private static final String VALID_JSON = """
            {
              "healthScore": 82,
              "summary": "Danh mục cân bằng tốt và có thanh khoản ổn.",
              "strengths": ["Quỹ dự phòng ổn", "Đa dạng hóa tốt", "Không có nợ xấu"],
              "risks": ["Tỷ trọng tiền mặt hơi cao"],
              "actionPlan": ["Phân bổ thêm vào nhóm tăng trưởng"]
            }
            """;

    @Mock
    private LlmProviderClient gemini;
    @Mock
    private LlmProviderClient groq;
    @Mock
    private LlmProviderClient openRouter;
    @Mock
    private AiAdviceRecordRepository adviceRepository;
    @Mock
    private WealthAssetService assetService;
    @Mock
    private WealthRiskProfileService riskProfileService;
    @Mock
    private WealthGoalService goalService;

    private WealthAiAdvisorService service;
    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(UUID.randomUUID())
                .fullName("Nguyễn Bí Mật")
                .email("secret.user@gmail.com")
                .phoneNumber("0912345678")
                .bankAccountNumber("999988887777")
                .build();

        service = new WealthAiAdvisorService(
                List.of(gemini, groq, openRouter),
                adviceRepository,
                assetService,
                riskProfileService,
                goalService
        );
        ReflectionTestUtils.setField(service, "dailyLimit", 3);

        lenient().when(gemini.providerName()).thenReturn("GEMINI");
        lenient().when(gemini.modelName()).thenReturn("gemini-2.5-flash");
        lenient().when(groq.providerName()).thenReturn("GROQ");
        lenient().when(groq.modelName()).thenReturn("llama-3.3-70b-versatile");
        lenient().when(openRouter.providerName()).thenReturn("OPENROUTER");
        lenient().when(openRouter.modelName()).thenReturn("google/gemini-2.0-flash-exp:free");

        lenient().when(adviceRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(0L);
        lenient().when(adviceRepository.save(any(AiAdviceRecord.class))).thenAnswer(inv -> {
            AiAdviceRecord r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });
        lenient().when(assetService.getOverview(user)).thenReturn(WealthOverviewResponse.builder()
                .totalAssets(new BigDecimal("100000000"))
                .totalLiabilities(new BigDecimal("10000000"))
                .netWorth(new BigDecimal("90000000"))
                .debtToAssetRatio(new BigDecimal("10.00"))
                .profitLossPercent(new BigDecimal("5.00"))
                .liquidAssets(new BigDecimal("30000000"))
                .assetCount(3)
                .byGroup(List.of())
                .build());
        lenient().when(riskProfileService.getProfile(user)).thenReturn(null);
        lenient().when(goalService.listGoals(user)).thenReturn(List.of());
    }

    @Test
    @DisplayName("Uses Gemini first and does not call Groq/OpenRouter when Gemini succeeds")
    void analyze_geminiSucceeds_shortCircuits() {
        when(gemini.isConfigured()).thenReturn(true);
        when(gemini.generateStructuredJson(anyString(), anyString())).thenReturn(VALID_JSON);

        AiAdviceResponse.AdviceItem item = service.analyze(user);

        assertThat(item.getProviderUsed()).isEqualTo("GEMINI");
        assertThat(item.getHealthScore()).isEqualTo(82);
        verify(groq, never()).generateStructuredJson(anyString(), anyString());
        verify(openRouter, never()).generateStructuredJson(anyString(), anyString());
    }

    @Test
    @DisplayName("Falls back to Groq when Gemini fails")
    void analyze_geminiFails_fallsBackToGroq() {
        when(gemini.isConfigured()).thenReturn(true);
        when(groq.isConfigured()).thenReturn(true);
        when(gemini.generateStructuredJson(anyString(), anyString())).thenThrow(new RuntimeException("429 Too Many Requests"));
        when(groq.generateStructuredJson(anyString(), anyString())).thenReturn(VALID_JSON);

        AiAdviceResponse.AdviceItem item = service.analyze(user);

        assertThat(item.getProviderUsed()).isEqualTo("GROQ");
        verify(openRouter, never()).generateStructuredJson(anyString(), anyString());
    }

    @Test
    @DisplayName("Falls back to OpenRouter when Gemini and Groq both fail or are unconfigured")
    void analyze_geminiAndGroqFail_fallsBackToOpenRouter() {
        when(gemini.isConfigured()).thenReturn(true);
        when(groq.isConfigured()).thenReturn(false);
        when(openRouter.isConfigured()).thenReturn(true);
        when(gemini.generateStructuredJson(anyString(), anyString())).thenThrow(new RuntimeException("Timeout"));
        when(openRouter.generateStructuredJson(anyString(), anyString()))
                .thenReturn("```json\n" + VALID_JSON + "\n```");

        AiAdviceResponse.AdviceItem item = service.analyze(user);

        assertThat(item.getProviderUsed()).isEqualTo("OPENROUTER");
        assertThat(item.getStrengths()).hasSize(3);
    }

    @Test
    @DisplayName("Throws friendly WealthException and saves nothing when no provider is configured or all fail")
    void analyze_allFail_throwsWithoutSavingFakeData() {
        when(gemini.isConfigured()).thenReturn(false);
        when(groq.isConfigured()).thenReturn(false);
        when(openRouter.isConfigured()).thenReturn(false);

        assertThatThrownBy(() -> service.analyze(user)).isInstanceOf(WealthException.class);
        verify(adviceRepository, never()).save(any());
    }

    @Test
    @DisplayName("Blocks analysis when daily quota is exceeded")
    void analyze_quotaExceeded_throws() {
        when(adviceRepository.countByUserIdAndCreatedAtAfter(any(), any())).thenReturn(3L);

        assertThatThrownBy(() -> service.analyze(user))
                .isInstanceOf(WealthException.class)
                .hasMessageContaining("hết 3 lượt");
    }

    @Test
    @DisplayName("Anonymized prompt sent to LLM never contains user PII (name, email, phone, bank account)")
    void analyze_promptContainsZeroPii() {
        when(gemini.isConfigured()).thenReturn(true);
        when(gemini.generateStructuredJson(anyString(), anyString())).thenReturn(VALID_JSON);

        service.analyze(user);

        ArgumentCaptor<String> userPromptCaptor = ArgumentCaptor.forClass(String.class);
        verify(gemini).generateStructuredJson(anyString(), userPromptCaptor.capture());
        String sent = userPromptCaptor.getValue();

        assertThat(sent).doesNotContain("Nguyễn Bí Mật");
        assertThat(sent).doesNotContain("secret.user@gmail.com");
        assertThat(sent).doesNotContain("0912345678");
        assertThat(sent).doesNotContain("999988887777");
        assertThat(sent).contains("totalAssetsVnd");
    }
}
