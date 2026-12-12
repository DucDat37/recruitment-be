package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.notification.NotificationResponse;
import com.example.recruitment.dto.notification.ReadAllResponse;
import com.example.recruitment.dto.notification.UnreadCountResponse;
import com.example.recruitment.entity.Notification;
import com.example.recruitment.entity.NotificationPreference;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.NotificationType;
import com.example.recruitment.entity.enums.UserStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.NotificationPreferenceRepository;
import com.example.recruitment.repository.NotificationRepository;
import com.example.recruitment.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * In-app notifications and the emails that go with them (UC-42, UC-43).
 *
 * <p>{@link #record} stores a notification for each recipient whose settings allow it and returns the emails to send.
 * The caller sends those emails after the commit, so a failed email never rolls back a change (decision P9-10).
 * Only some types are also sent by email (decision P9-7).</p>
 */
@Service
public class NotificationService {

	static final int DEFAULT_PAGE_SIZE = 20;
	static final int MAX_PAGE_SIZE = 100;
	static final Set<NotificationType> EMAIL_TYPES = EnumSet.of(NotificationType.APPLICATION_STATUS_CHANGED,
			NotificationType.JOB_ALERT);

	private final NotificationRepository notificationRepository;
	private final NotificationPreferenceRepository preferenceRepository;
	private final UserRepository userRepository;
	private final Clock clock;

	@Autowired
	public NotificationService(NotificationRepository notificationRepository,
							   NotificationPreferenceRepository preferenceRepository, UserRepository userRepository) {
		this(notificationRepository, preferenceRepository, userRepository,
				Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	NotificationService(NotificationRepository notificationRepository,
						NotificationPreferenceRepository preferenceRepository, UserRepository userRepository,
						Clock clock) {
		this.notificationRepository = notificationRepository;
		this.preferenceRepository = preferenceRepository;
		this.userRepository = userRepository;
		this.clock = clock;
	}

	/**
	 * Stores the notification for every active recipient who allows in-app notifications, and returns the emails of
	 * the recipients who allow email for this type. A recipient without a settings row gets both (UC-14 defaults).
	 *
	 * @param link where the email points, or null for an email without a link
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public List<NotificationEmail> record(Collection<Long> userIds, NotificationType type, String title, String body,
										  String link, Map<String, Object> payload) {
		if (userIds.isEmpty()) {
			return List.of();
		}
		LocalDateTime now = now();
		Map<Long, User> users = userRepository.findAllById(userIds).stream()
				.collect(Collectors.toMap(User::getId, Function.identity()));
		Map<Long, NotificationPreference> preferences = preferenceRepository.findAllById(userIds).stream()
				.collect(Collectors.toMap(NotificationPreference::getUserId, Function.identity()));
		List<NotificationEmail> emails = new ArrayList<>();
		for (Long userId : new LinkedHashSet<>(userIds)) {
			User user = users.get(userId);
			if (user == null || user.getStatus() != UserStatus.ACTIVE) {
				continue;
			}
			NotificationPreference preference = preferences.get(userId);
			boolean inApp = preference == null || preference.isInAppEnabled();
			boolean byEmail = preference == null || preference.isEmailEnabled();
			if (inApp) {
				notificationRepository.save(new Notification(userId, type, title, body, payload, now));
			}
			if (byEmail && EMAIL_TYPES.contains(type)) {
				emails.add(new NotificationEmail(user.getEmail(), title, emailBody(body, link)));
			}
		}
		return emails;
	}

	/** The caller's notifications, newest first (UC-43). {@code unreadOnly} keeps only unread ones. */
	@Transactional(readOnly = true)
	public PageResponse<NotificationResponse> list(Long userId, boolean unreadOnly, int page, int size) {
		PageRequest pageable = PageRequest.of(Math.max(page, 0),
				size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE),
				Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
		Page<Notification> result = unreadOnly
				? notificationRepository.findByUserIdAndReadAtIsNull(userId, pageable)
				: notificationRepository.findByUserId(userId, pageable);
		return PageResponse.of(result.getContent().stream().map(NotificationResponse::from).toList(), result);
	}

	@Transactional(readOnly = true)
	public UnreadCountResponse unreadCount(Long userId) {
		return new UnreadCountResponse(notificationRepository.countByUserIdAndReadAtIsNull(userId));
	}

	/** Marks one notification read (UC-43). Reading it again keeps the first read time. */
	@Transactional
	public NotificationResponse markRead(Long userId, Long notificationId) {
		Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOTIFICATION_NOT_FOUND",
						"Không tìm thấy thông báo."));
		notification.markRead(now());
		return NotificationResponse.from(notification);
	}

	/** Marks every unread notification of the caller as read (UC-43). */
	@Transactional
	public ReadAllResponse markAllRead(Long userId) {
		return new ReadAllResponse(notificationRepository.markAllRead(userId, now()));
	}

	private static String emailBody(String body, String link) {
		return "Xin chào,\n\n" + body + (link == null ? "" : "\n\nXem chi tiết: " + link)
				+ "\n\nTrân trọng,\nHệ thống tuyển dụng";
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}
}
