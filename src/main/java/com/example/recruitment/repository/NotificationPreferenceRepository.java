package com.example.recruitment.repository;

import com.example.recruitment.entity.NotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;

/** Notification settings keyed by user id. */
public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, Long> {
}
