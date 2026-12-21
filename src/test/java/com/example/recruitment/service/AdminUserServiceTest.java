package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.admin.AdminUserResponse;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.entity.enums.UserStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.RefreshTokenRepository;
import com.example.recruitment.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

	@Mock
	private UserRepository userRepository;

	@Mock
	private RefreshTokenRepository refreshTokenRepository;

	@InjectMocks
	private AdminUserService adminUserService;

	@Test
	void searchEscapesTheQueryCapsThePageSizeAndMapsTheUsers() {
		User user = new User("a_b@example.com", "hash", UserRole.CANDIDATE);
		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		when(userRepository.search(eq(UserRole.CANDIDATE), eq(UserStatus.ACTIVE), eq("%a!_b%"), pageable.capture()))
				.thenReturn(new PageImpl<>(List.of(user)));

		PageResponse<AdminUserResponse> response = adminUserService.search(
				UserRole.CANDIDATE, UserStatus.ACTIVE, " A_B ", -1, 1000);

		assertThat(response.items()).singleElement().satisfies(item -> {
			assertThat(item.email()).isEqualTo("a_b@example.com");
			assertThat(item.emailVerified()).isFalse();
		});
		assertThat(pageable.getValue().getPageNumber()).isZero();
		assertThat(pageable.getValue().getPageSize()).isEqualTo(AdminUserService.MAX_PAGE_SIZE);
		verify(userRepository).search(eq(UserRole.CANDIDATE), eq(UserStatus.ACTIVE), eq("%a!_b%"), eq(pageable.getValue()));
	}

	@Test
	void updateStatusLocksAUserAndRevokesTheirTokens() {
		User user = new User("user@example.com", "hash", UserRole.CANDIDATE);
		when(userRepository.findById(7L)).thenReturn(Optional.of(user));

		adminUserService.updateStatus(7L, UserStatus.LOCKED);

		assertThat(user.getStatus()).isEqualTo(UserStatus.LOCKED);
		verify(refreshTokenRepository).revokeAllActiveByUserId(eq(7L), any());
	}

	@Test
	void updateStatusRejectsAdminAccounts() {
		User admin = new User("admin@example.com", "hash", UserRole.ADMIN);
		UserStatus before = admin.getStatus();
		when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

		assertThatThrownBy(() -> adminUserService.updateStatus(1L, UserStatus.LOCKED))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
					assertThat(ex.getCode()).isEqualTo("ADMIN_STATUS_PROTECTED");
				});
		assertThat(admin.getStatus()).isEqualTo(before);
		verifyNoInteractions(refreshTokenRepository);
	}
}
