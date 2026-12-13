package com.example.recruitment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(String frontendUrl, Cors cors, Jwt jwt, Auth auth, Cloudinary cloudinary,
							Resume resume) {

	/** Origins allowed to call the API from a browser (exact scheme, host and port, no trailing slash). */
	public record Cors(List<String> allowedOrigins) {
	}

	/**
	 * JWT settings. {@code refreshReuseGraceSeconds} is how long a just-rotated refresh token is still accepted,
	 * so a lost refresh response or two tabs refreshing at once does not look like token theft.
	 */
	public record Jwt(String secret, long accessTtlMinutes, long refreshTtlDays, long refreshReuseGraceSeconds) {
	}

	public record Auth(int maxFailedLogins, long lockMinutes, long verifyTtlMinutes, int maxVerifyAttempts,
					   long resetTtlMinutes) {
	}

	/** Cloudinary account used to store resume files; {@code url} is blank when storage is not configured. */
	public record Cloudinary(String url) {
	}

	/** Resume download rules (UC-15 to UC-18). Upload limits are system settings (UC-47). */
	public record Resume(Duration downloadUrlTtl) {
	}
}
