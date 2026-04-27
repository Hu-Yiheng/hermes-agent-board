package com.hermes.board.run.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.connector.LocalFsHermesReader;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.Profile;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.run.domain.Run;
import com.hermes.board.run.domain.RunCheckpoint;
import com.hermes.board.run.domain.RunEvent;
import com.hermes.board.run.domain.RunStatus;
import com.hermes.board.run.repository.RunCheckpointRepository;
import com.hermes.board.run.repository.RunEventRepository;
import com.hermes.board.run.repository.RunRepository;
import com.hermes.board.shared.security.SecretCipher;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class RunSyncService {

  private final NodeRepository nodeRepository;
  private final ProfileRepository profileRepository;
  private final RunRepository runRepository;
  private final RunEventRepository runEventRepository;
  private final RunCheckpointRepository runCheckpointRepository;
  private final HermesConnectorFactory connectorFactory;
  private final SecretCipher secretCipher;
  private final LocalFsHermesReader localFsReader;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public RunSyncService(
    NodeRepository nodeRepository,
    ProfileRepository profileRepository,
    RunRepository runRepository,
    RunEventRepository runEventRepository,
    RunCheckpointRepository runCheckpointRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher,
    LocalFsHermesReader localFsReader,
    ObjectMapper objectMapper,
    Clock clock
  ) {
    this.nodeRepository = nodeRepository;
    this.profileRepository = profileRepository;
    this.runRepository = runRepository;
    this.runEventRepository = runEventRepository;
    this.runCheckpointRepository = runCheckpointRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
    this.localFsReader = localFsReader;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  private String localFsHome(Node node) {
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

  @Transactional
  public void syncRunsForNode(Long nodeId) {
    Node node = nodeRepository.findDetailById(nodeId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Node not found"));

    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = new HermesConnector.NodeConnectionSettings(
      node.getId(),
      node.getBaseUrl(),
      secretCipher.decrypt(node.getAccessToken()),
      node.getConnectorConfig()
    );

    Instant updatedAfter = node.getLastSyncedAt() == null ? null : node.getLastSyncedAt().toInstant(ZoneOffset.UTC);
    List<HermesConnector.HermesRunSnapshot> runs = connector.fetchRuns(settings, updatedAfter);
    Instant latestRemoteUpdate = updatedAfter;

    for (HermesConnector.HermesRunSnapshot snapshot : runs) {
      Profile profile = resolveProfile(node, snapshot);
      if (profile == null) {
        continue;
      }

      Run run = runRepository.findByProfileIdAndExternalRunId(profile.getId(), snapshot.externalRunId())
        .or(() -> runRepository.findByExternalRunIdAndProfileNodeId(snapshot.externalRunId(), node.getId()))
        .orElseGet(Run::new);

      run.setProfile(profile);
      run.setExternalRunId(snapshot.externalRunId());
      run.setTitle(snapshot.title());
      run.setStatus(RunStatus.valueOf(snapshot.status()));
      run.setStartedAt(toLocalDateTime(snapshot.startedAt(), LocalDateTime.now(clock)));
      run.setFinishedAt(toLocalDateTime(snapshot.finishedAt(), null));
      run.setUpdatedAt(toLocalDateTime(snapshot.updatedAt(), LocalDateTime.now(clock)));
      run.setBlockerReason(snapshot.blockerReason());
      run.setSourcePlatform(snapshot.sourcePlatform());
      run.setModel(snapshot.model());
      run.setProvider(snapshot.provider());
      run.setDurationMs(snapshot.durationMs() != null ? snapshot.durationMs() : computeDuration(snapshot.startedAt(), snapshot.finishedAt()));
      run.setToolCallCount(snapshot.toolCallCount());
      run.setChildRunCount(snapshot.childRunCount());
      run.setEstimatedCostUsd(snapshot.estimatedCostUsd());
      run.setFailureStage(snapshot.failureStage());
      run.setRootCauseCategory(snapshot.rootCauseCategory());
      if (Boolean.TRUE.equals(snapshot.takeover()) || run.getStatus() == RunStatus.FAILED || run.getStatus() == RunStatus.BLOCKED) {
        run.setNeedsReview(true);
      }
      run.setParentExternalRunId(snapshot.parentExternalRunId());
      runRepository.save(run);

      Instant candidateCursor = latestSnapshotInstant(snapshot);
      if (candidateCursor != null && (latestRemoteUpdate == null || candidateCursor.isAfter(latestRemoteUpdate))) {
        latestRemoteUpdate = candidateCursor;
      }
    }

    if (latestRemoteUpdate != null) {
      node.setLastSyncedAt(LocalDateTime.ofInstant(latestRemoteUpdate, ZoneOffset.UTC));
    }
  }

  @Transactional
  public void hydrateRunDetail(Run run) {
    Node node = run.getProfile().getNode();
    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = new HermesConnector.NodeConnectionSettings(
      node.getId(),
      node.getBaseUrl(),
      secretCipher.decrypt(node.getAccessToken()),
      node.getConnectorConfig()
    );

    String home = localFsHome(node);
    List<HermesConnector.HermesTimelineEvent> timeline;
    List<HermesConnector.HermesLogEntry> logs;
    List<HermesConnector.HermesCheckpointSnapshot> checkpoints;
    String resolvedTitle = run.getTitle();
    String resolvedStatus = run.getStatus().name();

    if (home != null && !home.isBlank()) {
      timeline = localFsReader.readSessionEvents(home, run.getExternalRunId());
      logs = List.of();
      checkpoints = List.of();
    } else {
      try {
        HermesConnector.HermesRunDetailSnapshot detail = connector.fetchRunDetail(settings, run.getExternalRunId());
        timeline = detail.timeline();
        resolvedTitle = detail.title();
        resolvedStatus = detail.status();
      } catch (RuntimeException exception) {
        timeline = List.of();
      }
      try {
        logs = connector.fetchRunLogs(settings, run.getExternalRunId());
      } catch (RuntimeException exception) {
        logs = List.of();
      }
      try {
        checkpoints = connector.fetchRunCheckpoints(settings, run.getExternalRunId());
      } catch (RuntimeException exception) {
        checkpoints = List.of();
      }
    }

    run.setTitle(resolvedTitle);
    run.setStatus(RunStatus.valueOf(resolvedStatus));
    run.setUpdatedAt(LocalDateTime.now(clock));

    runEventRepository.deleteAllByRun(run);
    timeline.forEach(event -> {
      RunEvent timelineEvent = new RunEvent();
      timelineEvent.setRun(run);
      timelineEvent.setEventType("TIMELINE");
      timelineEvent.setEventCategory(event.category());
      timelineEvent.setEventLevel("INFO");
      timelineEvent.setMessage(event.message());
      timelineEvent.setCreatedAt(toLocalDateTime(event.timestamp(), LocalDateTime.now(clock)));
      runEventRepository.save(timelineEvent);
    });

    logs.forEach(log -> {
      RunEvent logEvent = new RunEvent();
      logEvent.setRun(run);
      logEvent.setEventType("LOG");
      logEvent.setEventCategory("LOG");
      logEvent.setEventLevel(log.level());
      logEvent.setMessage(log.message());
      logEvent.setCreatedAt(toLocalDateTime(log.timestamp(), LocalDateTime.now(clock)));
      runEventRepository.save(logEvent);
    });

    runCheckpointRepository.deleteAllByRun(run);
    checkpoints.forEach(checkpoint -> {
      RunCheckpoint runCheckpoint = new RunCheckpoint();
      runCheckpoint.setRun(run);
      runCheckpoint.setExternalCheckpointId(checkpoint.checkpointId());
      runCheckpoint.setCreatedAt(toLocalDateTime(checkpoint.createdAt(), LocalDateTime.now(clock)));
      runCheckpoint.setSummary(checkpoint.summary());
      runCheckpointRepository.save(runCheckpoint);
    });

    run.setHasCheckpoint(!checkpoints.isEmpty());
  }

  @Transactional
  public void rollbackCheckpoint(Long runId, String externalCheckpointId) {
    Run run = runRepository.findById(runId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Run not found"));
    Node node = run.getProfile().getNode();
    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = new HermesConnector.NodeConnectionSettings(
      node.getId(),
      node.getBaseUrl(),
      secretCipher.decrypt(node.getAccessToken()),
      node.getConnectorConfig()
    );
    connector.rollbackCheckpoint(settings, run.getExternalRunId(), externalCheckpointId);
  }

  private Profile resolveProfile(Node node, HermesConnector.HermesRunSnapshot snapshot) {
    if (snapshot.profileKey() != null && !snapshot.profileKey().isBlank()) {
      return profileRepository.findByNodeIdAndProfileKey(node.getId(), snapshot.profileKey()).orElse(null);
    }

    return runRepository.findByExternalRunIdAndProfileNodeId(snapshot.externalRunId(), node.getId())
      .map(Run::getProfile)
      .orElseGet(() -> {
        List<Profile> profiles = profileRepository.findAllByNodeIdOrderByDisplayNameAsc(node.getId());
        return profiles.size() == 1 ? profiles.get(0) : null;
      });
  }

  private Instant latestSnapshotInstant(HermesConnector.HermesRunSnapshot snapshot) {
    return Stream.of(snapshot.updatedAt(), snapshot.finishedAt(), snapshot.startedAt())
      .filter(Objects::nonNull)
      .max(Comparator.naturalOrder())
      .orElse(null);
  }

  private Long computeDuration(Instant startedAt, Instant finishedAt) {
    if (startedAt == null || finishedAt == null) {
      return null;
    }
    long millis = finishedAt.toEpochMilli() - startedAt.toEpochMilli();
    return millis < 0 ? null : millis;
  }

  private LocalDateTime toLocalDateTime(Instant instant, LocalDateTime fallback) {
    return instant == null ? fallback : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
  }
}
