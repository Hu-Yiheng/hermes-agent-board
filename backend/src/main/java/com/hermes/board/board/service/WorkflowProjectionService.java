package com.hermes.board.board.service;

import com.hermes.board.board.domain.WorkItem;
import com.hermes.board.board.repository.WorkItemRepository;
import com.hermes.board.memory.domain.MemoryEntry;
import com.hermes.board.memory.repository.MemoryEntryRepository;
import com.hermes.board.review.domain.ReviewItem;
import com.hermes.board.review.repository.ReviewItemRepository;
import com.hermes.board.run.domain.Run;
import com.hermes.board.run.domain.RunStatus;
import com.hermes.board.run.repository.RunCheckpointRepository;
import com.hermes.board.run.repository.RunRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkflowProjectionService {

  private final RunRepository runRepository;
  private final RunCheckpointRepository runCheckpointRepository;
  private final WorkItemRepository workItemRepository;
  private final ReviewItemRepository reviewItemRepository;
  private final MemoryEntryRepository memoryEntryRepository;
  private final Clock clock;

  public WorkflowProjectionService(
    RunRepository runRepository,
    RunCheckpointRepository runCheckpointRepository,
    WorkItemRepository workItemRepository,
    ReviewItemRepository reviewItemRepository,
    MemoryEntryRepository memoryEntryRepository,
    Clock clock
  ) {
    this.runRepository = runRepository;
    this.runCheckpointRepository = runCheckpointRepository;
    this.workItemRepository = workItemRepository;
    this.reviewItemRepository = reviewItemRepository;
    this.memoryEntryRepository = memoryEntryRepository;
    this.clock = clock;
  }

  @Transactional
  public void project() {
    runRepository.findAll().forEach(this::projectRun);
    memoryEntryRepository.findAll().forEach(this::projectMemory);
  }

  private void projectRun(Run run) {
    WorkItem workItem = workItemRepository.findByLinkedRunId(run.getId())
      .orElseGet(() -> createWorkItem(run));

    workItem.setTitle(run.getTitle());
    workItem.setNodeName(run.getProfile() != null && run.getProfile().getNode() != null ? run.getProfile().getNode().getName() : null);
    workItem.setProfileName(run.getProfile() != null ? run.getProfile().getDisplayName() : null);
    workItem.setRecommendedAction(recommendedAction(run.getStatus()));
    workItem.setStatus(mapWorkItemStatus(run.getStatus()));
    workItem.setUpdatedAt(LocalDateTime.now(clock));
    workItemRepository.save(workItem);

    if (run.getStatus() == RunStatus.FAILED || run.getStatus() == RunStatus.BLOCKED) {
      ReviewItem reviewItem = reviewItemRepository.findByReviewTypeAndLinkedRunId("DANGEROUS_ACTION", run.getId())
        .orElseGet(() -> createReviewItem("DANGEROUS_ACTION", run.getId(), null));
      reviewItem.setTitle(run.getTitle());
      reviewItem.setSummary("Investigate blocked/failed run");
      reviewItem.setPayload("{\"runId\":" + run.getId() + "}");
      reviewItemRepository.save(reviewItem);
      workItem.setLinkedReviewId(reviewItem.getId());
      workItemRepository.save(workItem);
    }

    if (run.getStatus() == RunStatus.SUCCEEDED && !runCheckpointRepository.findAllByRunOrderByCreatedAtAsc(run).isEmpty()) {
      ReviewItem reviewItem = reviewItemRepository.findByReviewTypeAndLinkedRunId("SKILL_CANDIDATE", run.getId())
        .orElseGet(() -> createReviewItem("SKILL_CANDIDATE", run.getId(), null));
      reviewItem.setTitle(run.getTitle());
      reviewItem.setSummary("Successful run with checkpoints can be promoted");
      reviewItem.setPayload("{\"runId\":" + run.getId() + "}");
      reviewItemRepository.save(reviewItem);
      workItem.setLinkedReviewId(reviewItem.getId());
      workItemRepository.save(workItem);
    }
  }

  private void projectMemory(MemoryEntry memoryEntry) {
    if (!"CONFLICT".equalsIgnoreCase(memoryEntry.getStatus())) {
      return;
    }

    ReviewItem reviewItem = reviewItemRepository.findByReviewTypeAndLinkedMemoryId("MEMORY_CONFLICT", memoryEntry.getId())
      .orElseGet(() -> createReviewItem("MEMORY_CONFLICT", null, memoryEntry.getId()));
    reviewItem.setTitle("Memory Conflict");
    reviewItem.setSummary("Resolve memory conflict");
    reviewItem.setPayload("{\"memoryId\":" + memoryEntry.getId() + "}");
    reviewItemRepository.save(reviewItem);
  }

  private WorkItem createWorkItem(Run run) {
    WorkItem workItem = new WorkItem();
    workItem.setItemType("RUN");
    workItem.setLinkedRunId(run.getId());
    workItem.setCreatedAt(LocalDateTime.now(clock));
    workItem.setUpdatedAt(LocalDateTime.now(clock));
    return workItem;
  }

  private ReviewItem createReviewItem(String reviewType, Long linkedRunId, Long linkedMemoryId) {
    ReviewItem reviewItem = new ReviewItem();
    reviewItem.setReviewType(reviewType);
    reviewItem.setStatus("PENDING");
    reviewItem.setLinkedRunId(linkedRunId);
    reviewItem.setLinkedMemoryId(linkedMemoryId);
    reviewItem.setCreatedAt(LocalDateTime.now(clock));
    return reviewItem;
  }

  private String mapWorkItemStatus(RunStatus status) {
    return switch (status) {
      case RUNNING -> "running";
      case BLOCKED -> "blocked";
      case FAILED -> "needs_review";
      case SUCCEEDED -> "promote";
    };
  }

  private String recommendedAction(RunStatus status) {
    return switch (status) {
      case RUNNING -> "Monitor";
      case BLOCKED -> "Inspect blocker";
      case FAILED -> "Review failure";
      case SUCCEEDED -> "Consider promote";
    };
  }
}
