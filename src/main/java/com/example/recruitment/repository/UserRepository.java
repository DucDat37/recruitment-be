package com.example.recruitment.repository;

import com.example.recruitment.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	/**
	 * The user's email, or empty when the user turned off email notifications (UC-14). A user without a
	 * notification_preferences row receives emails. Not for security emails, which are always sent.
	 */
	@Query("""
			SELECT u.email FROM User u
			WHERE u.id = :userId
			  AND NOT EXISTS (SELECT n FROM NotificationPreference n WHERE n.userId = u.id AND n.emailEnabled = false)
			""")
	Optional<String> findNotifiableEmail(@Param("userId") Long userId);
}
