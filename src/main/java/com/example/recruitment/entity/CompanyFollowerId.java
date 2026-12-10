package com.example.recruitment.entity;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** Primary key of {@link CompanyFollower}: {@code (candidate_id, company_id)}. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class CompanyFollowerId implements Serializable {

	private Long candidateId;
	private Long companyId;
}
