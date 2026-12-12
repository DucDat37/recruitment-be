package com.example.recruitment.dto.application;

import com.example.recruitment.entity.enums.JobStatus;

/** The job of an application, as the candidate sees it. {@code status} is EXPIRED for a job past its expiry. */
public record ApplicationJobRef(
		Long id,
		String slug,
		String title,
		JobStatus status,
		Long companyId,
		String companyName
) {
}
