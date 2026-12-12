package com.example.recruitment.service;

import com.example.recruitment.dto.company.CompanyResponse;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyLogoServiceTest {

	private static final Long USER_ID = 7L;
	private static final Long COMPANY_ID = 100L;
	private static final byte[] PNG_BYTES = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

	@Mock
	private RecruiterProfileRepository recruiterProfileRepository;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private CloudinaryStorageService storageService;

	@InjectMocks
	private CompanyLogoService companyLogoService;

	private static MockMultipartFile png() {
		return new MockMultipartFile("file", "logo.png", "image/png", PNG_BYTES);
	}

	private static Company company(CompanyStatus status) {
		Company company = new Company("Acme", "acme", "0101234567");
		company.setId(COMPANY_ID);
		company.setStatus(status);
		company.setLogoKey("companies/100/logo-old");
		return company;
	}

	@Test
	void ownerReplacesTheLogoAndDeletesTheOldImage() {
		when(recruiterProfileRepository.findById(USER_ID))
				.thenReturn(Optional.of(new RecruiterProfile(USER_ID, COMPANY_ID, "Nguyễn Văn A", MembershipRole.OWNER)));
		Company company = company(CompanyStatus.VERIFIED);
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
		when(storageService.uploadImage(any(byte[].class), anyString())).thenReturn(
				new CloudinaryStorageService.StoredImage("companies/100/logo-new", "https://cdn.example/logo-new.png"));

		CompanyResponse response = companyLogoService.updateLogo(USER_ID, png());

		assertThat(response.logoUrl()).isEqualTo("https://cdn.example/logo-new.png");
		assertThat(company.getLogoKey()).isEqualTo("companies/100/logo-new");
		assertThat(company.getLogoUrl()).isEqualTo("https://cdn.example/logo-new.png");
		verify(companyRepository).save(company);
		verify(storageService).deleteImageQuietly("companies/100/logo-old");
	}

	@Test
	void memberCannotChangeTheLogo() {
		when(recruiterProfileRepository.findById(USER_ID))
				.thenReturn(Optional.of(new RecruiterProfile(USER_ID, COMPANY_ID, "Trần Thị B", MembershipRole.MEMBER)));

		assertThatThrownBy(() -> companyLogoService.updateLogo(USER_ID, png()))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("COMPANY_PERMISSION_DENIED"));
		verify(storageService, never()).uploadImage(any(byte[].class), anyString());
	}

	@Test
	void suspendedCompanyCannotChangeTheLogo() {
		when(recruiterProfileRepository.findById(USER_ID))
				.thenReturn(Optional.of(new RecruiterProfile(USER_ID, COMPANY_ID, "Nguyễn Văn A", MembershipRole.OWNER)));
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(CompanyStatus.SUSPENDED)));

		assertThatThrownBy(() -> companyLogoService.updateLogo(USER_ID, png()))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("COMPANY_SUSPENDED"));
		verify(storageService, never()).uploadImage(any(byte[].class), anyString());
	}

	@Test
	void rejectsANonImageBeforeTouchingTheDatabase() {
		MockMultipartFile text = new MockMultipartFile("file", "logo.png", "image/png",
				"not an image".getBytes(StandardCharsets.UTF_8));

		assertThatThrownBy(() -> companyLogoService.updateLogo(USER_ID, text))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("INVALID_IMAGE_FILE"));
		verify(recruiterProfileRepository, never()).findById(any());
	}
}
