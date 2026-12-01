package com.example.recruitment.service;

import com.example.recruitment.dto.candidate.CandidatePreferenceResponse;
import com.example.recruitment.dto.candidate.UpdateCandidatePreferenceRequest;
import com.example.recruitment.entity.CandidatePreference;
import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.RemotePreference;
import com.example.recruitment.repository.CandidatePreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A candidate's job preferences (UC-13). Preferences are optional and independent of the candidate profile:
 * reading them before anything is saved returns the defaults instead of an error.
 */
@Service
@RequiredArgsConstructor
public class CandidatePreferenceService {

	private final CandidatePreferenceRepository candidatePreferenceRepository;

	@Transactional(readOnly = true)
	public CandidatePreferenceResponse getMine(Long userId) {
		return candidatePreferenceRepository.findById(userId)
				.map(CandidatePreferenceService::toResponse)
				.orElseGet(CandidatePreferenceResponse::defaults);
	}

	/**
	 * Creates the preferences on the first call and replaces every field afterwards. Flushes before building the
	 * response so that {@code updatedAt} reflects the saved row.
	 */
	@Transactional
	public CandidatePreferenceResponse upsertMine(Long userId, UpdateCandidatePreferenceRequest request) {
		CandidatePreference preference = candidatePreferenceRepository.findById(userId)
				.orElseGet(() -> new CandidatePreference(userId));
		preference.setDesiredTitle(trimToNull(request.desiredTitle()));
		preference.setPreferredLocations(normalizeLocations(request.preferredLocations()));
		preference.setEmploymentTypes(normalizeEmploymentTypes(request.employmentTypes()));
		preference.setSalaryMin(request.salaryMin());
		preference.setSalaryCurrency(request.salaryCurrency() == null || request.salaryCurrency().isBlank()
				? CandidatePreference.DEFAULT_CURRENCY
				: request.salaryCurrency().trim().toUpperCase(Locale.ROOT));
		preference.setRemotePreference(request.remotePreference() == null
				? RemotePreference.ANY
				: request.remotePreference());
		return toResponse(candidatePreferenceRepository.saveAndFlush(preference));
	}

	/** Trims each location and drops case-insensitive duplicates, keeping the first spelling and the order. */
	private static List<String> normalizeLocations(List<String> locations) {
		if (locations == null) {
			return null;
		}
		Map<String, String> unique = new LinkedHashMap<>();
		for (String location : locations) {
			if (location != null && !location.isBlank()) {
				String trimmed = location.trim();
				unique.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
			}
		}
		return unique.isEmpty() ? null : new ArrayList<>(unique.values());
	}

	private static List<String> normalizeEmploymentTypes(List<EmploymentType> types) {
		if (types == null) {
			return null;
		}
		LinkedHashSet<String> unique = new LinkedHashSet<>();
		for (EmploymentType type : types) {
			if (type != null) {
				unique.add(type.name());
			}
		}
		return unique.isEmpty() ? null : new ArrayList<>(unique);
	}

	private static CandidatePreferenceResponse toResponse(CandidatePreference preference) {
		List<EmploymentType> employmentTypes = preference.getEmploymentTypes() == null
				? null
				: preference.getEmploymentTypes().stream().map(EmploymentType::valueOf).toList();
		return new CandidatePreferenceResponse(preference.getDesiredTitle(), preference.getPreferredLocations(),
				employmentTypes, preference.getSalaryMin(), preference.getSalaryCurrency(),
				preference.getRemotePreference(), preference.getUpdatedAt());
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
