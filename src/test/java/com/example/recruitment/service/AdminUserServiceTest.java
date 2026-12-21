package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.admin.AdminUserResponse;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.entity.enums.UserStatus;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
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
}
