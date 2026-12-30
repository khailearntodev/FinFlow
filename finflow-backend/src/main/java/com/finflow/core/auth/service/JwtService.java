package com.finflow.core.auth.service;

import com.finflow.core.family.domain.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String secretKet;

    @Value("${jwt.expiration-days:90}")
    private long expirationDays = 90L;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secretKet.getBytes());
    }

    public String generateToken(User user) {
        long now = System.currentTimeMillis();
        long expirationMs = Math.max(1L, expirationDays) * 24L * 60L * 60L * 1000L;
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("fullName", user.getFullName())
                .claim("role", user.getRole().name())
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationMs))
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * Xác thực chữ ký + hạn dùng của token và trả về email (subject).
     * Ném JwtException / IllegalArgumentException nếu token sai, hỏng hoặc hết hạn.
     */
    public String extractEmail(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }
}
