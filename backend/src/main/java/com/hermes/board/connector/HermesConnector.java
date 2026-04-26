package com.hermes.board.connector;

import java.time.Instant;
import java.util.List;

public interface HermesConnector {

  NodeProbeResult ping(NodeConnectionSettings settings);

  List<HermesProfileSnapshot> fetchProfiles(NodeConnectionSettings settings);

  List<HermesRunSnapshot> fetchRuns(NodeConnectionSettings settings, Instant updatedAfter);

  List<HermesMemorySnapshot> fetchMemoryEntries(NodeConnectionSettings settings, String profileKey);

  HermesRunDetailSnapshot fetchRunDetail(NodeConnectionSettings settings, String externalRunId);

  List<HermesLogEntry> fetchRunLogs(NodeConnectionSettings settings, String externalRunId);

  List<HermesCheckpointSnapshot> fetchRunCheckpoints(NodeConnectionSettings settings, String externalRunId);

  record NodeConnectionSettings(
    Long nodeId,
    String baseUrl,
    String accessToken,
    String connectorConfig
  ) {
  }

  record NodeProbeResult(
    boolean online,
    String message
  ) {
  }

  record HermesProfileSnapshot(
    String profileKey,
    String displayName,
    String status
  ) {
  }

  record HermesRunSnapshot(
    String externalRunId,
    String title,
    String status,
    String profileKey,
    Instant startedAt,
    Instant finishedAt,
    Instant updatedAt,
    String blockerReason
  ) {
  }

  record HermesRunDetailSnapshot(
    String externalRunId,
    String title,
    String status,
    List<HermesTimelineEvent> timeline
  ) {
  }

  record HermesTimelineEvent(
    Instant timestamp,
    String category,
    String message
  ) {
  }

  record HermesLogEntry(
    Instant timestamp,
    String level,
    String message
  ) {
  }

  record HermesCheckpointSnapshot(
    String checkpointId,
    Instant createdAt,
    String summary
  ) {
  }

  record HermesMemorySnapshot(
    String sourceKey,
    String content,
    String status,
    String source,
    Instant createdAt,
    Instant updatedAt
  ) {
  }
}
