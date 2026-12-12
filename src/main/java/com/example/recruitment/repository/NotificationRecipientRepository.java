package com.example.recruitment.repository;

import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.enums.MembershipRole;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/**
 * User ids of the recruiters of a company who should hear about a job: members with one of the given roles, and the
 * job's creator if still a member. Emails and preferences are checked by {@code NotificationService}.
 */
public interface NotificationRecipientRepository extends Repository<RecruiterProfile, Long> {

	@Query("""
			SELECT p.userId FROM RecruiterProfile p
			WHERE p.companyId = :companyId AND (p.membershipRole IN :roles OR p.userId = :creatorId)
			""")
	List<Long> findCompanyRecipientIds(@Param("companyId") Long companyId,
									   @Param("roles") Collection<MembershipRole> roles,
									   @Param("creatorId") Long creatorId);
}
