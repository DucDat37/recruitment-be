package com.example.recruitment.service;

import com.example.recruitment.dto.candidate.CandidateProfileResponse;
import com.example.recruitment.entity.CandidateProfile;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CandidateProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateAvatarServiceTest {

	private static final Long USER_ID = 9L;
	private static final byte[] PNG_BYTES = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

	@Mock
	private CandidateProfileRepository candidateProfileRepository;

	@Mock
	private CandidateProfileService candidateProfileService;

	@Mock
	private CloudinaryStorageService storageService;

	@InjectMocks
	private CandidateAvatarService candidateAvatarService;

	private static MockMultipartFile png() {
		return new MockMultipartFile("file", "avatar.png", "image/png", PNG_BYTES);
	}

	@Test
	void uploadWithoutAProfileAnswers404AndUploadsNothing() {
		when(candidateProfileRepository.findById(USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> candidateAvatarService.updateAvatar(USER_ID, png()))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getCode()).isEqualTo("CANDIDATE_PROFILE_NOT_FOUND");
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
				});
		verify(storageService, never()).uploadImage(any(byte[].class), anyString());
	}

	@Test
	void replacesTheAvatarAndDeletesTheOldImage() {
		CandidateProfile profile = new CandidateProfile(USER_ID, "Lê Văn C");
		profile.setAvatarKey("candidates/9/avatar-old");
		when(candidateProfileRepository.findById(USER_ID)).thenReturn(Optional.of(profile));
		when(storageService.uploadImage(any(byte[].class), anyString())).thenReturn(
				new CloudinaryStorageService.StoredImage("candidates/9/avatar-new", "https://cdn.example/avatar-new.png"));
		CandidateProfileResponse expected = new CandidateProfileResponse(USER_ID, "c@example.vn", "Lê Văn C",
				null, null, null, "https://cdn.example/avatar-new.png", false, null, null);
		when(candidateProfileService.getMine(USER_ID)).thenReturn(expected);

		CandidateProfileResponse response = candidateAvatarService.updateAvatar(USER_ID, png());

		assertThat(response).isEqualTo(expected);
		assertThat(profile.getAvatarKey()).isEqualTo("candidates/9/avatar-new");
		assertThat(profile.getAvatarUrl()).isEqualTo("https://cdn.example/avatar-new.png");
		verify(candidateProfileRepository).save(profile);
		verify(storageService).deleteImageQuietly("candidates/9/avatar-old");
	}
}
