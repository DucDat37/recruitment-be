package com.example.recruitment.dto.resume;

import com.example.recruitment.entity.enums.ResumeParseStatus;

import java.time.LocalDateTime;

/** One of the candidate's resumes. The file itself is fetched through {@code GET /api/candidate/resumes/{id}/file}. */
public record ResumeResponse(Long id, String originalFilename, String contentType, long sizeBytes,
							 boolean isDefault, ResumeParseStatus parseStatus, LocalDateTime createdAt) {
}
