package com.example.recruitment.entity;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** Primary key of {@link RecommendationItem}: {@code (batch_id, job_id)}. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class RecommendationItemId implements Serializable {

	private String batchId;
	private Long jobId;
}
