package com.example.recruitment.service;

import com.example.recruitment.dto.recruiter.CompanySummaryResponse;
import com.example.recruitment.dto.recruiter.CreateJoinRequestRequest;
import com.example.recruitment.dto.recruiter.JoinRequestResponse;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.CompanyJoinRequest;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JoinRequestStatus;
import com.example.recruitment.entity.enums.UserRole;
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
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JoinRequestServiceTest {

	private static final Long USER_ID = 7L;
	private static final Long COMPANY_ID = 100L;
	private static final Long REQUEST_ID = 55L;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private RecruiterProfileRepository recruiterProfileRepository;

	@Mock
	private CompanyJoinRequestRepository joinRequestRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private EmailSender emailSender;

	@InjectMocks
	private JoinRequestService joinRequestService;

	private static Company company(CompanyStatus status) {
		Company company = new Company("Công ty ABC", "cong-ty-abc", "0101234567");
		company.setId(COMPANY_ID);
		company.setStatus(status);
		return company;
	}

	private static CreateJoinRequestRequest createRequest() {
		return new CreateJoinRequestRequest(COMPANY_ID, "  Trần Thị B  ", "Recruiter", "0912345678", "Chào anh chị");
	}

	private static CompanyJoinRequest pendingRequest() {
		CompanyJoinRequest request = new CompanyJoinRequest(COMPANY_ID, USER_ID, "Trần Thị B", "Recruiter",
				"0912345678", null);
		request.setId(REQUEST_ID);
		return request;
	}

	@Test
	void createSavesPendingRequestAndEmailsOwnersAndAdmins() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(false);
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(CompanyStatus.VERIFIED)));
		when(joinRequestRepository.existsByUserIdAndStatus(USER_ID, JoinRequestStatus.PENDING)).thenReturn(false);
		when(joinRequestRepository.save(any(CompanyJoinRequest.class))).thenAnswer(invocation -> {
			CompanyJoinRequest saved = invocation.getArgument(0);
			saved.setId(REQUEST_ID);
			return saved;
		});
		User user = new User("recruiter2@example.com", "hash", UserRole.RECRUITER);
		user.setId(USER_ID);
		when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
		when(recruiterProfileRepository.findNotifiableMemberEmails(eq(COMPANY_ID), any())).thenReturn(List.of("owner@example.com"));

		JoinRequestResponse response = joinRequestService.create(USER_ID, createRequest());

		assertThat(response.status()).isEqualTo(JoinRequestStatus.PENDING);
		assertThat(response.fullName()).isEqualTo("Trần Thị B");
		assertThat(response.company().id()).isEqualTo(COMPANY_ID);
		verify(emailSender).send(eq("owner@example.com"), anyString(), anyString());
	}

	@Test
	void createRejectsUserAlreadyInCompany() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(true);

		assertThatThrownBy(() -> joinRequestService.create(USER_ID, createRequest()))
				.satisfies(ex -> {
					assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(((ApiException) ex).getCode()).isEqualTo("ALREADY_IN_COMPANY");
				});
		verify(joinRequestRepository, never()).save(any());
	}

	@Test
	void createRejectsCompanyThatIsNotVerified() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(false);
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(CompanyStatus.PENDING)));

		assertThatThrownBy(() -> joinRequestService.create(USER_ID, createRequest()))
				.satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("COMPANY_NOT_ACCEPTING_REQUESTS"));
		verify(joinRequestRepository, never()).save(any());
	}

	@Test
	void createRejectsSecondPendingRequest() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(false);
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(CompanyStatus.VERIFIED)));
		when(joinRequestRepository.existsByUserIdAndStatus(USER_ID, JoinRequestStatus.PENDING)).thenReturn(true);

		assertThatThrownBy(() -> joinRequestService.create(USER_ID, createRequest()))
				.satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("JOIN_REQUEST_ALREADY_PENDING"));
		verify(joinRequestRepository, never()).save(any());
	}

	@Test
	void createReturnsNotFoundForUnknownCompany() {
		when(recruiterProfileRepository.existsById(USER_ID)).thenReturn(false);
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> joinRequestService.create(USER_ID, createRequest()))
				.satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
	}

	@Test
	void searchRejectsQueryShorterThanTwoCharacters() {
		assertThatThrownBy(() -> joinRequestService.searchCompanies(" a ", null))
				.satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("INVALID_SEARCH_QUERY"));
	}

	@Test
	void searchUsesVerifiedFilterAndCapsLimitAtFifty() {
		when(companyRepository.searchVerified(eq(CompanyStatus.VERIFIED), eq("%abc%"), eq("abc"), any(Pageable.class)))
				.thenReturn(List.of(company(CompanyStatus.VERIFIED)));

		List<CompanySummaryResponse> result = joinRequestService.searchCompanies(" abc ", 500);

		assertThat(result).hasSize(1);
		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		verify(companyRepository).searchVerified(any(), any(), any(), pageable.capture());
		assertThat(pageable.getValue().getPageSize()).isEqualTo(JoinRequestService.MAX_LIMIT);
	}

	@Test
	void cancelMarksPendingRequestAsCancelled() {
		CompanyJoinRequest cancelled = pendingRequest();
		cancelled.setStatus(JoinRequestStatus.CANCELLED);
		when(joinRequestRepository.findByIdAndUserId(REQUEST_ID, USER_ID)).thenReturn(Optional.of(pendingRequest()));
		when(joinRequestRepository.updateStatusIfCurrent(eq(REQUEST_ID), eq(JoinRequestStatus.PENDING),
				eq(JoinRequestStatus.CANCELLED), isNull(), isNull(), any())).thenReturn(1);
		when(joinRequestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(cancelled));
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(CompanyStatus.VERIFIED)));

		JoinRequestResponse response = joinRequestService.cancel(USER_ID, REQUEST_ID);

		assertThat(response.status()).isEqualTo(JoinRequestStatus.CANCELLED);
	}

	@Test
	void cancelRejectsRequestThatIsNoLongerPending() {
		CompanyJoinRequest approved = pendingRequest();
		approved.setStatus(JoinRequestStatus.APPROVED);
		when(joinRequestRepository.findByIdAndUserId(REQUEST_ID, USER_ID)).thenReturn(Optional.of(approved));

		assertThatThrownBy(() -> joinRequestService.cancel(USER_ID, REQUEST_ID))
				.satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("JOIN_REQUEST_NOT_PENDING"));
		verify(joinRequestRepository, never()).updateStatusIfCurrent(any(), any(), any(), any(), any(), any());
	}

	@Test
	void cancelReturnsNotFoundForRequestOfAnotherUser() {
		when(joinRequestRepository.findByIdAndUserId(REQUEST_ID, USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> joinRequestService.cancel(USER_ID, REQUEST_ID))
				.satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("JOIN_REQUEST_NOT_FOUND"));
	}
}
