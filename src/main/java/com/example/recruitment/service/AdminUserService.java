package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.admin.AdminUserResponse;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.entity.enums.UserStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.RefreshTokenRepository;
import com.example.recruitment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AdminUserService {

	/** Upper bound for the page size of the admin list. */
	static final int MAX_PAGE_SIZE = 100;

	private final UserRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;

	/** Lists accounts, newest first, optionally filtered by role, status and an email search. */
	@Transactional(readOnly = true)
	public PageResponse<AdminUserResponse> search(UserRole role, UserStatus status, String q, int page, int size) {
		Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
				Sort.by(Sort.Direction.DESC, "createdAt", "id"));
		Page<User> result = userRepository.search(role, status, AdminCompanyService.toLikePattern(q), pageable);
		return PageResponse.of(result.getContent().stream().map(AdminUserResponse::from).toList(), result);
	}

	/** Khi khóa hoặc vô hiệu hóa, thu hồi toàn bộ refresh token để không gia hạn được phiên. */
	@Transactional
	public void updateStatus(Long userId, UserStatus status) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));
		// Admins cannot lock each other or themselves, so the system never ends up without a usable admin.
		if (user.getRole() == UserRole.ADMIN) {
			throw new ApiException(HttpStatus.FORBIDDEN, "ADMIN_STATUS_PROTECTED",
					"Không thể đổi trạng thái tài khoản quản trị viên");
		}
		user.setStatus(status);
		if (status != UserStatus.ACTIVE) {
			refreshTokenRepository.revokeAllActiveByUserId(userId, LocalDateTime.now());
		}
	}
}
