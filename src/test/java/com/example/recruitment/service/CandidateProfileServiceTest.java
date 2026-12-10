package com.example.recruitment.service;

import com.example.recruitment.dto.candidate.CandidateProfileResponse;
import com.example.recruitment.dto.candidate.UpdateCandidateProfileRequest;
import com.example.recruitment.entity.CandidateProfile;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CandidateProfileRepository;
import com.example.recruitment.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateProfileServiceTest {

	private static final Long USER_ID = 21L;

	@Mock
	private CandidateProfileRepository candidateProfileRepository;

	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private CandidateProfileService candidateProfileService;

	private void givenUser() {
		User user = new User("candidate1@example.com", "hash", UserRole.CANDIDATE);
		user.setId(USER_ID);
		when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
	}

	private void givenSaveReturnsArgument() {
		when(candidateProfileRepository.saveAndFlush(any(CandidateProfile.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
	}

	private static CandidateProfile existingProfile() {
		CandidateProfile profile = new CandidateProfile(USER_ID, "Lê Thị D");
		profile.setHeadline("Java Developer");
		profile.setPhone("0987654321");
		profile.setAddress("Hà Nội");
		return profile;
	}

	@Test
	void getMineReturnsProfileWithEmail() {
		when(candidateProfileRepository.findById(USER_ID)).thenReturn(Optional.of(existingProfile()));
		givenUser();

		CandidateProfileResponse response = candidateProfileService.getMine(USER_ID);

		assertThat(response.userId()).isEqualTo(USER_ID);
		assertThat(response.email()).isEqualTo("candidate1@example.com");
		assertThat(response.fullName()).isEqualTo("Lê Thị D");
		assertThat(response.headline()).isEqualTo("Java Developer");
	}

	@Test
	void getMineWithoutProfileReturnsNotFound() {
		when(candidateProfileRepository.findById(USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> candidateProfileService.getMine(USER_ID))
				.satisfies(ex -> {
					assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(((ApiException) ex).getCode()).isEqualTo("CANDIDATE_PROFILE_NOT_FOUND");
				});
	}

	@Test
	void upsertMineCreatesProfileOnFirstCall() {
		when(candidateProfileRepository.findById(USER_ID)).thenReturn(Optional.empty());
		givenSaveReturnsArgument();
		givenUser();

		CandidateProfileResponse response = candidateProfileService.upsertMine(USER_ID,
				new UpdateCandidateProfileRequest("  Lê Thị D  ", " Java Developer ", "0987 654 321", null, null));

		ArgumentCaptor<CandidateProfile> saved = ArgumentCaptor.forClass(CandidateProfile.class);
		verify(candidateProfileRepository).saveAndFlush(saved.capture());
		assertThat(saved.getValue().getUserId()).isEqualTo(USER_ID);
		assertThat(saved.getValue().isNew()).isTrue();
		assertThat(saved.getValue().getFullName()).isEqualTo("Lê Thị D");
		assertThat(saved.getValue().getHeadline()).isEqualTo("Java Developer");
		assertThat(saved.getValue().getPhone()).isEqualTo("0987 654 321");
		assertThat(saved.getValue().getAddress()).isNull();
		assertThat(saved.getValue().isDiscoverable()).isFalse();
		assertThat(response.email()).isEqualTo("candidate1@example.com");
	}

	@Test
	void upsertMineReplacesFieldsOfExistingProfile() {
		CandidateProfile existing = existingProfile();
		when(candidateProfileRepository.findById(USER_ID)).thenReturn(Optional.of(existing));
		givenSaveReturnsArgument();
		givenUser();

		CandidateProfileResponse response = candidateProfileService.upsertMine(USER_ID,
				new UpdateCandidateProfileRequest("Lê Thị E", "  ", "", null, null));

		verify(candidateProfileRepository).saveAndFlush(existing);
		assertThat(existing.getFullName()).isEqualTo("Lê Thị E");
		assertThat(existing.getHeadline()).isNull();
		assertThat(existing.getPhone()).isNull();
		assertThat(existing.getAddress()).isNull();
		assertThat(response.fullName()).isEqualTo("Lê Thị E");
	}

	@Test
	void upsertMineSetsDiscoverableWhenProvided() {
		CandidateProfile existing = existingProfile();
		when(candidateProfileRepository.findById(USER_ID)).thenReturn(Optional.of(existing));
		givenSaveReturnsArgument();
		givenUser();

		CandidateProfileResponse response = candidateProfileService.upsertMine(USER_ID,
				new UpdateCandidateProfileRequest("Lê Thị D", null, null, null, true));

		assertThat(existing.isDiscoverable()).isTrue();
		assertThat(response.discoverable()).isTrue();
	}

	@Test
	void upsertMineKeepsDiscoverableWhenOmitted() {
		CandidateProfile existing = existingProfile();
		existing.setDiscoverable(true);
		when(candidateProfileRepository.findById(USER_ID)).thenReturn(Optional.of(existing));
		givenSaveReturnsArgument();
		givenUser();

		CandidateProfileResponse response = candidateProfileService.upsertMine(USER_ID,
				new UpdateCandidateProfileRequest("Lê Thị D", null, null, null, null));

		assertThat(existing.isDiscoverable()).isTrue();
		assertThat(response.discoverable()).isTrue();
	}
}
