package com.finflow.core.wealth.controller;

import com.finflow.core.exception.GlobalExceptionHandler;
import com.finflow.core.exception.WealthException;
import com.finflow.core.exception.WealthUnauthorizedException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.AssetRequest;
import com.finflow.core.wealth.dto.AssetResponse;
import com.finflow.core.wealth.dto.AssetTransactionRequest;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.service.WealthAssetService;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.service.WealthExportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class WealthAssetControllerTest {

    private static final String AUTH = "Bearer valid-token";

    private MockMvc mockMvc;
    private User user;

    @Mock
    private WealthAuthResolver authResolver;
    @Mock
    private WealthAssetService assetService;
    @Mock
    private WealthExportService exportService;

    @InjectMocks
    private WealthAssetController controller;

    @BeforeEach
    void setUp() {
        user = User.builder().id(UUID.randomUUID()).email("owner@gmail.com").build();
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("GET /api/wealth/overview returns 200 with net worth for an authenticated user")
    void overview_authenticated_returnsOk() throws Exception {
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(assetService.getOverview(user)).thenReturn(WealthOverviewResponse.builder()
                .totalAssets(new BigDecimal("10000000"))
                .netWorth(new BigDecimal("10000000"))
                .assetCount(2)
                .byType(List.of())
                .byGroup(List.of())
                .history(List.of())
                .topAssets(List.of())
                .build());

        mockMvc.perform(get("/api/wealth/overview").header("Authorization", AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.netWorth").value(10000000))
                .andExpect(jsonPath("$.assetCount").value(2));
    }

    @Test
    @DisplayName("Requests without a valid token are answered with 401 and never reach the service")
    void overview_unauthenticated_returns401() throws Exception {
        when(authResolver.resolve(any())).thenThrow(new WealthUnauthorizedException("Bạn chưa đăng nhập nha!"));

        mockMvc.perform(get("/api/wealth/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Bạn chưa đăng nhập nha!"));

        verifyNoInteractions(assetService);
    }

    @Test
    @DisplayName("GET /api/wealth/assets passes the type filter and includeArchived flag")
    void listAssets_withFilters_delegatesToService() throws Exception {
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(assetService.listAssets(user, AssetType.GOLD, true)).thenReturn(List.of());

        mockMvc.perform(get("/api/wealth/assets")
                        .header("Authorization", AUTH)
                        .param("type", "GOLD")
                        .param("includeArchived", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(assetService).listAssets(user, AssetType.GOLD, true);
    }

    @Test
    @DisplayName("GET /api/wealth/assets with an unknown type returns 400 instead of 500")
    void listAssets_unknownType_returns400() throws Exception {
        mockMvc.perform(get("/api/wealth/assets").header("Authorization", AUTH).param("type", "UNICORN"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/wealth/assets creates an asset for a valid payload")
    void createAsset_validPayload_returnsOk() throws Exception {
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(assetService.createAsset(eq(user), any(AssetRequest.class))).thenReturn(AssetResponse.builder()
                .id(UUID.randomUUID())
                .name("Sổ tiết kiệm MB")
                .assetType(AssetType.SAVINGS)
                .currentValue(new BigDecimal("50000000"))
                .build());

        String payload = """
                {
                  "name": "Sổ tiết kiệm MB",
                  "assetType": "SAVINGS",
                  "currentValue": 50000000,
                  "annualInterestRate": 5.6
                }
                """;

        mockMvc.perform(post("/api/wealth/assets")
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sổ tiết kiệm MB"))
                .andExpect(jsonPath("$.assetType").value("SAVINGS"));
    }

    @Test
    @DisplayName("POST /api/wealth/assets returns 400 with a friendly message when the name is blank")
    void createAsset_blankName_returns400() throws Exception {
        String payload = """
                { "name": "  ", "assetType": "CASH", "currentValue": 1000 }
                """;

        mockMvc.perform(post("/api/wealth/assets")
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Đặt tên cho tài sản nha, để trống hong được đâu!"));

        verifyNoInteractions(assetService);
    }

    @Test
    @DisplayName("POST /api/wealth/assets returns 400 for an unknown asset type in the body")
    void createAsset_unknownType_returns400() throws Exception {
        String payload = """
                { "name": "Lạ", "assetType": "UNICORN", "currentValue": 1000 }
                """;

        mockMvc.perform(post("/api/wealth/assets")
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/wealth/assets returns 400 when the current value is negative")
    void createAsset_negativeValue_returns400() throws Exception {
        String payload = """
                { "name": "Âm", "assetType": "CASH", "currentValue": -5 }
                """;

        mockMvc.perform(post("/api/wealth/assets")
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Giá trị hiện tại không được âm nha!"));
    }

    @Test
    @DisplayName("PUT /api/wealth/assets/{id} updates the asset")
    void updateAsset_validPayload_returnsOk() throws Exception {
        UUID id = UUID.randomUUID();
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(assetService.updateAsset(eq(user), eq(id), any(AssetRequest.class))).thenReturn(AssetResponse.builder()
                .id(id)
                .name("Vàng SJC")
                .build());

        mockMvc.perform(put("/api/wealth/assets/{id}", id)
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Vàng SJC", "assetType": "GOLD", "currentValue": 12000000 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Vàng SJC"));
    }

    @Test
    @DisplayName("POST /api/wealth/assets/{id}/transactions records a transaction")
    void recordTransaction_validPayload_returnsOk() throws Exception {
        UUID id = UUID.randomUUID();
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(assetService.recordTransaction(eq(user), eq(id), any(AssetTransactionRequest.class)))
                .thenReturn(AssetResponse.builder().id(id).currentValue(new BigDecimal("12000000")).build());

        mockMvc.perform(post("/api/wealth/assets/{id}/transactions", id)
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "type": "DEPOSIT", "amount": 2000000, "note": "Góp tháng 12" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentValue").value(12000000));
    }

    @Test
    @DisplayName("Business rule violations from the service are mapped to 400 with the message")
    void recordTransaction_serviceRejects_returns400() throws Exception {
        UUID id = UUID.randomUUID();
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(assetService.recordTransaction(eq(user), eq(id), any(AssetTransactionRequest.class)))
                .thenThrow(new WealthException("Rút nhiều hơn số đang có á!"));

        mockMvc.perform(post("/api/wealth/assets/{id}/transactions", id)
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "type": "WITHDRAW", "amount": 999999999 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Rút nhiều hơn số đang có á!"));
    }

    @Test
    @DisplayName("POST transactions without an amount returns 400")
    void recordTransaction_missingAmount_returns400() throws Exception {
        mockMvc.perform(post("/api/wealth/assets/{id}/transactions", UUID.randomUUID())
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "type": "DEPOSIT" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Nhập số tiền giúp mình nha!"));
    }

    @Test
    @DisplayName("GET /api/wealth/assets/{id}/transactions lists the history")
    void listTransactions_returnsHistory() throws Exception {
        UUID id = UUID.randomUUID();
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(assetService.listTransactions(user, id)).thenReturn(List.of());

        mockMvc.perform(get("/api/wealth/assets/{id}/transactions", id).header("Authorization", AUTH))
                .andExpect(status().isOk());

        verify(assetService).listTransactions(user, id);
    }

    @Test
    @DisplayName("DELETE /api/wealth/assets/{id} archives by default and deletes permanently on request")
    void deleteAsset_supportsArchiveAndPermanent() throws Exception {
        UUID id = UUID.randomUUID();
        when(authResolver.resolve(AUTH)).thenReturn(user);

        mockMvc.perform(delete("/api/wealth/assets/{id}", id).header("Authorization", AUTH))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/wealth/assets/{id}", id).header("Authorization", AUTH).param("permanent", "true"))
                .andExpect(status().isNoContent());

        verify(assetService).deleteAsset(user, id, false);
        verify(assetService).deleteAsset(user, id, true);
    }

    @Test
    @DisplayName("POST /api/wealth/assets/{id}/restore restores an archived asset")
    void restoreAsset_returnsOk() throws Exception {
        UUID id = UUID.randomUUID();
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(assetService.restoreAsset(user, id)).thenReturn(AssetResponse.builder().id(id).archived(false).build());

        mockMvc.perform(post("/api/wealth/assets/{id}/restore", id).header("Authorization", AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(false));
    }
}
