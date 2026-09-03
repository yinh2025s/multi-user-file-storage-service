package com.vtfilestorage.auth;

import com.vtfilestorage.security.JwtService;
import com.vtfilestorage.user.UserAccount;
import com.vtfilestorage.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final JwtService jwtService = mock(JwtService.class);
    private final AuthService authService = new AuthService(userRepository, passwordEncoder, jwtService);

    @Test
    void registersUserWithHashedPassword() {
        when(userRepository.existsByEmail("student@example.com")).thenReturn(false);
        when(userRepository.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.createToken(any(UUID.class), any(String.class))).thenReturn("signed-token");

        AuthResponse response = authService.register(new RegisterRequest(" Student@Example.com ", "password123"));

        assertThat(response.email()).isEqualTo("student@example.com");
        assertThat(response.accessToken()).isEqualTo("signed-token");
        verify(userRepository).save(any(UserAccount.class));
    }

    @Test
    void rejectsInvalidPassword() {
        UserAccount user = new UserAccount(
                UUID.randomUUID(),
                "student@example.com",
                passwordEncoder.encode("correct-password"),
                Instant.now()
        );
        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("student@example.com", "wrong-password")))
                .isInstanceOf(InvalidCredentialsException.class);
    }
}
