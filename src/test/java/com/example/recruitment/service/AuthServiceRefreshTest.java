package com.example.recruitment.service;

import com.example.recruitment.common.TokenUtils;
import com.example.recruitment.config.AppProperties;
import com.example.recruitment.dto.auth.TokenResponse;
import com.example.recruitment.entity.RefreshToken;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.UserStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.AccountTokenRepository;
import com.example.recruitment.repository.RefreshTokenRepository;
import com.example.recruitment.repository.UserRepository;
import com.example.recruitment.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceRefreshTest {

	private static final String RAW_TOKEN = "raw-refresh-token";
	private static final long GRACE_SECONDS = 30;

	@Mock
	private UserRepository userRepository;
	@Mock
	private RefreshTokenRepository refreshTokenRepository;
	@Mock
	private AccountTokenRepository accountTokenRepository;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private JwtService jwtService;
	@Mock
	private EmailSender emailSender;
	@Mock
	private User user;

	private AuthService authService;

	@BeforeEach
	void setUp() {
		AppProperties properties = new AppProperties(null, null,
				new AppProperties.Jwt("secret", 15, 14, GRACE_SECONDS), null, null, null);
		authService = new AuthService(userRepository, refreshTokenRepository, accountTokenRepository,
				passwordEncoder, jwtService, emailSender, properties);
		lenient().when(user.getId()).thenReturn(7L);
		lenient().when(user.getStatus()).thenReturn(UserStatus.ACTIVE);
		lenient().when(jwtService.createAccessToken(user)).thenReturn("access");
	}

	@Test
	void refresh_rotatesActiveToken() {
		RefreshToken current = storedToken(null, null);

		TokenResponse response = authService.refresh(RAW_TOKEN);

		assertThat(response.accessToken()).isEqualTo("access");
		assertThat(current.isRevoked()).isTrue();
		assertThat(current.getReplacedBy()).isNotNull();
	}

	@Test
	void refresh_acceptsRotatedTokenWithinGraceWindow() {
		LocalDateTime rotatedAt = LocalDateTime.now().minusSeconds(5);
		RefreshToken current = storedToken(rotatedAt, "next-id");

		TokenResponse response = authService.refresh(RAW_TOKEN);

		assertThat(response.refreshToken()).isNotBlank();
		assertThat(current.getRevokedAt()).isEqualTo(rotatedAt);
		assertThat(current.getReplacedBy()).isEqualTo("next-id");
		verify(refreshTokenRepository, never()).revokeAllActiveByUserId(anyLong(), any());
	}

	@Test
	void refresh_revokesAllSessionsWhenRotatedTokenReusedAfterGraceWindow() {
		storedToken(LocalDateTime.now().minusSeconds(GRACE_SECONDS + 10), "next-id");

		assertThatThrownBy(() -> authService.refresh(RAW_TOKEN))
				.isInstanceOf(ApiException.class)
				.hasMessageContaining("đăng nhập lại");
		verify(refreshTokenRepository).revokeAllActiveByUserId(any(), any());
	}

	@Test
	void refresh_rejectsTokenRevokedByLogoutEvenWithinGraceWindow() {
		storedToken(LocalDateTime.now().minusSeconds(1), null);

		assertThatThrownBy(() -> authService.refresh(RAW_TOKEN)).isInstanceOf(ApiException.class);
		verify(refreshTokenRepository, never()).revokeAllActiveByUserId(anyLong(), any());
	}

	private RefreshToken storedToken(LocalDateTime revokedAt, String replacedBy) {
		RefreshToken token = new RefreshToken("current-id", user, TokenUtils.sha256Hex(RAW_TOKEN),
				LocalDateTime.now().plusDays(1));
		token.setRevokedAt(revokedAt);
		token.setReplacedBy(replacedBy);
		when(refreshTokenRepository.findByTokenHash(TokenUtils.sha256Hex(RAW_TOKEN))).thenReturn(Optional.of(token));
		return token;
	}
}
