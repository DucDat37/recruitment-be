package com.example.recruitment.service;

import com.example.recruitment.dto.company.CompanyResponse;
import com.example.recruitment.dto.company.CreateCompanyRequest;
import com.example.recruitment.dto.company.UpdateCompanyRequest;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JoinRequestStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyJoinRequestRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

	private static final Long USER_ID = 7L;
	private static final Long COMPANY_ID = 100L;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private RecruiterProfileRepository recruiterProfileRepository;

	@Mock
	private CompanyJoinRequestRepository companyJoinRequestRepository;

	@Mock
	private JobSearchIndexer jobSearchIndexer;

	@InjectMocks
	private CompanyService companyService;

	private static CreateCompanyRequest createRequest(String name, String taxCode) {
		return new CreateCompanyRequest(name, taxCode, "  ", "https://acme.vn", "Phần mềm", "50-199",
				"Hà Nội", " Nguyễn Văn A ", "HR Manager", "");
	}

	private static UpdateCompanyRequest updateRequest(String name, String taxCode) {
		return new UpdateCompanyRequest(name, taxCode, "Mô tả mới", null, "Phần mềm", "200-499", "Hà Nội");
	}

	private static Company company(CompanyStatus status) {
		Company company = new Company("Công ty ABC", "cong-ty-abc", "0101234567");
		company.setId(COMPANY_ID);
		company.setStatus(status);
		if (status == CompanyStatus.VERIFIED) {
			company.setVerifiedAt(LocalDateTime.of(2026, 11, 1, 9, 0));
		}
		return company;
	}

	private void givenMember(MembershipRole role, Company company) {
		when(recruiterProfileRepository.findById(USER_ID))
				.thenReturn(Optional.of(new RecruiterProfile(USER_ID, COMPANY_ID, "Nguyễn Văn A", role)));
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
	}

	private static ApiException apiException(Throwable ex) {
		return (ApiException) ex;
	}

	@Test
	void createGeneratesSlugAndCreatesOwnerProfile() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(false);
		when(companyRepository.existsByTaxCode("0101234567")).thenReturn(false);
		when(companyRepository.existsBySlug("cong-ty-abc")).thenReturn(false);
		when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> {
			Company saved = invocation.getArgument(0);
			saved.setId(COMPANY_ID);
			return saved;
		});

		CompanyResponse response = companyService.create(USER_ID, createRequest(" Công ty ABC ", " 0101234567 "));

		assertThat(response.id()).isEqualTo(COMPANY_ID);
		assertThat(response.name()).isEqualTo("Công ty ABC");
		assertThat(response.slug()).isEqualTo("cong-ty-abc");
		assertThat(response.taxCode()).isEqualTo("0101234567");
		assertThat(response.description()).isNull();
		assertThat(response.status()).isEqualTo(CompanyStatus.PENDING);
		assertThat(response.myRole()).isEqualTo(MembershipRole.OWNER);

		ArgumentCaptor<RecruiterProfile> profile = ArgumentCaptor.forClass(RecruiterProfile.class);
		verify(recruiterProfileRepository).save(profile.capture());
		assertThat(profile.getValue().getUserId()).isEqualTo(USER_ID);
		assertThat(profile.getValue().getCompanyId()).isEqualTo(COMPANY_ID);
		assertThat(profile.getValue().getFullName()).isEqualTo("Nguyễn Văn A");
		assertThat(profile.getValue().getPhone()).isNull();
		assertThat(profile.getValue().getMembershipRole()).isEqualTo(MembershipRole.OWNER);
		assertThat(profile.getValue().isNew()).isTrue();
	}

	@Test
	void createAppendsSuffixWhenSlugIsTaken() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(false);
		when(companyRepository.existsByTaxCode("0101234567")).thenReturn(false);
		when(companyRepository.existsBySlug("cong-ty-abc")).thenReturn(true);
		when(companyRepository.existsBySlug("cong-ty-abc-2")).thenReturn(false);
		when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> invocation.getArgument(0));

		CompanyResponse response = companyService.create(USER_ID, createRequest("Công ty ABC", "0101234567"));

		assertThat(response.slug()).isEqualTo("cong-ty-abc-2");
	}

	@Test
	void createRejectsUserAlreadyInCompany() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(true);

		assertThatThrownBy(() -> companyService.create(USER_ID, createRequest("Công ty ABC", "0101234567")))
				.satisfies(ex -> {
					assertThat(apiException(ex).getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(apiException(ex).getCode()).isEqualTo("ALREADY_IN_COMPANY");
				});
		verify(companyRepository, never()).save(any());
		verify(recruiterProfileRepository, never()).save(any());
	}

	@Test
	void createRejectsDuplicateTaxCodeWithoutSavingAnything() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(false);
		when(companyRepository.existsByTaxCode("0101234567-001")).thenReturn(true);

		assertThatThrownBy(() -> companyService.create(USER_ID, createRequest("Công ty ABC", "0101234567-001")))
				.satisfies(ex -> {
					assertThat(apiException(ex).getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(apiException(ex).getCode()).isEqualTo("TAX_CODE_ALREADY_EXISTS");
				});
		verify(companyRepository, never()).save(any());
		verify(recruiterProfileRepository, never()).save(any());
	}

	@Test
	void createRejectsNameWithoutLettersOrDigits() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(false);
		when(companyRepository.existsByTaxCode("0101234567")).thenReturn(false);

		assertThatThrownBy(() -> companyService.create(USER_ID, createRequest("!!!", "0101234567")))
				.satisfies(ex -> assertThat(apiException(ex).getCode()).isEqualTo("INVALID_COMPANY_NAME"));
		verify(companyRepository, never()).save(any());
	}

	@Test
	void getMineReturnsCompanyWithCallerRole() {
		givenMember(MembershipRole.ADMIN, company(CompanyStatus.VERIFIED));

		CompanyResponse response = companyService.getMine(USER_ID);

		assertThat(response.id()).isEqualTo(COMPANY_ID);
		assertThat(response.myRole()).isEqualTo(MembershipRole.ADMIN);
		assertThat(response.logoUrl()).isNull();
	}

	@Test
	void getMineWithoutProfileReturnsNotFound() {
		when(recruiterProfileRepository.findById(USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> companyService.getMine(USER_ID))
				.satisfies(ex -> {
					assertThat(apiException(ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(apiException(ex).getCode()).isEqualTo("COMPANY_NOT_FOUND");
				});
	}

	@Test
	void updateByMemberIsForbidden() {
		when(recruiterProfileRepository.findById(USER_ID)).thenReturn(Optional.of(
				new RecruiterProfile(USER_ID, COMPANY_ID, "Nguyễn Văn A", MembershipRole.MEMBER)));

		assertThatThrownBy(() -> companyService.updateMine(USER_ID, updateRequest("Công ty ABC", "0101234567")))
				.satisfies(ex -> {
					assertThat(apiException(ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
					assertThat(apiException(ex).getCode()).isEqualTo("COMPANY_PERMISSION_DENIED");
				});
		verify(companyRepository, never()).findById(any());
	}

	@Test
	void updateSuspendedCompanyIsRejected() {
		Company company = company(CompanyStatus.SUSPENDED);
		givenMember(MembershipRole.OWNER, company);

		assertThatThrownBy(() -> companyService.updateMine(USER_ID, updateRequest("Tên khác", "0101234567")))
				.satisfies(ex -> {
					assertThat(apiException(ex).getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(apiException(ex).getCode()).isEqualTo("COMPANY_SUSPENDED");
				});
		assertThat(company.getName()).isEqualTo("Công ty ABC");
	}

	@Test
	void updateRejectsTaxCodeOfAnotherCompany() {
		givenMember(MembershipRole.OWNER, company(CompanyStatus.PENDING));
		when(companyRepository.existsByTaxCodeAndIdNot("0109999999", COMPANY_ID)).thenReturn(true);

		assertThatThrownBy(() -> companyService.updateMine(USER_ID, updateRequest("Công ty ABC", "0109999999")))
				.satisfies(ex -> assertThat(apiException(ex).getCode()).isEqualTo("TAX_CODE_ALREADY_EXISTS"));
	}

	@Test
	void renameRegeneratesSlug() {
		givenMember(MembershipRole.OWNER, company(CompanyStatus.PENDING));
		when(companyRepository.existsBySlugAndIdNot("cong-ty-xyz", COMPANY_ID)).thenReturn(false);

		CompanyResponse response = companyService.updateMine(USER_ID, updateRequest("Công ty XYZ", "0101234567"));

		assertThat(response.name()).isEqualTo("Công ty XYZ");
		assertThat(response.slug()).isEqualTo("cong-ty-xyz");
	}

	@Test
	void keepingNameKeepsSlug() {
		givenMember(MembershipRole.ADMIN, company(CompanyStatus.PENDING));

		CompanyResponse response = companyService.updateMine(USER_ID, updateRequest("Công ty ABC", "0101234567"));

		assertThat(response.slug()).isEqualTo("cong-ty-abc");
		assertThat(response.description()).isEqualTo("Mô tả mới");
		assertThat(response.website()).isNull();
		verify(companyRepository, never()).existsBySlugAndIdNot(anyString(), any());
		verify(companyRepository, never()).existsByTaxCodeAndIdNot(anyString(), any());
	}

	@Test
	void updatingRejectedCompanySendsItBackForReview() {
		givenMember(MembershipRole.OWNER, company(CompanyStatus.REJECTED));

		CompanyResponse response = companyService.updateMine(USER_ID, updateRequest("Công ty ABC", "0101234567"));

		assertThat(response.status()).isEqualTo(CompanyStatus.PENDING);
	}

	@Test
	void changingNameOfVerifiedCompanyResetsVerification() {
		givenMember(MembershipRole.OWNER, company(CompanyStatus.VERIFIED));
		when(companyRepository.existsBySlugAndIdNot("cong-ty-xyz", COMPANY_ID)).thenReturn(false);

		CompanyResponse response = companyService.updateMine(USER_ID, updateRequest("Công ty XYZ", "0101234567"));

		assertThat(response.status()).isEqualTo(CompanyStatus.PENDING);
		assertThat(response.verifiedAt()).isNull();
	}

	@Test
	void changingTaxCodeOfVerifiedCompanyResetsVerification() {
		givenMember(MembershipRole.OWNER, company(CompanyStatus.VERIFIED));
		when(companyRepository.existsByTaxCodeAndIdNot("0109999999", COMPANY_ID)).thenReturn(false);

		CompanyResponse response = companyService.updateMine(USER_ID, updateRequest("Công ty ABC", "0109999999"));

		assertThat(response.status()).isEqualTo(CompanyStatus.PENDING);
		assertThat(response.verifiedAt()).isNull();
	}

	@Test
	void changingOtherFieldsOfVerifiedCompanyKeepsVerification() {
		givenMember(MembershipRole.OWNER, company(CompanyStatus.VERIFIED));

		CompanyResponse response = companyService.updateMine(USER_ID, updateRequest("Công ty ABC", " 0101234567 "));

		assertThat(response.status()).isEqualTo(CompanyStatus.VERIFIED);
		assertThat(response.verifiedAt()).isEqualTo(LocalDateTime.of(2026, 11, 1, 9, 0));
		assertThat(response.sizeRange()).isEqualTo("200-499");
	}

	@Test
	void updatingRejectedCompanyClearsReviewNote() {
		Company rejected = company(CompanyStatus.REJECTED);
		rejected.setReviewNote("Thiếu giấy phép kinh doanh");
		givenMember(MembershipRole.OWNER, rejected);

		CompanyResponse response = companyService.updateMine(USER_ID, updateRequest("Công ty ABC", "0101234567"));

		assertThat(response.status()).isEqualTo(CompanyStatus.PENDING);
		assertThat(response.reviewNote()).isNull();
	}

	@Test
	void createCancelsPendingJoinRequestsOfTheCreator() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(false);
		when(companyRepository.existsByTaxCode("0101234567")).thenReturn(false);
		when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> invocation.getArgument(0));

		companyService.create(USER_ID, createRequest("Công ty ABC", "0101234567"));

		verify(companyJoinRequestRepository).updateStatusByUser(eq(USER_ID), eq(JoinRequestStatus.PENDING),
				eq(JoinRequestStatus.CANCELLED), any(LocalDateTime.class));
	}
}
