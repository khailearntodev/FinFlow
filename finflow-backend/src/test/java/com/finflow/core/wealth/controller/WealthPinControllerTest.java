package com.finflow.core.wealth.controller;

import com.finflow.core.exception.GlobalExceptionHandler;
import com.finflow.core.exception.WealthException;
import com.finflow.core.exception.WealthUnauthorizedException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.dto.PinChangeRequest;
import com.finflow.core.wealth.dto.PinResetRequest;
import com.finflow.core.wealth.dto.PinSetupRequest;
import com.finflow.core.wealth.dto.PinStatusResponse;
import com.finflow.core.wealth.dto.PinVerifyRequest;
import com.finflow.core.wealth.service.WealthAuthResolver;
import com.finflow.core.wealth.service.WealthPinService;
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

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class WealthPinControllerTest {
    private static final String AUTH = "Bearer valid-token";

    private MockMvc mockMvc;
    private User user;

    @Mock
    private WealthAuthResolver authResolver;
    @Mock
    private WealthPinService pinService;

    @InjectMocks
    private WealthPinController controller;

    @BeforeEach
    void setUp() {
        user = User.builder().id(UUID.randomUUID()).email("owner@gmail.com").build();
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("GET /api/wealth/pin/status returns 401 when unauthenticated")
    void status_unauthenticated_returns401() throws Exception {
        when(authResolver.resolve(any())).thenThrow(new WealthUnauthorizedException("Chưa đăng nhập nha!"));

        mockMvc.perform(get("/api/wealth/pin/status"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Chưa đăng nhập nha!"));
        verifyNoInteractions(pinService);
    }

    @Test
    @DisplayName("GET /api/wealth/pin/status returns status for authenticated user")
    void status_authenticated_returnsOk() throws Exception {
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(pinService.getStatus(user)).thenReturn(PinStatusResponse.builder()
                .hasPin(true).locked(false).remainingAttempts(5).autoLockMinutes(15).build());

        mockMvc.perform(get("/api/wealth/pin/status").header("Authorization", AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPin").value(true))
                .andExpect(jsonPath("$.remainingAttempts").value(5));
    }

    @Test
    @DisplayName("POST /api/wealth/pin/setup validates 6-digit format and returns 400 on invalid PIN")
    void setup_invalidPin_returns400() throws Exception {
        mockMvc.perform(post("/api/wealth/pin/setup")
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "pin": "123" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Mã khóa phải gồm đúng 6 chữ số nha!"));
        verifyNoInteractions(pinService);
    }

    @Test
    @DisplayName("POST /api/wealth/pin/setup succeeds for valid 6-digit PIN")
    void setup_validPin_returnsOk() throws Exception {
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(pinService.setupPin(eq(user), any(PinSetupRequest.class))).thenReturn(
                PinStatusResponse.builder().hasPin(true).remainingAttempts(5).autoLockMinutes(15).build());

        mockMvc.perform(post("/api/wealth/pin/setup")
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "pin": "123456" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPin").value(true));
    }

    @Test
    @DisplayName("POST /api/wealth/pin/verify maps wrong PIN to 400 with remaining attempts message")
    void verify_wrongPin_returns400() throws Exception {
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(pinService.verifyPin(eq(user), any(PinVerifyRequest.class)))
                .thenThrow(new WealthException("Sai mã khóa ròi, bạn còn 4 lần thử nữa nha!"));

        mockMvc.perform(post("/api/wealth/pin/verify")
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "pin": "000000" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Sai mã khóa ròi, bạn còn 4 lần thử nữa nha!"));
    }

    @Test
    @DisplayName("PUT /api/wealth/pin/change and POST /api/wealth/pin/reset succeed with valid payloads")
    void changeAndReset_valid_returnOk() throws Exception {
        when(authResolver.resolve(AUTH)).thenReturn(user);
        when(pinService.changePin(eq(user), any(PinChangeRequest.class)))
                .thenReturn(PinStatusResponse.builder().hasPin(true).remainingAttempts(5).autoLockMinutes(15).build());
        when(pinService.resetOrDisablePin(eq(user), any(PinResetRequest.class)))
                .thenReturn(PinStatusResponse.builder().hasPin(false).remainingAttempts(5).autoLockMinutes(15).build());

        mockMvc.perform(put("/api/wealth/pin/change")
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "oldPin": "111111", "newPin": "222222" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPin").value(true));

        mockMvc.perform(post("/api/wealth/pin/reset")
                        .header("Authorization", AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "accountPassword": "AccountPass123" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPin").value(false));
    }
}
