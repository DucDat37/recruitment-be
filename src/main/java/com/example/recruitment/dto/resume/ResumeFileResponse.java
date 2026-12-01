package com.example.recruitment.dto.resume;

import java.time.Instant;

/** A signed link to a resume file that stops working at {@code expiresAt}. */
public record ResumeFileResponse(String url, Instant expiresAt) {
}
