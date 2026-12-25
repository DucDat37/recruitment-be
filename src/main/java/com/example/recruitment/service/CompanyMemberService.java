package com.example.recruitment.service;

import com.example.recruitment.dto.company.CompanyMemberResponse;
import com.example.recruitment.dto.company.UpdateMemberRoleRequest;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import com.example.recruitment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Members of a company and their roles (UC-11). The OWNER and ADMIN see the member list; only the OWNER changes
 * roles, and only between ADMIN and MEMBER, so a company always keeps exactly one owner.
 *
 * <p>Permission checks read the role from the database on every request, so a change applies at once, without the
 * member having to sign in again.</p>
 */
@Service
@RequiredArgsConstructor
public class CompanyMemberService {

	private final RecruiterProfileRepository recruiterProfileRepository;
	private final CompanyRepository companyRepository;
	private final UserRepository userRepository;
	private final AuditLogService auditLogService;

	/** Lists the members of the caller's company: the owner first, then admins, then members, oldest first. */
	@Transactional(readOnly = true)
	public List<CompanyMemberResponse> list(Long userId) {
		RecruiterProfile caller = findProfile(userId);
		if (!caller.getMembershipRole().canManageCompany()) {
			throw permissionDenied("Chỉ chủ sở hữu hoặc quản lý của công ty mới được xem danh sách thành viên");
		}
		List<RecruiterProfile> members = recruiterProfileRepository.findByCompanyIdIn(List.of(caller.getCompanyId()));
		Map<Long, String> emails = userRepository
				.findAllById(members.stream().map(RecruiterProfile::getUserId).toList()).stream()
				.collect(Collectors.toMap(User::getId, User::getEmail));
		return members.stream()
				.sorted(Comparator.comparing(RecruiterProfile::getMembershipRole)
						.thenComparing(RecruiterProfile::getJoinedAt)
						.thenComparing(RecruiterProfile::getUserId))
				.map(member -> toResponse(member, emails.get(member.getUserId())))
				.toList();
	}

	/**
	 * Makes a member ADMIN or MEMBER. Setting the role the member already has changes nothing and is not audited.
	 *
	 * @throws ApiException 403 COMPANY_PERMISSION_DENIED unless the caller is the OWNER; 400
	 *                      MEMBERSHIP_ROLE_NOT_ASSIGNABLE for OWNER; 409 COMPANY_SUSPENDED; 404
	 *                      COMPANY_MEMBER_NOT_FOUND, also for a member of another company; 403 OWNER_ROLE_PROTECTED
	 *                      when the target is the owner
	 */
	@Transactional
	public CompanyMemberResponse updateRole(Long userId, Long memberId, UpdateMemberRoleRequest request) {
		RecruiterProfile owner = findProfile(userId);
		if (owner.getMembershipRole() != MembershipRole.OWNER) {
			throw permissionDenied("Chỉ chủ sở hữu công ty mới được đổi vai trò của thành viên");
		}
		MembershipRole newRole = request.role();
		if (newRole == MembershipRole.OWNER) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "MEMBERSHIP_ROLE_NOT_ASSIGNABLE",
					"Chỉ có thể chọn vai trò quản lý hoặc thành viên");
		}
		Company company = companyRepository.findById(owner.getCompanyId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND",
						"Không tìm thấy công ty"));
		if (company.getStatus() == CompanyStatus.SUSPENDED) {
			throw new ApiException(HttpStatus.CONFLICT, "COMPANY_SUSPENDED",
					"Công ty đang bị tạm ngưng nên không thể đổi vai trò thành viên");
		}

		RecruiterProfile member = recruiterProfileRepository.findById(memberId)
				.filter(profile -> profile.getCompanyId().equals(owner.getCompanyId()))
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_MEMBER_NOT_FOUND",
						"Không tìm thấy thành viên này trong công ty của bạn"));
		MembershipRole oldRole = member.getMembershipRole();
		if (oldRole == MembershipRole.OWNER) {
			throw new ApiException(HttpStatus.FORBIDDEN, "OWNER_ROLE_PROTECTED",
					"Không thể đổi vai trò của chủ sở hữu công ty");
		}
		if (oldRole != newRole) {
			member.setMembershipRole(newRole);
			auditLogService.record(userId, "COMPANY_MEMBER_ROLE_CHANGED", "COMPANY_MEMBER", String.valueOf(memberId),
					details(company.getId(), oldRole, newRole));
		}
		return toResponse(member, userRepository.findById(memberId).map(User::getEmail).orElse(null));
	}

	private RecruiterProfile findProfile(Long userId) {
		return recruiterProfileRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RECRUITER_PROFILE_NOT_FOUND",
						"Bạn chưa thuộc công ty nào"));
	}

	private static CompanyMemberResponse toResponse(RecruiterProfile member, String email) {
		return new CompanyMemberResponse(member.getUserId(), email, member.getFullName(), member.getJobTitle(),
				member.getPhone(), member.getMembershipRole(), member.getJoinedAt());
	}

	private static Map<String, Object> details(Long companyId, MembershipRole oldRole, MembershipRole newRole) {
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("companyId", companyId);
		details.put("oldRole", oldRole.name());
		details.put("newRole", newRole.name());
		return details;
	}

	private static ApiException permissionDenied(String message) {
		return new ApiException(HttpStatus.FORBIDDEN, "COMPANY_PERMISSION_DENIED", message);
	}
}
