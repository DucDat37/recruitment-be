package com.example.recruitment.dto.interaction;

import com.example.recruitment.dto.job.PublicCompanyResponse;

import java.time.LocalDateTime;

/**
 * A followed company (UC-39). {@code available} is false once the company is no longer verified (decision P9-4);
 * {@code openJobCount} is 0 then, because none of its jobs are public.
 */
public record CompanyFollowResponse(
		LocalDateTime followedAt,
		boolean available,
		long openJobCount,
		PublicCompanyResponse company
) {
}
