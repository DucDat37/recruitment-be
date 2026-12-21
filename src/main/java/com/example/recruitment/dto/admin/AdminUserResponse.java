package com.example.recruitment.dto.admin;

import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.entity.enums.UserStatus;

import java.time.LocalDateTime;

/** A user account as listed for administrators. */
public record AdminUserResponse(
		Long id,
		String email,
		UserRole role,
		UserStatus status,
		boolean emailVerified,
		LocalDateTime createdAt
) {

	public static AdminUserResponse from(User user) {
		return new AdminUserResponse(user.getId(), user.getEmail(), user.getRole(), user.getStatus(),
				user.getEmailVerifiedAt() != null, user.getCreatedAt());
	}
}
