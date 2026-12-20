package com.finflow.core.wealth.service;

import com.finflow.core.auth.service.JwtService;
import com.finflow.core.exception.WealthUnauthorizedException;
import com.finflow.core.family.domain.User;
import com.finflow.core.family.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Xác định người dùng đang đăng nhập từ header Authorization (Bearer JWT).
 * Mọi API /api/wealth/** đều lấy User từ đây, không tin userId do client gửi lên.
 */
@Component
@RequiredArgsConstructor
public class WealthAuthResolver {
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public User resolve(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            throw new WealthUnauthorizedException("Bạn chưa đăng nhập hoặc phiên làm việc đã hết hạn, đăng nhập lại nha!");
        }

        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throw new WealthUnauthorizedException("Bạn chưa đăng nhập hoặc phiên làm việc đã hết hạn, đăng nhập lại nha!");
        }

        String email;
        try {
            email = jwtService.extractEmail(token);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new WealthUnauthorizedException("Phiên đăng nhập không hợp lệ hoặc đã hết hạn, đăng nhập lại giúp mình nha!");
        }

        if (email == null || email.isBlank()) {
            throw new WealthUnauthorizedException("Phiên đăng nhập không hợp lệ, đăng nhập lại giúp mình nha!");
        }

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new WealthUnauthorizedException("Hong tìm thấy tài khoản của bạn đâu ròi, đăng nhập lại nha!"));
    }
}
