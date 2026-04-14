package com.hermes.board.run.service;

import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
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
import java.util.List;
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
  private final Clock clock;

  public RunSyncService(
    NodeRepository nodeRepository,
    ProfileRepository profileRepository,
    RunRepository runRepository,
    RunEventRepository runEventRepository,
    RunCheckpointRepository runCheckpointRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher,
    Clock clock
  ) {
    this.nodeRepository = nodeRepository;
    this.profileRepository = profileRepository;
    this.runRepository = runRepository;
    this.runEventRepository = runEventRepository;
    this.runCheckpointRepository = runCheckpointRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
    this.clock = clock;
  }

  @Transactional
  public void syncRunsForNode(Long nodeId) {
    Node node = nodeRepository.findDetailById(nodeId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Node not found"));

    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = new HermesConnector.NodeConnectionSettings(
      node.getId(),
      node.getBaseUrl(),
      secretCipher.decrypt(node.getAccessToken())
    );

    boolean hasExistingRuns = runRepository.count() > 0;
    Instant updatedAfter = (!hasExistingRuns || node.getLastSyncedAt() == null)
      ? null
      : node.getLastSyncedAt().toInstant(ZoneOffset.UTC);
    List<HermesConnector.HermesRunSnapshot> runs = connector.fetchRuns(settings, updatedAfter);

    for (HermesConnector.HermesRunSnapshot snapshot : runs) {
      Profile profile = pickProfile(node);
      if (profile == null) {
        continue;
      }

      Run run = runRepository.findByProfileIdAndExternalRunId(profile.getId(), snapshot.externalRunId())
        .orElseGet(() -> {
          Run created = new Run();
          created.setProfile(profile);
          created.setExternalRunId(snapshot.externalRunId());
          return created;
        });

      run.setTitle(snapshot.title());
      run.setStatus(RunStatus.valueOf(snapshot.status()));
      run.setStartedAt(toLocalDateTime(snapshot.startedAt(), LocalDateTime.now(clock)));
      run.setFinishedAt(toLocalDateTime(snapshot.finishedAt(), null));
      run.setUpdatedAt(toLocalDateTime(snapshot.updatedAt(), LocalDateTime.now(clock)));
      run.setBlockerReason(snapshot.blockerReason());
      runRepository.save(run);
    }

    node.setLastSyncedAt(LocalDateTime.now(clock));
  }

  @Transactional
  public void hydrateRunDetail(Run run) {
    Node node = run.getProfile().getNode();
    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = new HermesConnector.NodeConnectionSettings(
      node.getId(),
      node.getBaseUrl(),
      secretCipher.decrypt(node.getAccessToken())
    );

    HermesConnector.HermesRunDetailSnapshot detail = connector.fetchRunDetail(settings, run.getExternalRunId());
    List<HermesConnector.HermesLogEntry> logs = connector.fetchRunLogs(settings, run.getExternalRunId());
    List<HermesConnector.HermesCheckpointSnapshot> checkpoints = connector.fetchRunCheckpoints(settings, run.getExternalRunId());

    run.setTitle(detail.title());
    run.setStatus(RunStatus.valueOf(detail.status()));
    run.setUpdatedAt(LocalDateTime.now(clock));

    runEventRepository.deleteAllByRun(run);
    detail.timeline().forEach(event -> {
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
  }

  private Profile pickProfile(Node node) {
    return profileRepository.findAllByNodeIdOrderByDisplayNameAsc(node.getId())
      .stream()
      .findFirst()
      .orElse(null);
  }

  private LocalDateTime toLocalDateTime(Instant instant, LocalDateTime fallback) {
    return instant == null ? fallback : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
  }
}
