package com.example.recruitment.service;

import com.example.recruitment.dto.company.CompanyJoinRequestResponse;
import com.example.recruitment.dto.company.RejectJoinRequestRequest;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.CompanyJoinRequest;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JoinRequestStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyJoinRequestRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyJoinRequestServiceTest {

	private static final Long MANAGER_ID = 7L;
	private static final Long REQUESTER_ID = 8L;
	private static final Long COMPANY_ID = 100L;
	private static final Long REQUEST_ID = 55L;

	@Mock
	private CompanyJoinRequestRepository joinRequestRepository;

	@Mock
	private RecruiterProfileRepository recruiterProfileRepository;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private AuditLogService auditLogService;

	@Mock
	private EmailSender emailSender;

	@InjectMocks
	private CompanyJoinRequestService companyJoinRequestService;

	private static RecruiterProfile manager(MembershipRole role) {
		return new RecruiterProfile(MANAGER_ID, COMPANY_ID, "Nguyễn Văn A", role);
	}

	private static Company company(CompanyStatus status) {
		Company company = new Company("Công ty ABC", "cong-ty-abc", "0101234567");
		company.setId(COMPANY_ID);
		company.setStatus(status);
		return company;
	}

	private static CompanyJoinRequest request(JoinRequestStatus status) {
		CompanyJoinRequest request = new CompanyJoinRequest(COMPANY_ID, REQUESTER_ID, "Trần Thị B", "Recruiter",
				"0912345678", null);
		request.setId(REQUEST_ID);
		request.setStatus(status);
		return request;
	}

	private void givenManagerAndRequest(MembershipRole role, JoinRequestStatus status, CompanyStatus companyStatus) {
		when(recruiterProfileRepository.findById(MANAGER_ID)).thenReturn(Optional.of(manager(role)));
		when(joinRequestRepository.findByIdAndCompanyId(REQUEST_ID, COMPANY_ID))
				.thenReturn(Optional.of(request(status)));
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(companyStatus)));
	}

	@Test
	void approveCreatesMemberProfileAuditsAndEmailsRequester() {
		givenManagerAndRequest(MembershipRole.OWNER, JoinRequestStatus.PENDING, CompanyStatus.VERIFIED);
		when(recruiterProfileRepository.existsById(REQUESTER_ID)).thenReturn(false);
		when(joinRequestRepository.updateStatusIfCurrent(any(), any(), any(), any(), any(), any())).thenReturn(1);
		when(recruiterProfileRepository.save(any(RecruiterProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(joinRequestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request(JoinRequestStatus.APPROVED)));
		when(userRepository.findNotifiableEmail(REQUESTER_ID)).thenReturn(Optional.of("requester@example.com"));

		CompanyJoinRequestResponse response = companyJoinRequestService.approve(MANAGER_ID, REQUEST_ID);

		assertThat(response.status()).isEqualTo(JoinRequestStatus.APPROVED);
		ArgumentCaptor<RecruiterProfile> member = ArgumentCaptor.forClass(RecruiterProfile.class);
		verify(recruiterProfileRepository).save(member.capture());
		assertThat(member.getValue().getUserId()).isEqualTo(REQUESTER_ID);
		assertThat(member.getValue().getCompanyId()).isEqualTo(COMPANY_ID);
		assertThat(member.getValue().getMembershipRole()).isEqualTo(MembershipRole.MEMBER);
		assertThat(member.getValue().getFullName()).isEqualTo("Trần Thị B");
		assertThat(member.getValue().getJobTitle()).isEqualTo("Recruiter");
		verify(auditLogService).record(eq(MANAGER_ID), eq("COMPANY_JOIN_APPROVED"), eq("COMPANY_JOIN_REQUEST"),
				eq(String.valueOf(REQUEST_ID)), any());
		verify(emailSender).send(eq("requester@example.com"), anyString(), anyString());
	}

	@Test
	void approveRejectsRequesterWhoJoinedAnotherCompany() {
		givenManagerAndRequest(MembershipRole.OWNER, JoinRequestStatus.PENDING, CompanyStatus.VERIFIED);
		when(recruiterProfileRepository.existsById(REQUESTER_ID)).thenReturn(true);

		assertThatThrownBy(() -> companyJoinRequestService.approve(MANAGER_ID, REQUEST_ID))
				.satisfies(ex -> {
					assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(((ApiException) ex).getCode()).isEqualTo("REQUESTER_ALREADY_IN_COMPANY");
				});
		verify(joinRequestRepository, never()).updateStatusIfCurrent(any(), any(), any(), any(), any(), any());
		verify(recruiterProfileRepository, never()).save(any());
	}

	@Test
	void approveRejectsCompanyThatIsNotVerified() {
		givenManagerAndRequest(MembershipRole.OWNER, JoinRequestStatus.PENDING, CompanyStatus.SUSPENDED);

		assertThatThrownBy(() -> companyJoinRequestService.approve(MANAGER_ID, REQUEST_ID))
				.satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("COMPANY_NOT_VERIFIED"));
		verify(joinRequestRepository, never()).updateStatusIfCurrent(any(), any(), any(), any(), any(), any());
	}

	@Test
	void approveRejectsRequestThatIsNotPending() {
		when(recruiterProfileRepository.findById(MANAGER_ID)).thenReturn(Optional.of(manager(MembershipRole.ADMIN)));
		when(joinRequestRepository.findByIdAndCompanyId(REQUEST_ID, COMPANY_ID))
				.thenReturn(Optional.of(request(JoinRequestStatus.REJECTED)));

		assertThatThrownBy(() -> companyJoinRequestService.approve(MANAGER_ID, REQUEST_ID))
				.satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("JOIN_REQUEST_NOT_PENDING"));
		verify(recruiterProfileRepository, never()).save(any());
	}

	@Test
	void memberCannotReviewRequests() {
		when(recruiterProfileRepository.findById(MANAGER_ID)).thenReturn(Optional.of(manager(MembershipRole.MEMBER)));

		assertThatThrownBy(() -> companyJoinRequestService.approve(MANAGER_ID, REQUEST_ID))
				.satisfies(ex -> {
					assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
					assertThat(((ApiException) ex).getCode()).isEqualTo("COMPANY_PERMISSION_DENIED");
				});
		verify(joinRequestRepository, never()).findByIdAndCompanyId(any(), any());
	}

	@Test
	void rejectSavesTrimmedReasonAndEmailsRequester() {
		givenManagerAndRequest(MembershipRole.OWNER, JoinRequestStatus.PENDING, CompanyStatus.VERIFIED);
		CompanyJoinRequest rejected = request(JoinRequestStatus.REJECTED);
		rejected.setReviewNote("Hồ sơ chưa đủ");
		when(joinRequestRepository.updateStatusIfCurrent(any(), any(), any(), any(), any(), any())).thenReturn(1);
		when(joinRequestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(rejected));
		when(userRepository.findNotifiableEmail(REQUESTER_ID)).thenReturn(Optional.of("requester@example.com"));

		CompanyJoinRequestResponse response = companyJoinRequestService.reject(MANAGER_ID, REQUEST_ID,
				new RejectJoinRequestRequest("  Hồ sơ chưa đủ  "));

		assertThat(response.status()).isEqualTo(JoinRequestStatus.REJECTED);
		verify(joinRequestRepository).updateStatusIfCurrent(eq(REQUEST_ID), eq(JoinRequestStatus.PENDING),
				eq(JoinRequestStatus.REJECTED), eq(MANAGER_ID), eq("Hồ sơ chưa đủ"), any());
		verify(emailSender).send(eq("requester@example.com"), anyString(), contains("Hồ sơ chưa đủ"));
	}

	@Test
	void rejectDoesNotEmailRequesterWhoTurnedOffEmails() {
		givenManagerAndRequest(MembershipRole.OWNER, JoinRequestStatus.PENDING, CompanyStatus.VERIFIED);
		when(joinRequestRepository.updateStatusIfCurrent(any(), any(), any(), any(), any(), any())).thenReturn(1);
		when(joinRequestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request(JoinRequestStatus.REJECTED)));
		when(userRepository.findNotifiableEmail(REQUESTER_ID)).thenReturn(Optional.empty());

		CompanyJoinRequestResponse response = companyJoinRequestService.reject(MANAGER_ID, REQUEST_ID, null);

		assertThat(response.status()).isEqualTo(JoinRequestStatus.REJECTED);
		verify(emailSender, never()).send(anyString(), anyString(), anyString());
	}
}
