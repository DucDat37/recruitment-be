package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.admin.AdminCompanyResponse;
import com.example.recruitment.dto.admin.UpdateCompanyStatusRequest;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.example.recruitment.entity.enums.CompanyStatus.PENDING;
import static com.example.recruitment.entity.enums.CompanyStatus.REJECTED;
import static com.example.recruitment.entity.enums.CompanyStatus.SUSPENDED;
import static com.example.recruitment.entity.enums.CompanyStatus.VERIFIED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminCompanyServiceTest {

	private static final Long ADMIN_ID = 1L;
	private static final Long COMPANY_ID = 100L;
	private static final Long OWNER_USER_ID = 7L;
	private static final LocalDateTime APPROVED_AT = LocalDateTime.of(2026, 11, 1, 9, 0);

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private RecruiterProfileRepository recruiterProfileRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private AuditLogService auditLogService;

	@Mock
	private EmailSender emailSender;

	@InjectMocks
	private AdminCompanyService adminCompanyService;

	private static Company company(CompanyStatus status, LocalDateTime verifiedAt) {
		Company company = new Company("Công ty ABC", "cong-ty-abc", "0101234567");
		company.setId(COMPANY_ID);
		company.setStatus(status);
		company.setVerifiedAt(verifiedAt);
		return company;
	}

	private static UpdateCompanyStatusRequest request(CompanyStatus status, String reason) {
		return new UpdateCompanyStatusRequest(status, reason);
	}

	private static ApiException apiException(Throwable ex) {
		return (ApiException) ex;
	}

	private static void assertInvalidTransition(Throwable ex) {
		assertThat(apiException(ex).getStatus()).isEqualTo(HttpStatus.CONFLICT);
		assertThat(apiException(ex).getCode()).isEqualTo("INVALID_STATUS_TRANSITION");
	}

	/** The owner lookup used when a response is built. */
	private void givenOwner() {
		when(recruiterProfileRepository.findByCompanyIdIn(any()))
				.thenReturn(List.of(new RecruiterProfile(OWNER_USER_ID, COMPANY_ID, "Nguyễn Văn A", MembershipRole.OWNER)));
		User owner = new User("owner@example.com", "hash", UserRole.RECRUITER);
		owner.setId(OWNER_USER_ID);
		when(userRepository.findAllById(any())).thenReturn(List.of(owner));
	}

	private void givenNoRecipients() {
		when(recruiterProfileRepository.findNotifiableMemberEmails(eq(COMPANY_ID), any())).thenReturn(List.of());
	}

	@Test
	void approvingPendingCompanySetsVerifiedAtAndNotifiesOwnerAndAdmins() {
		Company verified = company(VERIFIED, LocalDateTime.of(2026, 11, 29, 14, 0));
		when(companyRepository.findById(COMPANY_ID))
				.thenReturn(Optional.of(company(PENDING, null)), Optional.of(verified));
		when(companyRepository.updateStatusIfCurrent(eq(COMPANY_ID), eq(PENDING), eq(VERIFIED),
				any(LocalDateTime.class), isNull(), any(LocalDateTime.class))).thenReturn(1);
		givenOwner();
		when(recruiterProfileRepository.findNotifiableMemberEmails(eq(COMPANY_ID), any()))
				.thenReturn(List.of("owner@example.com", "admin@example.com"));

		AdminCompanyResponse response = adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(VERIFIED, null));

		assertThat(response.status()).isEqualTo(VERIFIED);
		assertThat(response.owner().email()).isEqualTo("owner@example.com");
		verify(auditLogService).record(eq(ADMIN_ID), eq("COMPANY_VERIFIED"), eq("COMPANY"), eq("100"), anyMap());
		verify(emailSender, times(2)).send(anyString(), anyString(), anyString());
	}

	@Test
	void rejectingWithoutReasonIsRefused() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(PENDING, null)));

		assertThatThrownBy(() -> adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(REJECTED, "   ")))
				.satisfies(ex -> {
					assertThat(apiException(ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(apiException(ex).getCode()).isEqualTo("REVIEW_REASON_REQUIRED");
				});
		verify(companyRepository, never()).updateStatusIfCurrent(any(), any(), any(), any(), any(), any());
		verify(auditLogService, never()).record(any(), any(), any(), any(), any());
	}

	@Test
	void rejectingStoresTrimmedReasonAsReviewNote() {
		Company rejected = company(REJECTED, null);
		rejected.setReviewNote("Thiếu giấy phép kinh doanh");
		when(companyRepository.findById(COMPANY_ID))
				.thenReturn(Optional.of(company(PENDING, null)), Optional.of(rejected));
		when(companyRepository.updateStatusIfCurrent(eq(COMPANY_ID), eq(PENDING), eq(REJECTED),
				isNull(), eq("Thiếu giấy phép kinh doanh"), any(LocalDateTime.class))).thenReturn(1);
		givenOwner();
		givenNoRecipients();

		AdminCompanyResponse response = adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(REJECTED, "  Thiếu giấy phép kinh doanh  "));

		assertThat(response.status()).isEqualTo(REJECTED);
		assertThat(response.reviewNote()).isEqualTo("Thiếu giấy phép kinh doanh");
		verify(auditLogService).record(eq(ADMIN_ID), eq("COMPANY_REJECTED"), eq("COMPANY"), eq("100"), anyMap());
	}

	@Test
	void suspendingVerifiedCompanyKeepsVerifiedAt() {
		Company suspended = company(SUSPENDED, APPROVED_AT);
		suspended.setReviewNote("Vi phạm quy định");
		when(companyRepository.findById(COMPANY_ID))
				.thenReturn(Optional.of(company(VERIFIED, APPROVED_AT)), Optional.of(suspended));
		when(companyRepository.updateStatusIfCurrent(eq(COMPANY_ID), eq(VERIFIED), eq(SUSPENDED),
				eq(APPROVED_AT), eq("Vi phạm quy định"), any(LocalDateTime.class))).thenReturn(1);
		givenOwner();
		givenNoRecipients();

		AdminCompanyResponse response = adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(SUSPENDED, "Vi phạm quy định"));

		assertThat(response.status()).isEqualTo(SUSPENDED);
		assertThat(response.verifiedAt()).isEqualTo(APPROVED_AT);
		verify(auditLogService).record(eq(ADMIN_ID), eq("COMPANY_SUSPENDED"), eq("COMPANY"), eq("100"), anyMap());
	}

	@Test
	void reactivatingSuspendedCompanyClearsReviewNoteAndKeepsOriginalApprovalDate() {
		Company suspended = company(SUSPENDED, APPROVED_AT);
		suspended.setReviewNote("Vi phạm quy định");
		when(companyRepository.findById(COMPANY_ID))
				.thenReturn(Optional.of(suspended), Optional.of(company(VERIFIED, APPROVED_AT)));
		when(companyRepository.updateStatusIfCurrent(eq(COMPANY_ID), eq(SUSPENDED), eq(VERIFIED),
				eq(APPROVED_AT), isNull(), any(LocalDateTime.class))).thenReturn(1);
		givenOwner();
		givenNoRecipients();

		AdminCompanyResponse response = adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(VERIFIED, null));

		assertThat(response.status()).isEqualTo(VERIFIED);
		assertThat(response.verifiedAt()).isEqualTo(APPROVED_AT);
		assertThat(response.reviewNote()).isNull();
		verify(auditLogService).record(eq(ADMIN_ID), eq("COMPANY_REACTIVATED"), eq("COMPANY"), eq("100"), anyMap());
	}

	@Test
	void suspendingPendingCompanyIsNotAllowed() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(PENDING, null)));

		assertThatThrownBy(() -> adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(SUSPENDED, "Lý do")))
				.satisfies(ex -> assertInvalidTransition(ex));
		verify(companyRepository, never()).updateStatusIfCurrent(any(), any(), any(), any(), any(), any());
	}

	@Test
	void reopeningSuspendedCompanyThatWasNeverVerifiedIsRefused() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(SUSPENDED, null)));

		assertThatThrownBy(() -> adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(VERIFIED, null)))
				.satisfies(ex -> assertInvalidTransition(ex));
		verify(companyRepository, never()).updateStatusIfCurrent(any(), any(), any(), any(), any(), any());
	}

	@Test
	void rejectedCompanyCannotBeApprovedDirectly() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(REJECTED, null)));

		assertThatThrownBy(() -> adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(VERIFIED, null)))
				.satisfies(ex -> assertInvalidTransition(ex));
		verify(companyRepository, never()).updateStatusIfCurrent(any(), any(), any(), any(), any(), any());
	}

	@Test
	void pendingIsNotAcceptedAsTargetStatus() {
		assertThatThrownBy(() -> adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(PENDING, null)))
				.satisfies(ex -> {
					assertThat(apiException(ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(apiException(ex).getCode()).isEqualTo("VALIDATION_ERROR");
				});
		verify(companyRepository, never()).findById(any());
	}

	@Test
	void concurrentStatusChangeIsRefusedWithoutAuditEntry() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(PENDING, null)));
		when(companyRepository.updateStatusIfCurrent(eq(COMPANY_ID), eq(PENDING), eq(VERIFIED),
				any(LocalDateTime.class), isNull(), any(LocalDateTime.class))).thenReturn(0);

		assertThatThrownBy(() -> adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(VERIFIED, null)))
				.satisfies(ex -> assertInvalidTransition(ex));
		verify(auditLogService, never()).record(any(), any(), any(), any(), any());
		verify(emailSender, never()).send(anyString(), anyString(), anyString());
	}

	@Test
	void updatingMissingCompanyIsNotFound() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> adminCompanyService.updateStatus(ADMIN_ID, COMPANY_ID,
				request(VERIFIED, null)))
				.satisfies(ex -> assertThat(apiException(ex).getCode()).isEqualTo("COMPANY_NOT_FOUND"));
	}

	@Test
	void getReturnsOwnerAndMemberCount() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company(VERIFIED, APPROVED_AT)));
		givenOwner();

		AdminCompanyResponse response = adminCompanyService.get(COMPANY_ID);

		assertThat(response.owner().email()).isEqualTo("owner@example.com");
		assertThat(response.memberCount()).isEqualTo(1);
	}

	@Test
	void getMissingCompanyIsNotFound() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> adminCompanyService.get(COMPANY_ID))
				.satisfies(ex -> assertThat(apiException(ex).getCode()).isEqualTo("COMPANY_NOT_FOUND"));
	}

	@Test
	void searchClampsPageSizeAndEscapesSearchText() {
		when(companyRepository.search(isNull(), any(), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 100), 0));
		ArgumentCaptor<String> pattern = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);

		PageResponse<AdminCompanyResponse> response = adminCompanyService.search(null, "100%_a", 0, 500);

		verify(companyRepository).search(isNull(), pattern.capture(), pageable.capture());
		assertThat(pattern.getValue()).isEqualTo("%100!%!_a%");
		assertThat(pageable.getValue().getPageSize()).isEqualTo(100);
		assertThat(pageable.getValue().getSort().getOrderFor("createdAt").isDescending()).isTrue();
		assertThat(response.items()).isEmpty();
	}

	@Test
	void pendingQueueIsSortedOldestFirstAndBlankSearchIsIgnored() {
		when(companyRepository.search(eq(PENDING), isNull(), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(), PageRequest.of(1, 20), 0));
		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);

		adminCompanyService.search(PENDING, "   ", 1, 20);

		verify(companyRepository).search(eq(PENDING), isNull(), pageable.capture());
		assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
		assertThat(pageable.getValue().getSort().getOrderFor("createdAt").isAscending()).isTrue();
	}
}
