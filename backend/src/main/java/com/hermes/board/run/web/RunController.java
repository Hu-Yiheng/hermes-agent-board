package com.hermes.board.run.web;

import com.hermes.board.run.domain.Run;
import com.hermes.board.run.repository.RunCheckpointRepository;
import com.hermes.board.run.repository.RunEventRepository;
import com.hermes.board.run.repository.RunRepository;
import com.hermes.board.run.service.RunSyncService;
import jakarta.persistence.criteria.JoinType;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/runs")
public class RunController {

  private final RunRepository runRepository;
  private final RunEventRepository runEventRepository;
  private final RunCheckpointRepository runCheckpointRepository;
  private final RunSyncService runSyncService;

  public RunController(
    RunRepository runRepository,
    RunEventRepository runEventRepository,
    RunCheckpointRepository runCheckpointRepository,
    RunSyncService runSyncService
  ) {
    this.runRepository = runRepository;
    this.runEventRepository = runEventRepository;
    this.runCheckpointRepository = runCheckpointRepository;
    this.runSyncService = runSyncService;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  @Transactional(readOnly = true)
  public RunListResponse listRuns(
    @RequestParam(required = false) Long nodeId,
    @RequestParam(required = false) Long profileId,
    @RequestParam(required = false) String status,
    @RequestParam(required = false) String keyword,
    @RequestParam(required = false) Boolean needsReview,
    @RequestParam(defaultValue = "0") int page,
    @RequestParam(defaultValue = "20") int size
  ) {
    Specification<Run> specification = Specification.where(null);

    if (nodeId != null) {
      specification = specification.and((root, query, builder) -> {
        var profile = root.join("profile", JoinType.LEFT);
        var node = profile.join("node", JoinType.LEFT);
        return builder.equal(node.get("id"), nodeId);
      });
    }

    if (profileId != null) {
      specification = specification.and((root, query, builder) -> builder.equal(root.get("profile").get("id"), profileId));
    }

    if (status != null && !status.isBlank()) {
      specification = specification.and((root, query, builder) -> builder.equal(root.get("status"), status.toUpperCase()));
    }

    if (keyword != null && !keyword.isBlank()) {
      specification = specification.and((root, query, builder) -> builder.like(
        builder.lower(root.get("title")),
        "%" + keyword.toLowerCase() + "%"
      ));
    }

    if (Boolean.TRUE.equals(needsReview)) {
      specification = specification.and((root, query, builder) -> builder.isTrue(root.get("needsReview")));
    }

    var resultPage = runRepository.findAll(specification, PageRequest.of(page, size));

    List<RunSummaryResponse> items = resultPage.getContent().stream()
      .map(this::toSummary)
      .toList();

    return new RunListResponse(items, resultPage.getTotalElements(), page, size);
  }

  @GetMapping("/{runId}")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  @Transactional
  public RunDetailResponse getRun(@PathVariable Long runId) {
    Run run = runRepository.findById(runId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Run not found"));

    if (runEventRepository.findAllByRunOrderByCreatedAtAsc(run).isEmpty()) {
      runSyncService.hydrateRunDetail(run);
    }

    List<RunTimelineItemResponse> timeline = runEventRepository.findAllByRunOrderByCreatedAtAsc(run).stream()
      .map(event -> new RunTimelineItemResponse(event.getCreatedAt(), event.getEventCategory(), event.getMessage()))
      .toList();

    List<RunLogItemResponse> logs = runEventRepository.findAllByRunOrderByCreatedAtAsc(run).stream()
      .filter(event -> "LOG".equals(event.getEventType()))
      .map(event -> new RunLogItemResponse(event.getCreatedAt(), event.getEventLevel(), event.getMessage()))
      .toList();

    List<RunCheckpointResponse> checkpoints = runCheckpointRepository.findAllByRunOrderByCreatedAtAsc(run).stream()
      .map(checkpoint -> new RunCheckpointResponse(checkpoint.getExternalCheckpointId(), checkpoint.getCreatedAt(), checkpoint.getSummary()))
      .toList();

    return new RunDetailResponse(
      run.getId(),
      run.getExternalRunId(),
      run.getTitle(),
      run.getStatus().name(),
      run.getBlockerReason(),
      run.getProfile() != null && run.getProfile().getNode() != null ? run.getProfile().getNode().getName() : null,
      run.getProfile() != null ? run.getProfile().getDisplayName() : null,
      run.getSourcePlatform(),
      run.getModel(),
      run.getProvider(),
      run.getDurationMs(),
      run.getToolCallCount(),
      run.getChildRunCount(),
      run.getEstimatedCostUsd(),
      run.getFailureStage(),
      run.getRootCauseCategory(),
      run.isHasCheckpoint(),
      run.isNeedsReview(),
      run.getStartedAt(),
      run.getFinishedAt(),
      run.getUpdatedAt() == null ? LocalDateTime.now() : run.getUpdatedAt(),
      timeline,
      logs,
      checkpoints
    );
  }

  @PostMapping("/{runId}/checkpoints/{checkpointId}/rollback")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public void rollback(@PathVariable Long runId, @PathVariable String checkpointId) {
    runSyncService.rollbackCheckpoint(runId, checkpointId);
  }

  private RunSummaryResponse toSummary(Run run) {
    return new RunSummaryResponse(
      run.getId(),
      run.getExternalRunId(),
      run.getProfile() != null && run.getProfile().getNode() != null ? run.getProfile().getNode().getId() : null,
      run.getProfile() != null && run.getProfile().getNode() != null ? run.getProfile().getNode().getName() : null,
      run.getProfile() != null ? run.getProfile().getId() : null,
      run.getProfile() != null ? run.getProfile().getDisplayName() : null,
      run.getTitle(),
      run.getStatus().name(),
      run.getBlockerReason(),
      run.getSourcePlatform(),
      run.getModel(),
      run.getProvider(),
      run.getDurationMs(),
      run.getToolCallCount(),
      run.getChildRunCount(),
      run.getEstimatedCostUsd(),
      run.getFailureStage(),
      run.getRootCauseCategory(),
      run.isHasCheckpoint(),
      run.isNeedsReview(),
      run.getStartedAt(),
      run.getFinishedAt(),
      run.getUpdatedAt()
    );
  }
}
