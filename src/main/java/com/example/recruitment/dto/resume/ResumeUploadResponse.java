package com.example.recruitment.dto.resume;

/**
 * Result of a resume upload (UC-15).
 *
 * @param duplicateOf id of an active resume of the same candidate with identical content, or {@code null}
 */
public record ResumeUploadResponse(ResumeResponse resume, Long duplicateOf) {
}
