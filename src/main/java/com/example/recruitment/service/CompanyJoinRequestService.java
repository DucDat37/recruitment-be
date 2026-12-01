package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.company.CompanyJoinRequestResponse;
import com.example.recruitment.dto.company.JoinRequesterResponse;
import com.example.recruitment.dto.company.JoinReviewerResponse;
import com.example.recruitment.dto.company.RejectJoinRequestRequest;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.CompanyJoinRequest;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JoinRequestStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyJoinRequestRepository;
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
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Company side of join requests (UC-11): the OWNER and ADMIN of a company list, approve and reject the requests
 * sent to it. Approving creates the requester's recruiter profile as MEMBER.
 */
@Service
@RequiredArgsConstructor
public class CompanyJoinRequestService {

	/** Upper bound for the page size of the request list. */
	static final int MAX_PAGE_SIZE = 100;

	private final CompanyJoinRequestRepository joinRequestRepository;
	private final RecruiterProfileRepository recruiterProfileRepository;
	private final CompanyRepository companyRepository;
	private final UserRepository userRepository;
	private final AuditLogService auditLogService;
	private final EmailSender emailSender;

	/**
	 * Lists the requests sent to the caller's company. The PENDING queue is sorted oldest first, the other
	 * statuses newest first.
	 */
	@Transactional(readOnly = true)
	public PageResponse<CompanyJoinRequestResponse> list(Long userId, JoinRequestStatus status, int page, int size) {
		RecruiterProfile manager = findManager(userId);
		Sort.Direction direction = status == JoinRequestStatus.PENDING ? Sort.Direction.ASC : Sort.Direction.DESC;
		Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
				Sort.by(direction, "createdAt", "id"));
		Page<CompanyJoinRequest> result = joinRequestRepository.search(manager.getCompanyId(), status, pageable);
		return PageResponse.of(toResponses(result.getContent()), result);
	}

	/**
	 * Approves a pending request and makes the requester a MEMBER of the company.
	 *
	 * <p>The requester normally has no profile here: creating a company cancels their pending request, and
	 * the conditional UPDATE below loses to that cancellation. The {@code existsById} check is a clear error for
	 * the remaining race; the primary key of {@code recruiter_profiles} is the last guard. Every error rolls the
	 * whole approval back, including a failed email ({@code MAIL_SEND_FAILED}).</p>
	 */
	@Transactional
	public CompanyJoinRequestResponse approve(Long userId, Long requestId) {
		RecruiterProfile manager = findManager(userId);
		CompanyJoinRequest request = findRequest(manager.getCompanyId(), requestId);
		if (request.getStatus() != JoinRequestStatus.PENDING) {
			throw notPending();
		}
		Company company = findCompany(manager.getCompanyId());
		if (company.getStatus() != CompanyStatus.VERIFIED) {
			throw new ApiException(HttpStatus.CONFLICT, "COMPANY_NOT_VERIFIED",
					"Công ty chưa được duyệt hoặc đang tạm ngưng nên không thể nhận thêm thành viên");
		}

		Long requesterId = request.getUserId();
		if (recruiterProfileRepository.existsById(requesterId)) {
			throw new ApiException(HttpStatus.CONFLICT, "REQUESTER_ALREADY_IN_COMPANY",
					"Người gửi yêu cầu đã thuộc một công ty khác. Hãy từ chối yêu cầu này");
		}
		if (joinRequestRepository.updateStatusIfCurrent(requestId, JoinRequestStatus.PENDING,
				JoinRequestStatus.APPROVED, userId, null, LocalDateTime.now()) == 0) {
			throw notPending();
		}

		RecruiterProfile member = new RecruiterProfile(requesterId, company.getId(), request.getFullName(),
				MembershipRole.MEMBER);
		member.setJobTitle(request.getJobTitle());
		member.setPhone(request.getPhone());
		recruiterProfileRepository.save(member);

		auditLogService.record(userId, "COMPANY_JOIN_APPROVED", "COMPANY_JOIN_REQUEST", String.valueOf(requestId),
				details(company.getId(), requesterId, null));
		notifyRequester(requesterId, company.getName(), true, null);
		return toResponses(List.of(reload(requestId))).get(0);
	}

	/** Rejects a pending request. The reason is optional. */
	@Transactional
	public CompanyJoinRequestResponse reject(Long userId, Long requestId, RejectJoinRequestRequest body) {
		RecruiterProfile manager = findManager(userId);
		CompanyJoinRequest found = findRequest(manager.getCompanyId(), requestId);
		Long requesterId = found.getUserId();
		String reason = body == null ? null : trimToNull(body.reason());

		if (joinRequestRepository.updateStatusIfCurrent(requestId, JoinRequestStatus.PENDING,
				JoinRequestStatus.REJECTED, userId, reason, LocalDateTime.now()) == 0) {
			throw notPending();
		}
		Company company = findCompany(manager.getCompanyId());
		auditLogService.record(userId, "COMPANY_JOIN_REJECTED", "COMPANY_JOIN_REQUEST", String.valueOf(requestId),
				details(company.getId(), requesterId, reason));
		notifyRequester(requesterId, company.getName(), false, reason);
		return toResponses(List.of(reload(requestId))).get(0);
	}

	/** Builds the response for a batch of requests with one query for requesters and one for reviewers. */
	private List<CompanyJoinRequestResponse> toResponses(List<CompanyJoinRequest> requests) {
		Set<Long> requesterIds = requests.stream().map(CompanyJoinRequest::getUserId).collect(Collectors.toSet());
		Set<Long> reviewerIds = requests.stream().map(CompanyJoinRequest::getReviewedBy)
				.filter(Objects::nonNull).collect(Collectors.toSet());
		Map<Long, User> requesters = userRepository.findAllById(requesterIds).stream()
				.collect(Collectors.toMap(User::getId, Function.identity()));
		Map<Long, RecruiterProfile> reviewers = recruiterProfileRepository.findAllById(reviewerIds).stream()
				.collect(Collectors.toMap(RecruiterProfile::getUserId, Function.identity()));

		return requests.stream().map(request -> {
			User requester = requesters.get(request.getUserId());
			JoinRequesterResponse requesterView = new JoinRequesterResponse(request.getUserId(),
					requester == null ? null : requester.getEmail(), request.getFullName(), request.getJobTitle(),
					request.getPhone());
			JoinReviewerResponse reviewer = null;
			if (request.getReviewedBy() != null) {
				RecruiterProfile profile = reviewers.get(request.getReviewedBy());
				reviewer = new JoinReviewerResponse(request.getReviewedBy(),
						profile == null ? null : profile.getFullName());
			}
			return new CompanyJoinRequestResponse(request.getId(), requesterView, request.getMessage(),
					request.getStatus(), request.getReviewNote(), reviewer, request.getCreatedAt(),
					request.getReviewedAt());
		}).toList();
	}

	private void notifyRequester(Long requesterId, String companyName, boolean approved, String reason) {
		String subject = approved
				? "Yêu cầu gia nhập công ty " + companyName + " đã được chấp nhận"
				: "Yêu cầu gia nhập công ty " + companyName + " chưa được chấp nhận";
		String intro = approved
				? "Yêu cầu gia nhập công ty của bạn đã được chấp nhận. Bạn có thể đăng nhập để xem hồ sơ và công ty của mình."
				: "Yêu cầu gia nhập công ty của bạn chưa được chấp nhận. Bạn có thể gửi lại yêu cầu gia nhập.";
		String body = "Xin chào,\n\n" + intro + "\n\n"
				+ (reason == null ? "" : "Lý do: " + reason + "\n\n")
				+ "Trân trọng,\nHệ thống tuyển dụng";
		userRepository.findNotifiableEmail(requesterId).ifPresent(email -> emailSender.send(email, subject, body));
	}

	/** The caller's profile, which must belong to an OWNER or ADMIN of the company. */
	private RecruiterProfile findManager(Long userId) {
		RecruiterProfile profile = recruiterProfileRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RECRUITER_PROFILE_NOT_FOUND",
						"Bạn chưa thuộc công ty nào"));
		if (!profile.getMembershipRole().canManageCompany()) {
			throw new ApiException(HttpStatus.FORBIDDEN, "COMPANY_PERMISSION_DENIED",
					"Chỉ chủ sở hữu hoặc quản trị viên của công ty mới được duyệt yêu cầu gia nhập");
		}
		return profile;
	}

	/** A request that belongs to another company is reported as not found. */
	private CompanyJoinRequest findRequest(Long companyId, Long requestId) {
		return joinRequestRepository.findByIdAndCompanyId(requestId, companyId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "JOIN_REQUEST_NOT_FOUND",
						"Không tìm thấy yêu cầu gia nhập"));
	}

	private CompanyJoinRequest reload(Long requestId) {
		return joinRequestRepository.findById(requestId)
				.orElseThrow(() -> new IllegalStateException("Join request " + requestId + " disappeared"));
	}

	private Company findCompany(Long companyId) {
		return companyRepository.findById(companyId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND",
						"Không tìm thấy công ty"));
	}

	private static ApiException notPending() {
		return new ApiException(HttpStatus.CONFLICT, "JOIN_REQUEST_NOT_PENDING",
				"Yêu cầu gia nhập này không còn ở trạng thái chờ duyệt");
	}

	private static Map<String, Object> details(Long companyId, Long requesterId, String reason) {
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("companyId", companyId);
		details.put("requesterId", requesterId);
		details.put("reason", reason);
		return details;
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
