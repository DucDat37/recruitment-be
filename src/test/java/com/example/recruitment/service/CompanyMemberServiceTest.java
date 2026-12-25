package com.example.recruitment.service;

import com.example.recruitment.dto.company.CompanyMemberResponse;
import com.example.recruitment.dto.company.UpdateMemberRoleRequest;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyMemberServiceTest {

	private static final Long OWNER_ID = 7L;
	private static final Long MEMBER_ID = 8L;
	private static final Long ADMIN_ID = 9L;
	private static final Long COMPANY_ID = 100L;
	private static final Long OTHER_COMPANY_ID = 200L;

	@Mock
	private RecruiterProfileRepository recruiterProfileRepository;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private AuditLogService auditLogService;

	@InjectMocks
	private CompanyMemberService companyMemberService;

	private static RecruiterProfile profile(Long userId, Long companyId, MembershipRole role, int joinedDay) {
		RecruiterProfile profile = new RecruiterProfile(userId, companyId, "Người dùng " + userId, role);
		profile.setJoinedAt(LocalDateTime.of(2026, 12, joinedDay, 9, 0));
		return profile;
	}

	private static User user(Long id) {
		User user = new User("user" + id + "@example.com", "hash", UserRole.RECRUITER);
		user.setId(id);
		return user;
	}

	private void givenProfile(RecruiterProfile profile) {
		when(recruiterProfileRepository.findById(profile.getUserId())).thenReturn(Optional.of(profile));
	}

	private void givenCompany(CompanyStatus status) {
		Company company = new Company("Công ty ABC", "cong-ty-abc", "0101234567");
		company.setId(COMPANY_ID);
		company.setStatus(status);
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
	}

	private void assertRoleChangeFails(Long callerId, Long memberId, MembershipRole role, HttpStatus status, String code) {
		assertThatThrownBy(() -> companyMemberService.updateRole(callerId, memberId, new UpdateMemberRoleRequest(role)))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(status);
					assertThat(ex.getCode()).isEqualTo(code);
				});
		verify(auditLogService, never()).record(any(), any(), any(), any(), any());
	}

	@Test
	void listShowsOwnerThenAdminsThenMembersWithTheirEmails() {
		RecruiterProfile owner = profile(OWNER_ID, COMPANY_ID, MembershipRole.OWNER, 10);
		givenProfile(owner);
		when(recruiterProfileRepository.findByCompanyIdIn(List.of(COMPANY_ID))).thenReturn(List.of(
				profile(11L, COMPANY_ID, MembershipRole.MEMBER, 15),
				profile(MEMBER_ID, COMPANY_ID, MembershipRole.MEMBER, 12),
				profile(ADMIN_ID, COMPANY_ID, MembershipRole.ADMIN, 20),
				owner));
		when(userRepository.findAllById(any())).thenReturn(List.of(user(OWNER_ID), user(MEMBER_ID), user(ADMIN_ID), user(11L)));

		List<CompanyMemberResponse> members = companyMemberService.list(OWNER_ID);

		assertThat(members).extracting(CompanyMemberResponse::userId).containsExactly(OWNER_ID, ADMIN_ID, MEMBER_ID, 11L);
		assertThat(members.get(1).email()).isEqualTo("user9@example.com");
		assertThat(members.get(1).membershipRole()).isEqualTo(MembershipRole.ADMIN);
	}

	@Test
	void adminCanListMembers() {
		RecruiterProfile admin = profile(ADMIN_ID, COMPANY_ID, MembershipRole.ADMIN, 20);
		givenProfile(admin);
		when(recruiterProfileRepository.findByCompanyIdIn(List.of(COMPANY_ID))).thenReturn(List.of(admin));
		when(userRepository.findAllById(any())).thenReturn(List.of(user(ADMIN_ID)));

		assertThat(companyMemberService.list(ADMIN_ID)).hasSize(1);
	}

	@Test
	void memberCannotListMembers() {
		givenProfile(profile(MEMBER_ID, COMPANY_ID, MembershipRole.MEMBER, 12));

		assertThatThrownBy(() -> companyMemberService.list(MEMBER_ID))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
					assertThat(ex.getCode()).isEqualTo("COMPANY_PERMISSION_DENIED");
				});
		verify(recruiterProfileRepository, never()).findByCompanyIdIn(any());
	}

	@Test
	void ownerPromotesMemberToAdminAndTheChangeIsAudited() {
		RecruiterProfile member = profile(MEMBER_ID, COMPANY_ID, MembershipRole.MEMBER, 12);
		givenProfile(profile(OWNER_ID, COMPANY_ID, MembershipRole.OWNER, 10));
		givenProfile(member);
		givenCompany(CompanyStatus.VERIFIED);
		when(userRepository.findById(MEMBER_ID)).thenReturn(Optional.of(user(MEMBER_ID)));

		CompanyMemberResponse response = companyMemberService.updateRole(OWNER_ID, MEMBER_ID,
				new UpdateMemberRoleRequest(MembershipRole.ADMIN));

		assertThat(member.getMembershipRole()).isEqualTo(MembershipRole.ADMIN);
		assertThat(response.membershipRole()).isEqualTo(MembershipRole.ADMIN);
		assertThat(response.email()).isEqualTo("user8@example.com");
		verify(auditLogService).record(OWNER_ID, "COMPANY_MEMBER_ROLE_CHANGED", "COMPANY_MEMBER", "8",
				Map.of("companyId", COMPANY_ID, "oldRole", "MEMBER", "newRole", "ADMIN"));
	}

	@Test
	void ownerDemotesAdminToMember() {
		RecruiterProfile admin = profile(ADMIN_ID, COMPANY_ID, MembershipRole.ADMIN, 20);
		givenProfile(profile(OWNER_ID, COMPANY_ID, MembershipRole.OWNER, 10));
		givenProfile(admin);
		givenCompany(CompanyStatus.VERIFIED);
		when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(user(ADMIN_ID)));

		companyMemberService.updateRole(OWNER_ID, ADMIN_ID, new UpdateMemberRoleRequest(MembershipRole.MEMBER));

		assertThat(admin.getMembershipRole()).isEqualTo(MembershipRole.MEMBER);
	}

	@Test
	void settingTheCurrentRoleIsNotAudited() {
		givenProfile(profile(OWNER_ID, COMPANY_ID, MembershipRole.OWNER, 10));
		givenProfile(profile(ADMIN_ID, COMPANY_ID, MembershipRole.ADMIN, 20));
		givenCompany(CompanyStatus.VERIFIED);
		when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(user(ADMIN_ID)));

		CompanyMemberResponse response = companyMemberService.updateRole(OWNER_ID, ADMIN_ID,
				new UpdateMemberRoleRequest(MembershipRole.ADMIN));

		assertThat(response.membershipRole()).isEqualTo(MembershipRole.ADMIN);
		verify(auditLogService, never()).record(any(), any(), any(), any(), any());
	}

	@Test
	void adminCannotChangeRoles() {
		givenProfile(profile(ADMIN_ID, COMPANY_ID, MembershipRole.ADMIN, 20));

		assertRoleChangeFails(ADMIN_ID, MEMBER_ID, MembershipRole.ADMIN, HttpStatus.FORBIDDEN, "COMPANY_PERMISSION_DENIED");
	}

	@Test
	void ownerRoleCannotBeAssigned() {
		givenProfile(profile(OWNER_ID, COMPANY_ID, MembershipRole.OWNER, 10));

		assertRoleChangeFails(OWNER_ID, MEMBER_ID, MembershipRole.OWNER, HttpStatus.BAD_REQUEST,
				"MEMBERSHIP_ROLE_NOT_ASSIGNABLE");
	}

	@Test
	void ownerCannotGiveUpTheirOwnRole() {
		RecruiterProfile owner = profile(OWNER_ID, COMPANY_ID, MembershipRole.OWNER, 10);
		givenProfile(owner);
		givenCompany(CompanyStatus.VERIFIED);

		assertRoleChangeFails(OWNER_ID, OWNER_ID, MembershipRole.MEMBER, HttpStatus.FORBIDDEN, "OWNER_ROLE_PROTECTED");
		assertThat(owner.getMembershipRole()).isEqualTo(MembershipRole.OWNER);
	}

	@Test
	void memberOfAnotherCompanyIsReportedAsNotFound() {
		RecruiterProfile stranger = profile(MEMBER_ID, OTHER_COMPANY_ID, MembershipRole.MEMBER, 12);
		givenProfile(profile(OWNER_ID, COMPANY_ID, MembershipRole.OWNER, 10));
		givenProfile(stranger);
		givenCompany(CompanyStatus.VERIFIED);

		assertRoleChangeFails(OWNER_ID, MEMBER_ID, MembershipRole.ADMIN, HttpStatus.NOT_FOUND, "COMPANY_MEMBER_NOT_FOUND");
		assertThat(stranger.getMembershipRole()).isEqualTo(MembershipRole.MEMBER);
	}

	@Test
	void suspendedCompanyCannotChangeRoles() {
		givenProfile(profile(OWNER_ID, COMPANY_ID, MembershipRole.OWNER, 10));
		givenCompany(CompanyStatus.SUSPENDED);

		assertRoleChangeFails(OWNER_ID, MEMBER_ID, MembershipRole.ADMIN, HttpStatus.CONFLICT, "COMPANY_SUSPENDED");
	}
}
