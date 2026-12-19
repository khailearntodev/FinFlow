package com.finflow.core.wealth.service;

import com.finflow.core.auth.service.JwtService;
import com.finflow.core.exception.WealthUnauthorizedException;
import com.finflow.core.family.domain.User;
import com.finflow.core.family.repository.UserRepository;
import io.jsonwebtoken.MalformedJwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WealthAuthResolverTest {

    @Mock
    private JwtService jwtService;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private WealthAuthResolver resolver;

    @Test
    @DisplayName("resolve returns the user for a valid Bearer token")
    void resolve_validToken_returnsUser() {
        User user = User.builder().id(UUID.randomUUID()).email("owner@gmail.com").build();
        when(jwtService.extractEmail("good-token")).thenReturn("owner@gmail.com");
        when(userRepository.findByEmail("owner@gmail.com")).thenReturn(Optional.of(user));

        assertThat(resolver.resolve("Bearer good-token")).isSameAs(user);
    }

    @Test
    @DisplayName("resolve rejects a missing Authorization header")
    void resolve_missingHeader_throwsUnauthorized() {
        assertThatThrownBy(() -> resolver.resolve(null)).isInstanceOf(WealthUnauthorizedException.class);
        verifyNoInteractions(jwtService, userRepository);
    }

    @Test
    @DisplayName("resolve rejects a header without the Bearer prefix")
    void resolve_wrongPrefix_throwsUnauthorized() {
        assertThatThrownBy(() -> resolver.resolve("Basic abc")).isInstanceOf(WealthUnauthorizedException.class);
        verifyNoInteractions(jwtService, userRepository);
    }

    @Test
    @DisplayName("resolve rejects an empty Bearer token")
    void resolve_emptyToken_throwsUnauthorized() {
        assertThatThrownBy(() -> resolver.resolve("Bearer    ")).isInstanceOf(WealthUnauthorizedException.class);
        verifyNoInteractions(jwtService, userRepository);
    }

    @Test
    @DisplayName("resolve rejects malformed, tampered or expired tokens")
    void resolve_invalidToken_throwsUnauthorized() {
        when(jwtService.extractEmail("bad-token")).thenThrow(new MalformedJwtException("bad"));

        assertThatThrownBy(() -> resolver.resolve("Bearer bad-token"))
                .isInstanceOf(WealthUnauthorizedException.class);
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("resolve rejects a valid token whose user no longer exists")
    void resolve_unknownUser_throwsUnauthorized() {
        when(jwtService.extractEmail("ghost-token")).thenReturn("ghost@gmail.com");
        when(userRepository.findByEmail("ghost@gmail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> resolver.resolve("Bearer ghost-token"))
                .isInstanceOf(WealthUnauthorizedException.class);
    }
}
