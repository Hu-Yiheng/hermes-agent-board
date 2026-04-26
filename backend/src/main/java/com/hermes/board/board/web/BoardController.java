package com.hermes.board.board.web;

import com.hermes.board.board.domain.WorkItem;
import com.hermes.board.board.repository.WorkItemRepository;
import com.hermes.board.board.service.WorkflowProjectionService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/board")
public class BoardController {

  private final WorkflowProjectionService workflowProjectionService;
  private final WorkItemRepository workItemRepository;

  public BoardController(WorkflowProjectionService workflowProjectionService, WorkItemRepository workItemRepository) {
    this.workflowProjectionService = workflowProjectionService;
    this.workItemRepository = workItemRepository;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  @Transactional
  public Map<String, Object> board() {
    workflowProjectionService.project();
    List<BoardColumnResponse> columns = List.of("inbox", "running", "blocked", "needs_review", "promote", "done")
      .stream()
      .map(status -> new BoardColumnResponse(
        status,
        status.replace('_', ' '),
        workItemRepository.findAllByOrderByUpdatedAtDesc().stream()
          .filter(item -> status.equals(item.getStatus()))
          .map(this::toResponse)
          .toList()
      ))
      .toList();

    return Map.of("columns", columns);
  }

  @PatchMapping("/work-items/{workItemId}")
  @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER')")
  public WorkItemResponse updateWorkItem(@PathVariable Long workItemId, @RequestBody UpdateWorkItemRequest request) {
    WorkItem workItem = workItemRepository.findById(workItemId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Work item not found"));

    if (request.status() != null && !request.status().isBlank()) {
      workItem.setStatus(request.status());
    }
    if (request.owner() != null) {
      workItem.setOwner(request.owner().isBlank() ? null : request.owner().trim());
    }
    if (request.priority() != null && !request.priority().isBlank()) {
      workItem.setPriority(request.priority().toUpperCase());
    }
    workItem.setUpdatedAt(LocalDateTime.now());

    return toResponse(workItemRepository.save(workItem));
  }

  private WorkItemResponse toResponse(WorkItem workItem) {
    return new WorkItemResponse(
      workItem.getId(),
      workItem.getItemType(),
      workItem.getTitle(),
      workItem.getStatus(),
      workItem.getPriority(),
      workItem.getOwner(),
      workItem.getNodeName(),
      workItem.getProfileName(),
      workItem.getRecommendedAction(),
      workItem.getLinkedRunId(),
      workItem.getLinkedReviewId()
    );
  }
}
