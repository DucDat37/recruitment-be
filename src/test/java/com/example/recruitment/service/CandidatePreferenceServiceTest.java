package com.example.recruitment.service;

import com.example.recruitment.dto.candidate.CandidatePreferenceResponse;
import com.example.recruitment.dto.candidate.UpdateCandidatePreferenceRequest;
import com.example.recruitment.entity.CandidatePreference;
import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.RemotePreference;
import com.example.recruitment.repository.CandidatePreferenceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidatePreferenceServiceTest {

	private static final Long USER_ID = 21L;

	@Mock
	private CandidatePreferenceRepository candidatePreferenceRepository;

	@InjectMocks
	private CandidatePreferenceService candidatePreferenceService;

	private void givenSaveReturnsArgument() {
		when(candidatePreferenceRepository.saveAndFlush(any(CandidatePreference.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
	}

	private static UpdateCandidatePreferenceRequest emptyRequest() {
		return new UpdateCandidatePreferenceRequest(null, null, null, null, null, null);
	}

	@Test
	void getMineWithoutPreferencesReturnsDefaults() {
		when(candidatePreferenceRepository.findById(USER_ID)).thenReturn(Optional.empty());

		CandidatePreferenceResponse response = candidatePreferenceService.getMine(USER_ID);

		assertThat(response.salaryCurrency()).isEqualTo("VND");
		assertThat(response.remotePreference()).isEqualTo(RemotePreference.ANY);
		assertThat(response.desiredTitle()).isNull();
		assertThat(response.preferredLocations()).isNull();
		assertThat(response.employmentTypes()).isNull();
		assertThat(response.salaryMin()).isNull();
		assertThat(response.updatedAt()).isNull();
		verify(candidatePreferenceRepository, never()).saveAndFlush(any());
	}

	@Test
	void getMineConvertsStoredEmploymentTypes() {
		CandidatePreference stored = new CandidatePreference(USER_ID);
		stored.setEmploymentTypes(List.of("FULL_TIME", "CONTRACT"));
		stored.setRemotePreference(RemotePreference.HYBRID);
		when(candidatePreferenceRepository.findById(USER_ID)).thenReturn(Optional.of(stored));

		CandidatePreferenceResponse response = candidatePreferenceService.getMine(USER_ID);

		assertThat(response.employmentTypes()).containsExactly(EmploymentType.FULL_TIME, EmploymentType.CONTRACT);
		assertThat(response.remotePreference()).isEqualTo(RemotePreference.HYBRID);
	}

	@Test
	void upsertMineCreatesPreferencesAndNormalizesValues() {
		when(candidatePreferenceRepository.findById(USER_ID)).thenReturn(Optional.empty());
		givenSaveReturnsArgument();

		CandidatePreferenceResponse response = candidatePreferenceService.upsertMine(USER_ID,
				new UpdateCandidatePreferenceRequest(" Backend Developer ",
						List.of(" Hà Nội ", "hà nội", "HCM", "  "),
						List.of(EmploymentType.FULL_TIME, EmploymentType.CONTRACT, EmploymentType.FULL_TIME),
						new BigDecimal("20000000"), " usd ", RemotePreference.REMOTE));

		ArgumentCaptor<CandidatePreference> saved = ArgumentCaptor.forClass(CandidatePreference.class);
		verify(candidatePreferenceRepository).saveAndFlush(saved.capture());
		CandidatePreference preference = saved.getValue();
		assertThat(preference.getCandidateId()).isEqualTo(USER_ID);
		assertThat(preference.isNew()).isTrue();
		assertThat(preference.getDesiredTitle()).isEqualTo("Backend Developer");
		assertThat(preference.getPreferredLocations()).containsExactly("Hà Nội", "HCM");
		assertThat(preference.getEmploymentTypes()).containsExactly("FULL_TIME", "CONTRACT");
		assertThat(preference.getSalaryMin()).isEqualByComparingTo("20000000");
		assertThat(preference.getSalaryCurrency()).isEqualTo("USD");
		assertThat(preference.getRemotePreference()).isEqualTo(RemotePreference.REMOTE);
		assertThat(response.employmentTypes()).containsExactly(EmploymentType.FULL_TIME, EmploymentType.CONTRACT);
	}

	@Test
	void upsertMineReplacesExistingPreferencesAndAppliesDefaults() {
		CandidatePreference existing = new CandidatePreference(USER_ID);
		existing.setDesiredTitle("Backend Developer");
		existing.setPreferredLocations(List.of("Hà Nội"));
		existing.setEmploymentTypes(List.of("FULL_TIME"));
		existing.setSalaryMin(new BigDecimal("20000000"));
		existing.setSalaryCurrency("USD");
		existing.setRemotePreference(RemotePreference.REMOTE);
		when(candidatePreferenceRepository.findById(USER_ID)).thenReturn(Optional.of(existing));
		givenSaveReturnsArgument();

		CandidatePreferenceResponse response = candidatePreferenceService.upsertMine(USER_ID,
				new UpdateCandidatePreferenceRequest("  ", List.of(), List.of(), null, " ", null));

		verify(candidatePreferenceRepository).saveAndFlush(existing);
		assertThat(existing.getDesiredTitle()).isNull();
		assertThat(existing.getPreferredLocations()).isNull();
		assertThat(existing.getEmploymentTypes()).isNull();
		assertThat(existing.getSalaryMin()).isNull();
		assertThat(existing.getSalaryCurrency()).isEqualTo("VND");
		assertThat(existing.getRemotePreference()).isEqualTo(RemotePreference.ANY);
		assertThat(response.remotePreference()).isEqualTo(RemotePreference.ANY);
	}

	@Test
	void upsertMineWithEmptyBodyStoresDefaults() {
		when(candidatePreferenceRepository.findById(USER_ID)).thenReturn(Optional.empty());
		givenSaveReturnsArgument();

		CandidatePreferenceResponse response = candidatePreferenceService.upsertMine(USER_ID, emptyRequest());

		assertThat(response.salaryCurrency()).isEqualTo("VND");
		assertThat(response.remotePreference()).isEqualTo(RemotePreference.ANY);
		assertThat(response.preferredLocations()).isNull();
	}
}
