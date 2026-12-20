package com.finflow.core.overview.controller;

import com.finflow.core.exception.GlobalExceptionHandler;
import com.finflow.core.exception.WealthUnauthorizedException;
import com.finflow.core.family.domain.User;
import com.finflow.core.overview.dto.SystemOverviewResponse;
import com.finflow.core.overview.service.SystemOverviewService;
import com.finflow.core.wealth.service.WealthAuthResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SystemOverviewControllerTest {
    private static final String AUTH = "Bearer valid-token";

    private MockMvc mockMvc;
    private User user;

    @Mock
    private WealthAuthResolver authResolver;
    @Mock
    private SystemOverviewService systemOverviewService;

    @InjectMocks
    private SystemOverviewController controller;

    @BeforeEach
    void setUp() {
        user = User.builder().id(UUID.randomUUID()).email("owner@gmail.com").build();
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("GET /api/overview/summary returns 200 for authenticated user")
    void getSummary_authenticated_returnsOk() throws Exception {
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(systemOverviewService.getSummary(user)).thenReturn(SystemOverviewResponse.builder()
                .hasWealthPin(false)
                .netWorthSummary(SystemOverviewResponse.NetWorthSummary.builder()
                        .netWorth(new BigDecimal("12000000")).assetCount(1).topCategories(List.of()).build())
                .actionItems(List.of())
                .recentActivities(List.of())
                .build());

        mockMvc.perform(get("/api/overview/summary").header("Authorization", AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.netWorthSummary.netWorth").value(12000000))
                .andExpect(jsonPath("$.hasWealthPin").value(false));
    }

    @Test
    @DisplayName("GET /api/overview/summary returns 401 without valid JWT")
    void getSummary_unauthenticated_returns401() throws Exception {
        when(authResolver.resolve(any())).thenThrow(new WealthUnauthorizedException("Bạn chưa đăng nhập nha!"));

        mockMvc.perform(get("/api/overview/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Bạn chưa đăng nhập nha!"));
        verifyNoInteractions(systemOverviewService);
    }
}
