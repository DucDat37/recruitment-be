package com.example.recruitment.repository;

import com.example.recruitment.entity.RecommendationItem;
import com.example.recruitment.entity.RecommendationItemId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecommendationItemRepository extends JpaRepository<RecommendationItem, RecommendationItemId> {

	List<RecommendationItem> findByBatchIdOrderByRankNoAsc(String batchId);
}
