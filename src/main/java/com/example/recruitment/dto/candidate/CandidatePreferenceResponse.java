package com.example.recruitment.dto.candidate;

import com.example.recruitment.entity.CandidatePreference;
import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.RemotePreference;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** A candidate's job preferences (UC-13). {@code updatedAt} is null while nothing has been saved yet. */
public record CandidatePreferenceResponse(
		String desiredTitle,
		List<String> preferredLocations,
		List<EmploymentType> employmentTypes,
		BigDecimal salaryMin,
		String salaryCurrency,
		RemotePreference remotePreference,
		LocalDateTime updatedAt
) {

	/** The values returned before the candidate has saved any preference, matching the column defaults. */
	public static CandidatePreferenceResponse defaults() {
		return new CandidatePreferenceResponse(null, null, null, null, CandidatePreference.DEFAULT_CURRENCY,
				RemotePreference.ANY, null);
	}
}
