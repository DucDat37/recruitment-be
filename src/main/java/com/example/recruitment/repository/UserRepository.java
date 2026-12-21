package com.example.recruitment.repository;

import java.util.List;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.entity.enums.UserStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

	/**
	 * Loads the user and locks its row until the transaction ends ({@code SELECT ... FOR UPDATE}). Used to run
	 * one user's resume changes one after another, so the default-resume and resume-count rules hold.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT u FROM User u WHERE u.id = :userId")
	Optional<User> findByIdForUpdate(@Param("userId") Long userId);

	/**
	 * Admin search. {@code pattern} is a lowercase LIKE pattern already escaped with "!" (or null for no text filter);
	 * it is matched against the email.
	 */
	@Query("""
			SELECT u FROM User u
			WHERE (:role IS NULL OR u.role = :role)
			  AND (:status IS NULL OR u.status = :status)
			  AND (:pattern IS NULL OR LOWER(u.email) LIKE :pattern ESCAPE '!')
			""")
	Page<User> search(@Param("role") UserRole role, @Param("status") UserStatus status,
					  @Param("pattern") String pattern, Pageable pageable);

	/** Users per role, for the admin dashboard (UC-52). */
	@Query("SELECT u.role, COUNT(u) FROM User u GROUP BY u.role")
	List<Object[]> countByRole();
}
