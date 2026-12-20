package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.WealthSecuritySetting;
import com.finflow.core.wealth.dto.PinChangeRequest;
import com.finflow.core.wealth.dto.PinResetRequest;
import com.finflow.core.wealth.dto.PinSetupRequest;
import com.finflow.core.wealth.dto.PinStatusResponse;
import com.finflow.core.wealth.dto.PinVerifyRequest;
import com.finflow.core.wealth.repository.WealthSecuritySettingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class WealthPinServiceTest {

    @Mock
    private WealthSecuritySettingRepository settingRepository;

    private PasswordEncoder passwordEncoder;
    private WealthPinService service;
    private User user;
    private final Map<UUID, WealthSecuritySetting> store = new HashMap<>();

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        service = new WealthPinService(settingRepository, passwordEncoder);
        user = User.builder()
                .id(UUID.randomUUID())
                .email("owner@gmail.com")
                .password(passwordEncoder.encode("AccountPass123"))
                .build();

        lenient().when(settingRepository.findByUserId(any())).thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(0))));
        lenient().when(settingRepository.save(any(WealthSecuritySetting.class))).thenAnswer(inv -> {
            WealthSecuritySetting s = inv.getArgument(0);
            if (s.getId() == null) s.setId(UUID.randomUUID());
            store.put(s.getUserId(), s);
            return s;
        });
    }

    @Test
    @DisplayName("getStatus returns hasPin=false when user has never set a PIN")
    void getStatus_noPin_returnsFalse() {
        PinStatusResponse status = service.getStatus(user);

        assertThat(status.isHasPin()).isFalse();
        assertThat(status.isLocked()).isFalse();
        assertThat(status.getRemainingAttempts()).isEqualTo(5);
    }

    @Test
    @DisplayName("setupPin hashes a valid 6-digit PIN with BCrypt and never stores plaintext")
    void setupPin_validSixDigits_storesBcryptHash() {
        PinStatusResponse status = service.setupPin(user, PinSetupRequest.builder().pin("123456").autoLockMinutes(10).build());

        assertThat(status.isHasPin()).isTrue();
        assertThat(status.getAutoLockMinutes()).isEqualTo(10);
        WealthSecuritySetting saved = store.get(user.getId());
        assertThat(saved.getPinHash()).isNotEqualTo("123456");
        assertThat(passwordEncoder.matches("123456", saved.getPinHash())).isTrue();
    }

    @Test
    @DisplayName("setupPin rejects non-6-digit PINs")
    void setupPin_invalidFormat_throws() {
        assertThatThrownBy(() -> service.setupPin(user, PinSetupRequest.builder().pin("12345").build()))
                .isInstanceOf(WealthException.class);
        assertThatThrownBy(() -> service.setupPin(user, PinSetupRequest.builder().pin("12ab56").build()))
                .isInstanceOf(WealthException.class);
    }

    @Test
    @DisplayName("verifyPin resets failed attempts on correct PIN")
    void verifyPin_correctAfterFailures_resetsAttempts() {
        service.setupPin(user, PinSetupRequest.builder().pin("654321").build());

        assertThatThrownBy(() -> service.verifyPin(user, PinVerifyRequest.builder().pin("000000").build()))
                .isInstanceOf(WealthException.class);
        assertThat(service.getStatus(user).getRemainingAttempts()).isEqualTo(4);

        PinStatusResponse ok = service.verifyPin(user, PinVerifyRequest.builder().pin("654321").build());
        assertThat(ok.getRemainingAttempts()).isEqualTo(5);
        assertThat(ok.isLocked()).isFalse();
    }

    @Test
    @DisplayName("verifyPin locks for 15 minutes after 5 consecutive wrong attempts and blocks 6th attempt even with right PIN")
    void verifyPin_fiveWrongAttempts_locksOut() {
        service.setupPin(user, PinSetupRequest.builder().pin("112233").build());

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> service.verifyPin(user, PinVerifyRequest.builder().pin("999999").build()))
                    .isInstanceOf(WealthException.class);
        }

        PinStatusResponse locked = service.getStatus(user);
        assertThat(locked.isLocked()).isTrue();
        assertThat(locked.getRemainingAttempts()).isZero();
        assertThat(locked.getLockedUntil()).isNotNull();

        assertThatThrownBy(() -> service.verifyPin(user, PinVerifyRequest.builder().pin("112233").build()))
                .isInstanceOf(WealthException.class)
                .hasMessageContaining("phút");
    }

    @Test
    @DisplayName("changePin rejects wrong old PIN and updates hash when old PIN matches")
    void changePin_validatesOldPinAndUpdates() {
        service.setupPin(user, PinSetupRequest.builder().pin("111111").build());

        assertThatThrownBy(() -> service.changePin(user, PinChangeRequest.builder().oldPin("000000").newPin("222222").build()))
                .isInstanceOf(WealthException.class);

        service.changePin(user, PinChangeRequest.builder().oldPin("111111").newPin("222222").build());
        PinStatusResponse verified = service.verifyPin(user, PinVerifyRequest.builder().pin("222222").build());
        assertThat(verified.isHasPin()).isTrue();
    }

    @Test
    @DisplayName("resetOrDisablePin verifies account password before resetting or disabling PIN")
    void resetOrDisablePin_checksAccountPassword() {
        service.setupPin(user, PinSetupRequest.builder().pin("111111").build());

        assertThatThrownBy(() -> service.resetOrDisablePin(user, PinResetRequest.builder()
                .accountPassword("WrongPass").newPin("333333").build()))
                .isInstanceOf(WealthException.class);

        PinStatusResponse reset = service.resetOrDisablePin(user, PinResetRequest.builder()
                .accountPassword("AccountPass123").newPin("333333").build());
        assertThat(reset.isHasPin()).isTrue();
        assertThat(service.verifyPin(user, PinVerifyRequest.builder().pin("333333").build()).isLocked()).isFalse();

        PinStatusResponse disabled = service.resetOrDisablePin(user, PinResetRequest.builder()
                .accountPassword("AccountPass123").newPin(null).build());
        assertThat(disabled.isHasPin()).isFalse();
    }
}
