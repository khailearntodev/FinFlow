package com.finflow.core.wealth.dto;

import lombok.Builder;
import lombok.Data;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class AiAdviceResponse {
    private int dailyLimit;
    private int usedToday;
    private int remainingToday;
    private boolean anyProviderConfigured;
    private AdviceItem latest;
    private List<AdviceItem> history;

    @Data
    @Builder
    public static class AdviceItem {
        private UUID id;
        private int healthScore;
        private String summary;
        private List<String> strengths;
        private List<String> risks;
        private List<String> actionPlan;
        private String providerUsed;
        private String modelUsed;
        private ZonedDateTime createdAt;
    }
}
