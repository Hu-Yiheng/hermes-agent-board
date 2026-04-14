package com.hermes.board.board.repository;

import com.hermes.board.board.domain.WorkItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkItemRepository extends JpaRepository<WorkItem, Long> {

  Optional<WorkItem> findByLinkedRunId(Long linkedRunId);

  Optional<WorkItem> findByLinkedReviewId(Long linkedReviewId);

  List<WorkItem> findAllByOrderByUpdatedAtDesc();
}
