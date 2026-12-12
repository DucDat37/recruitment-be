package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.NotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

/** An in-app notification of one user (UC-42, UC-43). {@code readAt} is null until the user reads it. */
@Entity
@Table(name = "notifications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 60, updatable = false)
	private NotificationType type;

	@Column(nullable = false, length = 200, updatable = false)
	private String title;

	@Column(columnDefinition = "TEXT", updatable = false)
	private String body;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(updatable = false)
	private Map<String, Object> payload;

	@Column(name = "read_at")
	private LocalDateTime readAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	public Notification(Long userId, NotificationType type, String title, String body, Map<String, Object> payload,
						LocalDateTime createdAt) {
		this.userId = userId;
		this.type = type;
		this.title = title;
		this.body = body;
		this.payload = payload;
		this.createdAt = createdAt;
	}

	/** Marks the notification read. The first read time is kept. */
	public void markRead(LocalDateTime at) {
		if (readAt == null) {
			readAt = at;
		}
	}
}
