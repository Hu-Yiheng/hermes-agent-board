package com.hermes.board.run.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hermes.board.automation.domain.Automation;
import com.hermes.board.automation.repository.AutomationRepository;
import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.connector.LocalFsHermesReader;
import com.hermes.board.node.domain.Node;
import com.hermes.board.run.domain.Run;
import com.hermes.board.run.repository.RunCheckpointRepository;
import com.hermes.board.run.repository.RunEventRepository;
import com.hermes.board.run.repository.RunRepository;
import com.hermes.board.run.service.RunSyncService;
import com.hermes.board.shared.security.SecretCipher;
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
  private final AutomationRepository automationRepository;
  private final HermesConnectorFactory connectorFactory;
  private final SecretCipher secretCipher;
  private final LocalFsHermesReader localFsReader;
  private final ObjectMapper objectMapper;

  public RunController(
    RunRepository runRepository,
    RunEventRepository runEventRepository,
    RunCheckpointRepository runCheckpointRepository,
    RunSyncService runSyncService,
    AutomationRepository automationRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher,
    LocalFsHermesReader localFsReader,
    ObjectMapper objectMapper
  ) {
    this.runRepository = runRepository;
    this.runEventRepository = runEventRepository;
    this.runCheckpointRepository = runCheckpointRepository;
    this.runSyncService = runSyncService;
    this.automationRepository = automationRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
    this.localFsReader = localFsReader;
    this.objectMapper = objectMapper;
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
  public RunDetailResponse getRun(@PathVariable Long runId, @org.springframework.web.bind.annotation.RequestParam(required = false) Boolean refresh) {
    Run run = runRepository.findById(runId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Run not found"));

    boolean alreadyHydrated = !runEventRepository.findAllByRunOrderByCreatedAtAsc(run).isEmpty();
    boolean shouldRefresh = Boolean.TRUE.equals(refresh) || run.getStatus() == com.hermes.board.run.domain.RunStatus.RUNNING;
    if (!alreadyHydrated || shouldRefresh) {
      try {
        runSyncService.hydrateRunDetail(run);
      } catch (RuntimeException ignored) {
        // hydrate is best-effort; existing events still shown
      }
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

    List<RunChildResponse> childRuns = runRepository
      .findAllByParentExternalRunIdOrderByStartedAtAsc(run.getExternalRunId()).stream()
      .map(child -> new RunChildResponse(
        child.getId(),
        child.getExternalRunId(),
        child.getTitle(),
        child.getStatus().name(),
        child.getModel(),
        child.getDurationMs(),
        child.getEstimatedCostUsd(),
        child.getStartedAt()
      ))
      .toList();

    Long parentRunId = null;
    if (run.getParentExternalRunId() != null) {
      parentRunId = runRepository.findFirstByExternalRunId(run.getParentExternalRunId())
        .map(Run::getId)
        .orElse(null);
    }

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
      run.getParentExternalRunId(),
      parentRunId,
      run.getStartedAt(),
      run.getFinishedAt(),
      run.getUpdatedAt() == null ? LocalDateTime.now() : run.getUpdatedAt(),
      timeline,
      logs,
      checkpoints,
      childRuns
    );
  }

  @PostMapping("/{runId}/checkpoints/{checkpointId}/rollback")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public void rollback(@PathVariable Long runId, @PathVariable String checkpointId) {
    runSyncService.rollbackCheckpoint(runId, checkpointId);
  }

  @PostMapping("/{runId}/promote")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public java.util.Map<String, Object> promote(
    @PathVariable Long runId,
    @org.springframework.web.bind.annotation.RequestBody PromoteRunRequest request
  ) {
    Run run = runRepository.findById(runId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Run not found"));
    if (run.getProfile() == null || run.getProfile().getNode() == null) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,
        "Run is not attached to a Hermes node");
    }
    Node node = run.getProfile().getNode();
    String home = nodeFsHome(node);
    String prompt = request.prompt();
    if ((prompt == null || prompt.isBlank()) && home != null) {
      prompt = localFsReader.readFirstUserPrompt(home, run.getExternalRunId()).orElse(null);
    }
    if (prompt == null || prompt.isBlank()) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,
        "Could not derive a prompt for this run; pass one explicitly");
    }
    String schedule = (request.schedule() == null || request.schedule().isBlank()) ? "0 9 * * *" : request.schedule();
    String name = (request.name() == null || request.name().isBlank())
      ? ("promoted-" + run.getExternalRunId().substring(0, Math.min(12, run.getExternalRunId().length())))
      : request.name();
    String deliver = (request.deliver() == null || request.deliver().isBlank()) ? "local" : request.deliver();

    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = new HermesConnector.NodeConnectionSettings(
      node.getId(), node.getBaseUrl(), secretCipher.decrypt(node.getAccessToken()), node.getConnectorConfig()
    );
    HermesConnector.HermesAutomationSnapshot snapshot;
    try {
      snapshot = connector.createAutomation(settings,
        new HermesConnector.AutomationCreateRequest(name, schedule, prompt, deliver, null, null));
    } catch (RuntimeException exception) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_GATEWAY,
        "Hermes refused to create the promoted job: " + exception.getMessage(), exception);
    }

    Automation automation = new Automation();
    automation.setProfile(run.getProfile());
    automation.setExternalJobId(snapshot.externalJobId());
    automation.setName(snapshot.name());
    automation.setSchedule(snapshot.schedule());
    automation.setState(snapshot.state());
    automation.setPrompt(snapshot.prompt() == null ? prompt : snapshot.prompt());
    automation.setDeliver(snapshot.deliver() == null ? deliver : snapshot.deliver());
    automation.setLastRunAt(toLocalDateTime(snapshot.lastRunAt()));
    automation.setNextRunAt(toLocalDateTime(snapshot.nextRunAt()));
    automation.setCreatedAt(LocalDateTime.now());
    automation.setUpdatedAt(LocalDateTime.now());
    Automation saved = automationRepository.save(automation);

    return java.util.Map.of(
      "automationId", saved.getId(),
      "externalJobId", saved.getExternalJobId(),
      "name", saved.getName(),
      "schedule", saved.getSchedule()
    );
  }

  private String nodeFsHome(Node node) {
    String raw = node.getConnectorConfig();
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      JsonNode parsed = objectMapper.readTree(raw);
      JsonNode home = parsed.path("localFsHome");
      return home.isTextual() ? home.asText() : null;
    } catch (Exception exception) {
      return null;
    }
  }

  private LocalDateTime toLocalDateTime(java.time.Instant instant) {
    return instant == null ? null : LocalDateTime.ofInstant(instant, java.time.ZoneOffset.UTC);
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
