package com.example.recruitment.dto.company;

import jakarta.validation.constraints.Size;

/** Optional reason for rejecting a join request. */
public record RejectJoinRequestRequest(
		@Size(max = 500, message = "Lý do tối đa 500 ký tự")
		String reason
) {
}
