package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.admin.AdminCompanyResponse;
import com.example.recruitment.dto.admin.CompanyOwnerResponse;
import com.example.recruitment.dto.admin.UpdateCompanyStatusRequest;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Company review by administrators (UC-10).
 *
 * <p>Allowed status changes: PENDING to VERIFIED or REJECTED; VERIFIED to SUSPENDED; SUSPENDED back to
 * VERIFIED, but only for a company that was verified before. Every change is written to the audit log and
 * emailed to the owner and admins of the company. The email is sent inside the transaction on purpose: if
 * sending fails, the status change is rolled back, the same as {@link AuthService} does for verification codes.</p>
 */
@Service
@RequiredArgsConstructor
public class AdminCompanyService {

	/** Upper bound for the page size of the admin list. */
	static final int MAX_PAGE_SIZE = 100;

	private final CompanyRepository companyRepository;
	private final RecruiterProfileRepository recruiterProfileRepository;
	private final UserRepository userRepository;
	private final AuditLogService auditLogService;
	private final EmailSender emailSender;

	/**
	 * Lists companies, optionally filtered by status and by a name or tax-code search.
	 * PENDING is the review queue, so it is sorted oldest first; other lists are sorted newest first.
	 */
	@Transactional(readOnly = true)
	public PageResponse<AdminCompanyResponse> search(CompanyStatus status, String q, int page, int size) {
		Sort.Direction direction = status == CompanyStatus.PENDING ? Sort.Direction.ASC : Sort.Direction.DESC;
		Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
				Sort.by(direction, "createdAt", "id"));
		Page<Company> result = companyRepository.search(status, toLikePattern(q), pageable);
		return PageResponse.of(toResponses(result.getContent()), result);
	}

	@Transactional(readOnly = true)
	public AdminCompanyResponse get(Long companyId) {
		return toResponses(List.of(findCompany(companyId))).get(0);
	}

	/**
	 * Changes the review status of a company and records the change in the audit log.
	 *
	 * @param adminId   the administrator making the change
	 * @param companyId the company to review
	 */
	@Transactional
	public AdminCompanyResponse updateStatus(Long adminId, Long companyId, UpdateCompanyStatusRequest request) {
		CompanyStatus target = request.status();
		if (target == CompanyStatus.PENDING) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
					"Không thể chuyển công ty về trạng thái chờ duyệt");
		}

		Company company = findCompany(companyId);
		CompanyStatus from = company.getStatus();
		if (!isAllowedTransition(from, target, company)) {
			throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATUS_TRANSITION",
					"Không thể chuyển công ty từ " + from + " sang " + target);
		}

		String reviewNote = null;
		if (target == CompanyStatus.REJECTED || target == CompanyStatus.SUSPENDED) {
			reviewNote = trimToNull(request.reason());
			if (reviewNote == null) {
				throw new ApiException(HttpStatus.BAD_REQUEST, "REVIEW_REASON_REQUIRED",
						"Vui lòng nhập lý do khi từ chối hoặc tạm ngưng công ty");
			}
		}

		LocalDateTime now = LocalDateTime.now();
		// verified_at is set by the first approval. Reactivating a suspended company keeps the original date.
		LocalDateTime verifiedAt = from == CompanyStatus.PENDING && target == CompanyStatus.VERIFIED
				? now
				: company.getVerifiedAt();

		int updated = companyRepository.updateStatusIfCurrent(companyId, from, target, verifiedAt, reviewNote, now);
		if (updated == 0) {
			// Another request changed the status after it was read above.
			throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATUS_TRANSITION",
					"Trạng thái công ty vừa thay đổi, vui lòng tải lại và thử lại");
		}

		auditLogService.record(adminId, actionFor(from, target), "COMPANY", String.valueOf(companyId),
				details(from, target, reviewNote));
		// The bulk update bypasses the persistence context, so reload the company before building the response.
		Company reviewed = findCompany(companyId);
		notifyMembers(companyId, reviewed.getName(), from, target, reviewNote);
		return toResponses(List.of(reviewed)).get(0);
	}

	private static boolean isAllowedTransition(CompanyStatus from, CompanyStatus to, Company company) {
		return switch (to) {
			case VERIFIED -> from == CompanyStatus.PENDING
					|| (from == CompanyStatus.SUSPENDED && company.getVerifiedAt() != null);
			case REJECTED -> from == CompanyStatus.PENDING;
			case SUSPENDED -> from == CompanyStatus.VERIFIED;
			default -> false;
		};
	}

	private static String actionFor(CompanyStatus from, CompanyStatus to) {
		return switch (to) {
			case VERIFIED -> from == CompanyStatus.SUSPENDED ? "COMPANY_REACTIVATED" : "COMPANY_VERIFIED";
			case REJECTED -> "COMPANY_REJECTED";
			case SUSPENDED -> "COMPANY_SUSPENDED";
			default -> throw new IllegalArgumentException("Unsupported target status: " + to);
		};
	}

	private static Map<String, Object> details(CompanyStatus from, CompanyStatus to, String reason) {
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("from", from.name());
		details.put("to", to.name());
		details.put("reason", reason);
		return details;
	}

	/** Emails the owner and admins of the company about the decision, except those who turned off emails. */
	private void notifyMembers(Long companyId, String companyName, CompanyStatus from, CompanyStatus to, String reason) {
		String subject;
		String intro;
		if (to == CompanyStatus.VERIFIED && from == CompanyStatus.SUSPENDED) {
			subject = "Công ty " + companyName + " đã được mở lại";
			intro = "Công ty của bạn đã được quản trị viên mở lại sau khi tạm ngưng.";
		} else if (to == CompanyStatus.VERIFIED) {
			subject = "Công ty " + companyName + " đã được duyệt";
			intro = "Công ty của bạn đã được quản trị viên duyệt.";
		} else if (to == CompanyStatus.REJECTED) {
			subject = "Công ty " + companyName + " chưa được duyệt";
			intro = "Công ty của bạn chưa được duyệt. Bạn có thể cập nhật thông tin công ty và gửi duyệt lại.";
		} else {
			subject = "Công ty " + companyName + " đã bị tạm ngưng";
			intro = "Công ty của bạn đã bị tạm ngưng. Trong thời gian này bạn không thể sửa thông tin công ty.";
		}
		String body = "Xin chào,\n\n" + intro + "\n\n"
				+ (reason == null ? "" : "Lý do: " + reason + "\n\n")
				+ "Trân trọng,\nHệ thống tuyển dụng";

		List<String> recipients = recruiterProfileRepository.findNotifiableMemberEmails(companyId,
				List.of(MembershipRole.OWNER, MembershipRole.ADMIN));
		for (String email : recipients) {
			emailSender.send(email, subject, body);
		}
	}

	/**
	 * Builds responses for a batch of companies with three queries in total (members, owner users),
	 * not one query per company.
	 */
	private List<AdminCompanyResponse> toResponses(List<Company> companies) {
		if (companies.isEmpty()) {
			return List.of();
		}
		List<Long> companyIds = companies.stream().map(Company::getId).toList();
		Map<Long, List<RecruiterProfile>> membersByCompany = recruiterProfileRepository.findByCompanyIdIn(companyIds)
				.stream()
				.collect(Collectors.groupingBy(RecruiterProfile::getCompanyId));
		Set<Long> ownerUserIds = membersByCompany.values().stream()
				.flatMap(List::stream)
				.filter(profile -> profile.getMembershipRole() == MembershipRole.OWNER)
				.map(RecruiterProfile::getUserId)
				.collect(Collectors.toSet());
		Map<Long, User> usersById = userRepository.findAllById(ownerUserIds).stream()
				.collect(Collectors.toMap(User::getId, Function.identity()));

		return companies.stream()
				.map(company -> {
					List<RecruiterProfile> members = membersByCompany.getOrDefault(company.getId(), List.of());
					CompanyOwnerResponse owner = members.stream()
							.filter(profile -> profile.getMembershipRole() == MembershipRole.OWNER)
							.findFirst()
							.map(profile -> new CompanyOwnerResponse(profile.getUserId(),
									emailOf(usersById.get(profile.getUserId())),
									profile.getFullName(),
									profile.getPhone()))
							.orElse(null);
					return AdminCompanyResponse.from(company, owner, members.size());
				})
				.toList();
	}

	/**
	 * Builds a LIKE pattern for a lowercase search. "!" escapes "%" and "_" so they match literally.
	 * Returns null when there is no search text.
	 */
	static String toLikePattern(String q) {
		String text = trimToNull(q);
		if (text == null) {
			return null;
		}
		String escaped = text.toLowerCase(Locale.ROOT)
				.replace("!", "!!")
				.replace("%", "!%")
				.replace("_", "!_");
		return "%" + escaped + "%";
	}

	private Company findCompany(Long companyId) {
		return companyRepository.findById(companyId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND",
						"Không tìm thấy công ty"));
	}

	private static String emailOf(User user) {
		return user == null ? null : user.getEmail();
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
