package com.hermes.board.review.repository;

import com.hermes.board.review.domain.ReviewItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewItemRepository extends JpaRepository<ReviewItem, Long> {

  Optional<ReviewItem> findByReviewTypeAndLinkedRunId(String reviewType, Long linkedRunId);

  Optional<ReviewItem> findByReviewTypeAndLinkedMemoryId(String reviewType, Long linkedMemoryId);

  List<ReviewItem> findAllByOrderByCreatedAtDesc();
}
