package com.hermes.board.review.web;

import com.hermes.board.board.repository.WorkItemRepository;
import com.hermes.board.board.service.WorkflowProjectionService;
import com.hermes.board.review.domain.ReviewItem;
import com.hermes.board.review.repository.ReviewItemRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/review")
public class ReviewController {

  private final WorkflowProjectionService workflowProjectionService;
  private final ReviewItemRepository reviewItemRepository;
  private final WorkItemRepository workItemRepository;

  public ReviewController(
    WorkflowProjectionService workflowProjectionService,
    ReviewItemRepository reviewItemRepository,
    WorkItemRepository workItemRepository
  ) {
    this.workflowProjectionService = workflowProjectionService;
    this.reviewItemRepository = reviewItemRepository;
    this.workItemRepository = workItemRepository;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER')")
  @Transactional(readOnly = true)
  public List<ReviewItemResponse> listReviewItems() {
    workflowProjectionService.project();
    return reviewItemRepository.findAllByOrderByCreatedAtDesc().stream()
      .map(this::toResponse)
      .toList();
  }

  @PostMapping("/{reviewItemId}/approve")
  @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER')")
  public ReviewItemResponse approve(@PathVariable Long reviewItemId) {
    return resolve(reviewItemId, "APPROVED", "Approved");
  }

  @PostMapping("/{reviewItemId}/reject")
  @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER')")
  public ReviewItemResponse reject(@PathVariable Long reviewItemId) {
    return resolve(reviewItemId, "REJECTED", "Rejected");
  }

  private ReviewItemResponse resolve(Long reviewItemId, String status, String note) {
    ReviewItem reviewItem = reviewItemRepository.findById(reviewItemId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Review item not found"));

    reviewItem.setStatus(status);
    reviewItem.setResolutionNote(note);
    reviewItem.setResolvedAt(LocalDateTime.now());
    ReviewItem saved = reviewItemRepository.save(reviewItem);

    workItemRepository.findByLinkedReviewId(reviewItemId).ifPresent(workItem -> {
      workItem.setStatus("done");
      workItemRepository.save(workItem);
    });

    return toResponse(saved);
  }

  private ReviewItemResponse toResponse(ReviewItem item) {
    return new ReviewItemResponse(
      item.getId(),
      item.getReviewType(),
      item.getStatus(),
      item.getTitle(),
      item.getSummary(),
      item.getLinkedRunId(),
      item.getLinkedMemoryId(),
      item.getCreatedAt(),
      item.getResolvedAt()
    );
  }
}
