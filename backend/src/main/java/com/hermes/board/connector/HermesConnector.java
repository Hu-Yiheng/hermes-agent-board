package com.hermes.board.connector;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface HermesConnector {

  NodeProbeResult ping(NodeConnectionSettings settings);

  List<HermesProfileSnapshot> fetchProfiles(NodeConnectionSettings settings);

  List<HermesRunSnapshot> fetchRuns(NodeConnectionSettings settings, Instant updatedAfter);

  List<HermesMemorySnapshot> fetchMemoryEntries(NodeConnectionSettings settings, String profileKey);

  List<HermesSkillSnapshot> fetchSkills(NodeConnectionSettings settings, String profileKey);

  List<HermesAutomationSnapshot> fetchAutomations(NodeConnectionSettings settings, String profileKey);

  HermesRunDetailSnapshot fetchRunDetail(NodeConnectionSettings settings, String externalRunId);

  List<HermesLogEntry> fetchRunLogs(NodeConnectionSettings settings, String externalRunId);

  List<HermesCheckpointSnapshot> fetchRunCheckpoints(NodeConnectionSettings settings, String externalRunId);

  void rollbackCheckpoint(NodeConnectionSettings settings, String externalRunId, String checkpointId);

  HermesAutomationSnapshot createAutomation(NodeConnectionSettings settings, AutomationCreateRequest request);

  void triggerAutomation(NodeConnectionSettings settings, String externalJobId);

  void pauseAutomation(NodeConnectionSettings settings, String externalJobId);

  void resumeAutomation(NodeConnectionSettings settings, String externalJobId);

  void deleteAutomation(NodeConnectionSettings settings, String externalJobId);

  StartRunResult startRun(NodeConnectionSettings settings, StartRunRequest request);

  record StartRunRequest(
    String input,
    String instructions
  ) {
  }

  record StartRunResult(
    String externalRunId,
    String status
  ) {
  }

  record AutomationCreateRequest(
    String name,
    String schedule,
    String prompt,
    String deliver,
    List<String> skills,
    Integer repeat
  ) {
  }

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
    String blockerReason,
    String sourcePlatform,
    String model,
    String provider,
    Long durationMs,
    Integer toolCallCount,
    Integer childRunCount,
    BigDecimal estimatedCostUsd,
    String failureStage,
    String rootCauseCategory,
    Boolean takeover,
    String parentExternalRunId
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
    Instant updatedAt,
    Integer hitCount,
    BigDecimal usefulnessScore,
    Instant lastHitAt
  ) {
  }

  record HermesSkillSnapshot(
    String externalSkillId,
    String name,
    String category,
    String description,
    String sourceType,
    Boolean enabled,
    Integer version,
    Instant lastUsedAt,
    Integer useCount7d,
    Integer useCount30d,
    BigDecimal successRate30d,
    Integer avgDurationSavedSec,
    BigDecimal avgCostSavedUsd
  ) {
  }

  record HermesAutomationSnapshot(
    String externalJobId,
    String name,
    String schedule,
    String state,
    String prompt,
    String deliver,
    Instant lastRunAt,
    Instant nextRunAt,
    BigDecimal successRate30d,
    Long avgDurationMs,
    BigDecimal avgCostUsd,
    Integer selfContainedScore,
    Integer deliveryHealth,
    Integer overlapRisk
  ) {
  }
}
