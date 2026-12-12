package com.example.recruitment.dto.job;

/** The recruiter who created a job posting; {@code fullName} is null if their profile no longer exists. */
public record JobCreatorResponse(Long userId, String fullName) {
}
