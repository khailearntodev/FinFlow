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
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class WealthPinService {
    static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final int MAX_FAILED_ATTEMPTS = 5;
    static final int LOCK_DURATION_MINUTES = 15;
    static final int DEFAULT_AUTO_LOCK_MINUTES = 15;
    private static final Pattern SIX_DIGITS = Pattern.compile("^\\d{6}$");

    private final WealthSecuritySettingRepository settingRepository;
    private final PasswordEncoder passwordEncoder;

    ZonedDateTime now() {
        return ZonedDateTime.now(VIETNAM_ZONE);
    }

    @Transactional(readOnly = true)
    public PinStatusResponse getStatus(User user) {
        WealthSecuritySetting setting = settingRepository.findByUserId(user.getId()).orElse(null);
        return toStatus(setting);
    }

    @Transactional
    public PinStatusResponse setupPin(User user, PinSetupRequest request) {
        validateSixDigits(request.getPin());
        WealthSecuritySetting setting = settingRepository.findByUserId(user.getId()).orElse(null);
        if (setting != null && setting.getPinHash() != null && !setting.getPinHash().isBlank()) {
            throw new WealthException("Bạn đã bật mã khóa 6 số rồi, muốn đổi thì dùng mục Đổi mã khóa nha!");
        }

        if (setting == null) {
            setting = WealthSecuritySetting.builder().userId(user.getId()).build();
        }
        setting.setPinHash(passwordEncoder.encode(request.getPin()));
        setting.setFailedAttempts(0);
        setting.setLockedUntil(null);
        setting.setAutoLockMinutes(normalizeAutoLock(request.getAutoLockMinutes()));

        return toStatus(settingRepository.save(setting));
    }

    /**
     * Quan trọng: noRollbackFor = WealthException để số lần nhập sai và thời điểm khóa tạm
     * vẫn được lưu xuống DB khi người dùng nhập sai mã PIN.
     */
    @Transactional(noRollbackFor = WealthException.class)
    public PinStatusResponse verifyPin(User user, PinVerifyRequest request) {
        validateSixDigits(request.getPin());
        WealthSecuritySetting setting = requireActivePin(user);
        ZonedDateTime currentTime = now();

        if (isLocked(setting, currentTime)) {
            long minsLeft = Math.max(1, Duration.between(currentTime, setting.getLockedUntil()).toMinutes() + 1);
            throw new WealthException("Bạn nhập sai nhiều lần quá ròi, chờ khoảng " + minsLeft + " phút nữa thử lại nha!");
        }

        // Hết thời gian khóa tạm trước đó thì reset bộ đếm về 0 trước khi kiểm tra
        if (setting.getLockedUntil() != null && !currentTime.isBefore(setting.getLockedUntil())) {
            setting.setFailedAttempts(0);
            setting.setLockedUntil(null);
        }

        if (!passwordEncoder.matches(request.getPin(), setting.getPinHash())) {
            int nextAttempts = setting.getFailedAttempts() + 1;
            setting.setFailedAttempts(nextAttempts);
            if (nextAttempts >= MAX_FAILED_ATTEMPTS) {
                setting.setLockedUntil(currentTime.plusMinutes(LOCK_DURATION_MINUTES));
                settingRepository.save(setting);
                throw new WealthException("Nhập sai 5 lần liên tiếp ròi, mã khóa tạm nghỉ 15 phút cho an toàn nha!");
            }
            settingRepository.save(setting);
            int remaining = MAX_FAILED_ATTEMPTS - nextAttempts;
            throw new WealthException("Sai mã khóa ròi, bạn còn " + remaining + " lần thử nữa nha!");
        }

        setting.setFailedAttempts(0);
        setting.setLockedUntil(null);
        return toStatus(settingRepository.save(setting));
    }

    @Transactional(noRollbackFor = WealthException.class)
    public PinStatusResponse changePin(User user, PinChangeRequest request) {
        validateSixDigits(request.getOldPin());
        validateSixDigits(request.getNewPin());
        if (request.getOldPin().equals(request.getNewPin())) {
            throw new WealthException("Mã khóa mới trùng mã cũ ròi, chọn mã khác nha!");
        }

        WealthSecuritySetting setting = requireActivePin(user);
        ZonedDateTime currentTime = now();
        if (isLocked(setting, currentTime)) {
            long minsLeft = Math.max(1, Duration.between(currentTime, setting.getLockedUntil()).toMinutes() + 1);
            throw new WealthException("Mã khóa đang tạm nghỉ " + minsLeft + " phút do nhập sai nhiều lần nha!");
        }

        if (!passwordEncoder.matches(request.getOldPin(), setting.getPinHash())) {
            int nextAttempts = setting.getFailedAttempts() + 1;
            setting.setFailedAttempts(nextAttempts);
            if (nextAttempts >= MAX_FAILED_ATTEMPTS) {
                setting.setLockedUntil(currentTime.plusMinutes(LOCK_DURATION_MINUTES));
            }
            settingRepository.save(setting);
            throw new WealthException("Mã khóa cũ không đúng ròi, kiểm tra lại nha!");
        }

        setting.setPinHash(passwordEncoder.encode(request.getNewPin()));
        setting.setFailedAttempts(0);
        setting.setLockedUntil(null);
        return toStatus(settingRepository.save(setting));
    }

    @Transactional
    public PinStatusResponse resetOrDisablePin(User user, PinResetRequest request) {
        if (request.getAccountPassword() == null || request.getAccountPassword().isBlank()) {
            throw new WealthException("Nhập mật khẩu tài khoản để xác nhận giúp mình nha!");
        }
        if (!passwordEncoder.matches(request.getAccountPassword(), user.getPassword())) {
            throw new WealthException("Mật khẩu tài khoản không đúng ròi, kiểm tra lại nha!");
        }

        WealthSecuritySetting setting = settingRepository.findByUserId(user.getId())
                .orElseGet(() -> WealthSecuritySetting.builder().userId(user.getId()).build());

        if (request.getNewPin() != null && !request.getNewPin().isBlank()) {
            validateSixDigits(request.getNewPin());
            setting.setPinHash(passwordEncoder.encode(request.getNewPin()));
        } else {
            setting.setPinHash(null);
        }
        setting.setFailedAttempts(0);
        setting.setLockedUntil(null);

        return toStatus(settingRepository.save(setting));
    }

    private WealthSecuritySetting requireActivePin(User user) {
        return settingRepository.findByUserId(user.getId())
                .filter(s -> s.getPinHash() != null && !s.getPinHash().isBlank())
                .orElseThrow(() -> new WealthException("Bạn chưa thiết lập mã khóa 6 số cho Tài sản cá nhân nha!"));
    }

    private boolean isLocked(WealthSecuritySetting setting, ZonedDateTime currentTime) {
        return setting.getLockedUntil() != null && currentTime.isBefore(setting.getLockedUntil());
    }

    private PinStatusResponse toStatus(WealthSecuritySetting setting) {
        if (setting == null || setting.getPinHash() == null || setting.getPinHash().isBlank()) {
            return PinStatusResponse.builder()
                    .hasPin(false)
                    .locked(false)
                    .lockedUntil(null)
                    .remainingAttempts(MAX_FAILED_ATTEMPTS)
                    .autoLockMinutes(DEFAULT_AUTO_LOCK_MINUTES)
                    .build();
        }
        ZonedDateTime currentTime = now();
        boolean locked = isLocked(setting, currentTime);
        int effectiveFailed = (setting.getLockedUntil() != null && !locked) ? 0 : setting.getFailedAttempts();
        int remaining = locked ? 0 : Math.max(0, MAX_FAILED_ATTEMPTS - effectiveFailed);
        return PinStatusResponse.builder()
                .hasPin(true)
                .locked(locked)
                .lockedUntil(locked ? setting.getLockedUntil() : null)
                .remainingAttempts(remaining)
                .autoLockMinutes(setting.getAutoLockMinutes())
                .build();
    }

    private void validateSixDigits(String pin) {
        if (pin == null || !SIX_DIGITS.matcher(pin).matches()) {
            throw new WealthException("Mã khóa phải gồm đúng 6 chữ số nha!");
        }
    }

    private int normalizeAutoLock(Integer minutes) {
        if (minutes == null || minutes < 1 || minutes > 120) {
            return DEFAULT_AUTO_LOCK_MINUTES;
        }
        return minutes;
    }
}
