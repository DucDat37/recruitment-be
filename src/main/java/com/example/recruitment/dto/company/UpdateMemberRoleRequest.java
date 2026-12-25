package com.example.recruitment.dto.company;

import com.example.recruitment.entity.enums.MembershipRole;
import jakarta.validation.constraints.NotNull;

/** New role of a company member. Only ADMIN and MEMBER can be assigned. */
public record UpdateMemberRoleRequest(
		@NotNull(message = "Vui lòng chọn vai trò")
		MembershipRole role
) {
}
