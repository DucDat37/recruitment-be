package com.example.recruitment.repository;

import com.example.recruitment.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

/** In-app notifications (UC-42, UC-43). */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

	Page<Notification> findByUserId(Long userId, Pageable pageable);

	Page<Notification> findByUserIdAndReadAtIsNull(Long userId, Pageable pageable);

	/** The notification if it belongs to the user; another user's notification is not found. */
	Optional<Notification> findByIdAndUserId(Long id, Long userId);

	long countByUserIdAndReadAtIsNull(Long userId);

	/** Marks every unread notification of the user as read at {@code now}. Returns the row count. */
	@Modifying
	@Query("UPDATE Notification n SET n.readAt = :now WHERE n.userId = :userId AND n.readAt IS NULL")
	int markAllRead(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
