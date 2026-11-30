package com.example.recruitment.service;

import com.example.recruitment.dto.recruiter.RecruiterProfileResponse;
import com.example.recruitment.dto.recruiter.UpdateRecruiterProfileRequest;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import com.example.recruitment.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecruiterProfileServiceTest {

	private static final Long USER_ID = 7L;
	private static final Long COMPANY_ID = 100L;

	@Mock
	private RecruiterProfileRepository recruiterProfileRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private CompanyRepository companyRepository;

	@InjectMocks
	private RecruiterProfileService recruiterProfileService;

	private static RecruiterProfile profile(MembershipRole role) {
		return new RecruiterProfile(USER_ID, COMPANY_ID, "Nguyễn Văn A", role);
	}

	private void givenUserAndCompany(CompanyStatus status) {
		User user = new User("recruiter1@example.com", "hash", UserRole.RECRUITER);
		user.setId(USER_ID);
		Company company = new Company("Công ty ABC", "cong-ty-abc", "0101234567");
		company.setId(COMPANY_ID);
		company.setStatus(status);
		when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
	}

	@Test
	void getMineReturnsProfileWithCompanySummary() {
		when(recruiterProfileRepository.findById(USER_ID)).thenReturn(Optional.of(profile(MembershipRole.OWNER)));
		givenUserAndCompany(CompanyStatus.PENDING);

		RecruiterProfileResponse response = recruiterProfileService.getMine(USER_ID);

		assertThat(response.email()).isEqualTo("recruiter1@example.com");
		assertThat(response.fullName()).isEqualTo("Nguyễn Văn A");
		assertThat(response.membershipRole()).isEqualTo(MembershipRole.OWNER);
		assertThat(response.company().id()).isEqualTo(COMPANY_ID);
		assertThat(response.company().status()).isEqualTo(CompanyStatus.PENDING);
	}

	@Test
	void getMineWithoutProfileReturnsNotFound() {
		when(recruiterProfileRepository.findById(USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> recruiterProfileService.getMine(USER_ID))
				.satisfies(ex -> {
					assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(((ApiException) ex).getCode()).isEqualTo("RECRUITER_PROFILE_NOT_FOUND");
				});
	}

	@Test
	void updateTrimsNameAndStoresBlankOptionalFieldsAsNull() {
		RecruiterProfile profile = profile(MembershipRole.OWNER);
		profile.setJobTitle("HR");
		profile.setPhone("0901234567");
		when(recruiterProfileRepository.findById(USER_ID)).thenReturn(Optional.of(profile));
		givenUserAndCompany(CompanyStatus.VERIFIED);

		RecruiterProfileResponse response = recruiterProfileService.updateMine(USER_ID,
				new UpdateRecruiterProfileRequest("  Trần Văn C  ", "   ", ""));

		assertThat(response.fullName()).isEqualTo("Trần Văn C");
		assertThat(response.jobTitle()).isNull();
		assertThat(response.phone()).isNull();
	}

	@Test
	void updateKeepsRoleAndCompanyAndWorksForSuspendedCompany() {
		when(recruiterProfileRepository.findById(USER_ID)).thenReturn(Optional.of(profile(MembershipRole.MEMBER)));
		givenUserAndCompany(CompanyStatus.SUSPENDED);

		RecruiterProfileResponse response = recruiterProfileService.updateMine(USER_ID,
				new UpdateRecruiterProfileRequest("Trần Văn C", "Recruiter", "0912345678"));

		assertThat(response.membershipRole()).isEqualTo(MembershipRole.MEMBER);
		assertThat(response.company().id()).isEqualTo(COMPANY_ID);
		assertThat(response.jobTitle()).isEqualTo("Recruiter");
	}

	@Test
	void updateWithoutProfileReturnsNotFound() {
		when(recruiterProfileRepository.findById(USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> recruiterProfileService.updateMine(USER_ID,
				new UpdateRecruiterProfileRequest("Trần Văn C", null, null)))
				.satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("RECRUITER_PROFILE_NOT_FOUND"));
	}
}
