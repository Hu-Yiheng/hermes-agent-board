package com.hermes.board.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.HexFormat;
import java.net.URLEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class RestClientHermesConnector implements HermesConnector {

  private static final List<String> STATUS_PATHS = List.of("/api/status", "/status", "/api/health", "/health");
  private static final List<String> PROFILE_PATHS = List.of("/api/profiles", "/profiles");
  private static final List<String> RUNS_PATHS = List.of("/api/runs", "/api/sessions", "/runs", "/sessions");
  private static final List<String> RUN_DETAIL_PATHS = List.of("/api/runs/%s", "/api/sessions/%s");
  private static final List<String> RUN_LOGS_PATHS = List.of("/api/runs/%s/logs", "/api/sessions/%s/logs");
  private static final List<String> RUN_CHECKPOINT_PATHS = List.of("/api/runs/%s/checkpoints", "/api/sessions/%s/checkpoints");
  private static final List<String> RUN_ROLLBACK_PATHS = List.of("/api/runs/%s/checkpoints/%s/rollback", "/api/sessions/%s/checkpoints/%s/rollback");
  private static final List<String> PROFILE_MEMORY_PATHS = List.of(
    "/api/profiles/%s/memory",
    "/profiles/%s/memory",
    "/api/memory?profile=%s",
    "/memory?profile=%s"
  );
  private static final List<String> PROFILE_SKILL_PATHS = List.of(
    "/api/profiles/%s/skills",
    "/api/skills?profile=%s",
    "/profiles/%s/skills",
    "/skills?profile=%s"
  );
  private static final List<String> PROFILE_AUTOMATION_PATHS = List.of(
    "/api/jobs",
    "/api/cron/jobs",
    "/api/profiles/%s/cron",
    "/api/cron/jobs?profile=%s",
    "/profiles/%s/cron",
    "/cron/jobs?profile=%s"
  );

  private final RestClient restClient;
  private final ObjectMapper objectMapper;
  private final LocalFsHermesReader localFsReader;

  public RestClientHermesConnector(
    RestClient.Builder restClientBuilder,
    ObjectMapper objectMapper,
    LocalFsHermesReader localFsReader
  ) {
    this.restClient = restClientBuilder.build();
    this.objectMapper = objectMapper;
    this.localFsReader = localFsReader;
  }

  private String localFsHome(NodeConnectionSettings settings) {
    return parseConnectorConfig(settings.connectorConfig()).localFsHome();
  }

  @Override
  public NodeProbeResult ping(NodeConnectionSettings settings) {
    for (String path : configuredPaths(settings, EndpointGroup.STATUS, STATUS_PATHS)) {
      try {
        JsonNode body = get(settings, path);
        String message = firstNonBlank(body, "status", "state", "message");
        return new NodeProbeResult(true, message == null ? "online" : message);
      } catch (HermesConnectorException exception) {
        // Try the next status endpoint before failing.
      }
    }

    try {
      get(settings, "/");
      return new NodeProbeResult(true, "online");
    } catch (HermesConnectorException exception) {
      return new NodeProbeResult(false, exception.getMessage());
    }
  }

  @Override
  public List<HermesProfileSnapshot> fetchProfiles(NodeConnectionSettings settings) {
    JsonNode array = getFirstArrayOrEmpty(settings, configuredPaths(settings, EndpointGroup.PROFILES, PROFILE_PATHS), "profiles", "data", "items");
    List<HermesProfileSnapshot> profiles = new ArrayList<>();
    array.forEach(item -> {
      String profileKey = firstNonBlank(item, "profileKey", "key", "id", "name", "profile");
      if (profileKey == null) {
        return;
      }
      String displayName = firstNonBlank(item, "displayName", "name", "title");
      String status = normalizeProfileStatus(firstNonBlank(item, "status", "state"));
      profiles.add(new HermesProfileSnapshot(profileKey, displayName == null ? profileKey : displayName, status));
    });
    return profiles;
  }

  @Override
  public List<HermesRunSnapshot> fetchRuns(NodeConnectionSettings settings, Instant updatedAfter) {
    JsonNode array = getFirstArrayOrEmpty(settings, configuredPaths(settings, EndpointGroup.RUNS, RUNS_PATHS), "runs", "sessions", "data", "items");
    List<HermesRunSnapshot> runs = new ArrayList<>();
    if (!array.elements().hasNext()) {
      String home = localFsHome(settings);
      if (home != null && !home.isBlank()) {
        List<HermesRunSnapshot> diskRuns = localFsReader.readSessions(home);
        if (updatedAfter == null) {
          return diskRuns;
        }
        List<HermesRunSnapshot> filtered = new ArrayList<>(diskRuns.size());
        for (HermesRunSnapshot snapshot : diskRuns) {
          if (snapshot.updatedAt() == null || !snapshot.updatedAt().isBefore(updatedAfter)) {
            filtered.add(snapshot);
          }
        }
        return filtered;
      }
    }
    array.forEach(item -> {
      String externalRunId = firstNonBlank(item, "id", "runId", "sessionId", "externalId");
      if (externalRunId == null) {
        return;
      }

      Instant updatedAt = firstInstant(item, "updatedAt", "updated_at", "modifiedAt");
      if (updatedAfter != null && updatedAt != null && updatedAt.isBefore(updatedAfter)) {
        return;
      }

      runs.add(new HermesRunSnapshot(
        externalRunId,
        defaultIfBlank(firstNonBlank(item, "title", "name", "summary"), "Run " + externalRunId),
        normalizeRunStatus(firstNonBlank(item, "status", "state")),
        extractProfileKey(item),
        firstInstant(item, "startedAt", "started_at", "createdAt", "created_at"),
        firstInstant(item, "finishedAt", "finished_at", "completedAt", "completed_at", "endedAt", "ended_at"),
        updatedAt,
        firstNonBlank(item, "blockerReason", "error", "reason"),
        firstNonBlank(item, "sourcePlatform", "source", "platform", "channel"),
        firstNonBlank(item, "model"),
        firstNonBlank(item, "provider"),
        firstLong(item, "durationMs", "duration_ms", "elapsedMs"),
        firstInt(item, "toolCallCount", "tool_call_count", "toolCalls"),
        firstInt(item, "childRunCount", "child_run_count", "subRuns"),
        firstDecimal(item, "estimatedCostUsd", "estimated_cost_usd", "costUsd", "cost_usd", "cost"),
        firstNonBlank(item, "failureStage", "failure_stage"),
        firstNonBlank(item, "rootCauseCategory", "root_cause_category", "errorCategory"),
        firstBoolean(item, "humanTakeover", "takeover", "needsHuman"),
        firstNonBlank(item, "parentRunId", "parent_run_id", "parentSessionId", "parent_session_id")
      ));
    });
    return runs;
  }

  @Override
  public List<HermesMemorySnapshot> fetchMemoryEntries(NodeConnectionSettings settings, String profileKey) {
    JsonNode array = getFirstArrayOrEmpty(
      settings,
      format(configuredPaths(settings, EndpointGroup.PROFILE_MEMORY, PROFILE_MEMORY_PATHS), urlEncode(profileKey)),
      "memory", "memories", "data", "items", "entries"
    );
    List<HermesMemorySnapshot> memories = new ArrayList<>();
    if (!array.elements().hasNext()) {
      String home = localFsHome(settings);
      if (home != null && !home.isBlank()) {
        return localFsReader.readMemories(home);
      }
    }
    array.forEach(item -> {
      String content = item.isTextual() ? item.asText() : firstNonBlank(item, "content", "text", "value", "memory", "summary");
      if (content == null || content.isBlank()) {
        return;
      }

      String source = defaultIfBlank(firstNonBlank(item, "source", "origin"), "HERMES");
      memories.add(new HermesMemorySnapshot(
        extractMemorySourceKey(item, content, source),
        content,
        normalizeMemoryStatus(firstNonBlank(item, "status", "state", "type")),
        source,
        firstInstant(item, "createdAt", "created_at", "timestamp"),
        firstInstant(item, "updatedAt", "updated_at", "modifiedAt"),
        firstInt(item, "hitCount30d", "hit_count_30d", "hitCount", "hits"),
        firstDecimal(item, "usefulnessScore", "usefulness_score", "score"),
        firstInstant(item, "lastHitAt", "last_hit_at", "lastUsedAt")
      ));
    });
    return memories;
  }

  @Override
  public List<HermesSkillSnapshot> fetchSkills(NodeConnectionSettings settings, String profileKey) {
    JsonNode array = getFirstArrayOrEmpty(
      settings,
      format(configuredPaths(settings, EndpointGroup.PROFILE_SKILLS, PROFILE_SKILL_PATHS), urlEncode(profileKey)),
      "skills", "data", "items"
    );
    List<HermesSkillSnapshot> skills = new ArrayList<>();
    if (!array.elements().hasNext()) {
      String home = localFsHome(settings);
      if (home != null && !home.isBlank()) {
        return localFsReader.readSkills(home);
      }
    }
    array.forEach(item -> {
      String externalSkillId = firstNonBlank(item, "id", "skillId", "externalSkillId", "name");
      if (externalSkillId == null) {
        return;
      }
      skills.add(new HermesSkillSnapshot(
        externalSkillId,
        defaultIfBlank(firstNonBlank(item, "name", "title"), externalSkillId),
        defaultIfBlank(firstNonBlank(item, "category", "tag"), "general"),
        firstNonBlank(item, "description", "summary"),
        defaultIfBlank(firstNonBlank(item, "sourceType", "source", "origin"), "bundled"),
        firstBoolean(item, "enabled", "active"),
        firstInt(item, "version", "rev"),
        firstInstant(item, "lastUsedAt", "last_used_at", "lastUsed"),
        firstInt(item, "useCount7d", "use_count_7d", "uses7d"),
        firstInt(item, "useCount30d", "use_count_30d", "uses30d"),
        firstDecimal(item, "successRate30d", "success_rate_30d", "successRate"),
        firstInt(item, "avgDurationSavedSec", "avg_duration_saved_sec"),
        firstDecimal(item, "avgCostSavedUsd", "avg_cost_saved_usd")
      ));
    });
    return skills;
  }

  @Override
  public List<HermesAutomationSnapshot> fetchAutomations(NodeConnectionSettings settings, String profileKey) {
    JsonNode array = getFirstArrayOrEmpty(
      settings,
      format(configuredPaths(settings, EndpointGroup.PROFILE_AUTOMATIONS, PROFILE_AUTOMATION_PATHS), urlEncode(profileKey)),
      "jobs", "automations", "cron", "data", "items"
    );
    List<HermesAutomationSnapshot> automations = new ArrayList<>();
    array.forEach(item -> {
      String externalJobId = firstNonBlank(item, "id", "jobId", "cronId");
      if (externalJobId == null) {
        return;
      }
      automations.add(new HermesAutomationSnapshot(
        externalJobId,
        defaultIfBlank(firstNonBlank(item, "name", "title"), externalJobId),
        defaultIfBlank(firstSchedule(item), "*/30 * * * *"),
        normalizeAutomationState(firstAutomationState(item)),
        firstNonBlank(item, "prompt", "command", "instruction"),
        firstNonBlank(item, "deliver", "delivery", "channel"),
        firstInstant(item, "lastRunAt", "last_run_at", "lastRun"),
        firstInstant(item, "nextRunAt", "next_run_at", "nextRun"),
        firstDecimal(item, "successRate30d", "success_rate_30d", "successRate"),
        firstLong(item, "avgDurationMs", "avg_duration_ms"),
        firstDecimal(item, "avgCostUsd", "avg_cost_usd"),
        firstInt(item, "selfContainedScore", "self_contained_score"),
        firstInt(item, "deliveryHealth", "delivery_health"),
        firstInt(item, "overlapRisk", "overlap_risk")
      ));
    });
    return automations;
  }

  @Override
  public HermesRunDetailSnapshot fetchRunDetail(NodeConnectionSettings settings, String externalRunId) {
    JsonNode body = getFirstObject(settings, format(configuredPaths(settings, EndpointGroup.RUN_DETAIL, RUN_DETAIL_PATHS), externalRunId));
    List<HermesTimelineEvent> timeline = parseTimeline(body.path("timeline"));
    return new HermesRunDetailSnapshot(
      defaultIfBlank(firstNonBlank(body, "id", "runId", "sessionId"), externalRunId),
      defaultIfBlank(firstNonBlank(body, "title", "name", "summary"), "Run " + externalRunId),
      normalizeRunStatus(firstNonBlank(body, "status", "state")),
      timeline
    );
  }

  @Override
  public List<HermesLogEntry> fetchRunLogs(NodeConnectionSettings settings, String externalRunId) {
    JsonNode array = getFirstArray(settings, format(configuredPaths(settings, EndpointGroup.RUN_LOGS, RUN_LOGS_PATHS), externalRunId), "logs", "data", "items");
    List<HermesLogEntry> logs = new ArrayList<>();
    array.forEach(item -> logs.add(new HermesLogEntry(
      firstInstant(item, "timestamp", "createdAt", "time"),
      defaultIfBlank(firstNonBlank(item, "level", "severity"), "INFO"),
      item.isTextual() ? item.asText() : defaultIfBlank(firstNonBlank(item, "message", "text", "content"), item.toString())
    )));
    return logs;
  }

  @Override
  public List<HermesCheckpointSnapshot> fetchRunCheckpoints(NodeConnectionSettings settings, String externalRunId) {
    JsonNode array = getFirstArray(
      settings,
      format(configuredPaths(settings, EndpointGroup.RUN_CHECKPOINTS, RUN_CHECKPOINT_PATHS), externalRunId),
      "checkpoints", "data", "items"
    );
    List<HermesCheckpointSnapshot> checkpoints = new ArrayList<>();
    array.forEach(item -> checkpoints.add(new HermesCheckpointSnapshot(
      defaultIfBlank(firstNonBlank(item, "id", "checkpointId", "name"), "checkpoint"),
      firstInstant(item, "createdAt", "created_at", "timestamp"),
      defaultIfBlank(firstNonBlank(item, "summary", "message", "description"), "checkpoint")
    )));
    return checkpoints;
  }

  @Override
  public void rollbackCheckpoint(NodeConnectionSettings settings, String externalRunId, String checkpointId) {
    HermesConnectorException lastException = null;
    for (String template : configuredPaths(settings, EndpointGroup.RUN_ROLLBACK, RUN_ROLLBACK_PATHS)) {
      try {
        post(settings, template.formatted(externalRunId, urlEncode(checkpointId)));
        return;
      } catch (HermesConnectorException exception) {
        lastException = exception;
      }
    }
    if (lastException != null) {
      throw lastException;
    }
  }

  @Override
  public HermesAutomationSnapshot createAutomation(NodeConnectionSettings settings, AutomationCreateRequest request) {
    java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
    body.put("name", request.name());
    body.put("schedule", request.schedule());
    body.put("prompt", request.prompt() == null ? "" : request.prompt());
    body.put("deliver", request.deliver() == null ? "local" : request.deliver());
    if (request.skills() != null && !request.skills().isEmpty()) {
      body.put("skills", request.skills());
    }
    if (request.repeat() != null) {
      body.put("repeat", request.repeat());
    }
    JsonNode response = postJson(settings, "/api/jobs", body);
    JsonNode job = response.has("job") ? response.path("job") : response;
    String externalJobId = firstNonBlank(job, "id", "jobId", "cronId");
    if (externalJobId == null) {
      throw new HermesConnectorException("Hermes accepted the job but did not return an id");
    }
    return new HermesAutomationSnapshot(
      externalJobId,
      defaultIfBlank(firstNonBlank(job, "name", "title"), externalJobId),
      defaultIfBlank(firstScheduleString(job), request.schedule()),
      normalizeAutomationState(firstAutomationStateValue(job)),
      firstNonBlank(job, "prompt", "command", "instruction"),
      firstNonBlank(job, "deliver", "delivery", "channel"),
      firstInstant(job, "lastRunAt", "last_run_at", "lastRun"),
      firstInstant(job, "nextRunAt", "next_run_at", "nextRun"),
      firstDecimal(job, "successRate30d", "success_rate_30d", "successRate"),
      firstLong(job, "avgDurationMs", "avg_duration_ms"),
      firstDecimal(job, "avgCostUsd", "avg_cost_usd"),
      firstInt(job, "selfContainedScore", "self_contained_score"),
      firstInt(job, "deliveryHealth", "delivery_health"),
      firstInt(job, "overlapRisk", "overlap_risk")
    );
  }

  @Override
  public void triggerAutomation(NodeConnectionSettings settings, String externalJobId) {
    post(settings, "/api/jobs/" + urlEncode(externalJobId) + "/run");
  }

  @Override
  public void pauseAutomation(NodeConnectionSettings settings, String externalJobId) {
    post(settings, "/api/jobs/" + urlEncode(externalJobId) + "/pause");
  }

  @Override
  public void resumeAutomation(NodeConnectionSettings settings, String externalJobId) {
    post(settings, "/api/jobs/" + urlEncode(externalJobId) + "/resume");
  }

  @Override
  public void deleteAutomation(NodeConnectionSettings settings, String externalJobId) {
    delete(settings, "/api/jobs/" + urlEncode(externalJobId));
  }

  @Override
  public StartRunResult startRun(NodeConnectionSettings settings, StartRunRequest request) {
    java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
    body.put("input", request.input());
    if (request.instructions() != null && !request.instructions().isBlank()) {
      body.put("instructions", request.instructions());
    }
    JsonNode response = postJson(settings, "/v1/runs", body);
    String runId = firstNonBlank(response, "run_id", "runId", "id");
    if (runId == null) {
      throw new HermesConnectorException("Hermes accepted the run but did not return a run_id");
    }
    return new StartRunResult(runId, defaultIfBlank(firstNonBlank(response, "status"), "started"));
  }

  private String firstScheduleString(JsonNode item) {
    String direct = firstNonBlank(item, "schedule_display", "scheduleDisplay", "cron");
    if (direct != null) {
      return direct;
    }
    JsonNode schedule = item.path("schedule");
    if (!schedule.isMissingNode() && !schedule.isNull()) {
      if (schedule.isTextual()) {
        return schedule.asText();
      }
      return firstNonBlank(schedule, "expr", "expression", "display", "cron");
    }
    return null;
  }

  private String firstAutomationStateValue(JsonNode item) {
    return firstAutomationState(item);
  }

  private JsonNode getFirstArray(NodeConnectionSettings settings, List<String> paths, String... nestedKeys) {
    HermesConnectorException lastException = null;
    for (String path : paths) {
      try {
        JsonNode response = get(settings, path);
        return extractArray(response, nestedKeys);
      } catch (HermesConnectorException exception) {
        lastException = exception;
      }
    }
    throw lastException == null ? new HermesConnectorException("No Hermes endpoint available") : lastException;
  }

  private JsonNode getFirstObject(NodeConnectionSettings settings, List<String> paths) {
    HermesConnectorException lastException = null;
    for (String path : paths) {
      try {
        return get(settings, path);
      } catch (HermesConnectorException exception) {
        lastException = exception;
      }
    }
    throw lastException == null ? new HermesConnectorException("No Hermes endpoint available") : lastException;
  }

  private JsonNode getFirstArrayOrEmpty(NodeConnectionSettings settings, List<String> paths, String... nestedKeys) {
    for (String path : paths) {
      try {
        JsonNode response = get(settings, path);
        return extractArray(response, nestedKeys);
      } catch (HermesConnectorException exception) {
        // Optional endpoints, fall through.
      }
    }
    return objectMapper.createArrayNode();
  }

  private JsonNode get(NodeConnectionSettings settings, String path) {
    try {
      String body = restClient.get()
        .uri(resolveUrl(settings.baseUrl(), path))
        .headers(headers -> {
          if (settings.accessToken() != null && !settings.accessToken().isBlank()) {
            headers.setBearerAuth(settings.accessToken());
            headers.set("X-API-Key", settings.accessToken());
          }
        })
        .retrieve()
        .body(String.class);

      if (body == null || body.isBlank()) {
        return objectMapper.createObjectNode();
      }
      return objectMapper.readTree(body);
    } catch (RestClientResponseException | ResourceAccessException exception) {
      throw new HermesConnectorException(exception.getMessage(), exception);
    } catch (Exception exception) {
      throw new HermesConnectorException("Failed to parse Hermes response", exception);
    }
  }

  private void post(NodeConnectionSettings settings, String path) {
    try {
      restClient.post()
        .uri(resolveUrl(settings.baseUrl(), path))
        .headers(headers -> {
          if (settings.accessToken() != null && !settings.accessToken().isBlank()) {
            headers.setBearerAuth(settings.accessToken());
            headers.set("X-API-Key", settings.accessToken());
          }
        })
        .retrieve()
        .toBodilessEntity();
    } catch (RestClientResponseException | ResourceAccessException exception) {
      throw new HermesConnectorException(exception.getMessage(), exception);
    } catch (Exception exception) {
      throw new HermesConnectorException("Failed to call Hermes", exception);
    }
  }

  private JsonNode postJson(NodeConnectionSettings settings, String path, Object payload) {
    try {
      String body = restClient.post()
        .uri(resolveUrl(settings.baseUrl(), path))
        .headers(headers -> {
          headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
          if (settings.accessToken() != null && !settings.accessToken().isBlank()) {
            headers.setBearerAuth(settings.accessToken());
            headers.set("X-API-Key", settings.accessToken());
          }
        })
        .body(payload)
        .retrieve()
        .body(String.class);
      if (body == null || body.isBlank()) {
        return objectMapper.createObjectNode();
      }
      return objectMapper.readTree(body);
    } catch (RestClientResponseException | ResourceAccessException exception) {
      throw new HermesConnectorException(exception.getMessage(), exception);
    } catch (Exception exception) {
      throw new HermesConnectorException("Failed to call Hermes", exception);
    }
  }

  private void delete(NodeConnectionSettings settings, String path) {
    try {
      restClient.delete()
        .uri(resolveUrl(settings.baseUrl(), path))
        .headers(headers -> {
          if (settings.accessToken() != null && !settings.accessToken().isBlank()) {
            headers.setBearerAuth(settings.accessToken());
            headers.set("X-API-Key", settings.accessToken());
          }
        })
        .retrieve()
        .toBodilessEntity();
    } catch (RestClientResponseException | ResourceAccessException exception) {
      throw new HermesConnectorException(exception.getMessage(), exception);
    } catch (Exception exception) {
      throw new HermesConnectorException("Failed to call Hermes", exception);
    }
  }

  private JsonNode extractArray(JsonNode response, String... nestedKeys) {
    if (response.isArray()) {
      return response;
    }
    for (String key : nestedKeys) {
      JsonNode nested = response.path(key);
      if (nested.isArray()) {
        return nested;
      }
    }
    return objectMapper.createArrayNode();
  }

  private List<String> format(List<String> templates, String externalRunId) {
    List<String> paths = new ArrayList<>(templates.size());
    templates.forEach(template -> paths.add(template.formatted(externalRunId)));
    return paths;
  }

  private List<String> configuredPaths(NodeConnectionSettings settings, EndpointGroup group, List<String> defaults) {
    ConnectorConfig config = parseConnectorConfig(settings.connectorConfig());
    List<String> overrides = switch (group) {
      case STATUS -> config.statusPaths();
      case PROFILES -> config.profilePaths();
      case RUNS -> config.runsPaths();
      case RUN_DETAIL -> config.runDetailPaths();
      case RUN_LOGS -> config.runLogsPaths();
      case RUN_CHECKPOINTS -> config.runCheckpointPaths();
      case RUN_ROLLBACK -> config.runRollbackPaths();
      case PROFILE_MEMORY -> config.profileMemoryPaths();
      case PROFILE_SKILLS -> config.profileSkillPaths();
      case PROFILE_AUTOMATIONS -> config.profileAutomationPaths();
    };
    return overrides == null || overrides.isEmpty() ? defaults : overrides;
  }

  private String resolveUrl(String baseUrl, String path) {
    String normalizedBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    return normalizedBaseUrl + path;
  }

  private ConnectorConfig parseConnectorConfig(String rawConfig) {
    if (rawConfig == null || rawConfig.isBlank()) {
      return ConnectorConfig.empty();
    }
    try {
      return objectMapper.readValue(rawConfig, ConnectorConfig.class);
    } catch (Exception exception) {
      throw new HermesConnectorException("Invalid connector config", exception);
    }
  }

  private String firstNonBlank(JsonNode node, String... fields) {
    if (node == null || node.isMissingNode() || node.isNull()) {
      return null;
    }

    if (node.isTextual()) {
      return node.asText();
    }

    for (String field : fields) {
      JsonNode value = node.path(field);
      if (!value.isMissingNode() && !value.isNull()) {
        String text = value.asText();
        if (!text.isBlank() && !"null".equalsIgnoreCase(text)) {
          return text;
        }
      }
    }
    return null;
  }

  private Instant firstInstant(JsonNode node, String... fields) {
    for (String field : fields) {
      String value = firstNonBlank(node, field);
      if (value == null) {
        continue;
      }

      try {
        return Instant.parse(value);
      } catch (DateTimeParseException ignored) {
        try {
          return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ignoredAgain) {
          // Keep trying.
        }
      }
    }
    return null;
  }

  private Long firstLong(JsonNode node, String... fields) {
    if (node == null) {
      return null;
    }
    for (String field : fields) {
      JsonNode value = node.path(field);
      if (value.isNumber()) {
        return value.asLong();
      }
      String text = firstNonBlank(node, field);
      if (text != null) {
        try {
          return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
          // Keep trying.
        }
      }
    }
    return null;
  }

  private Integer firstInt(JsonNode node, String... fields) {
    Long value = firstLong(node, fields);
    return value == null ? null : value.intValue();
  }

  private BigDecimal firstDecimal(JsonNode node, String... fields) {
    if (node == null) {
      return null;
    }
    for (String field : fields) {
      JsonNode value = node.path(field);
      if (value.isNumber()) {
        return value.decimalValue();
      }
      String text = firstNonBlank(node, field);
      if (text != null) {
        try {
          return new BigDecimal(text);
        } catch (NumberFormatException ignored) {
          // Keep trying.
        }
      }
    }
    return null;
  }

  private Boolean firstBoolean(JsonNode node, String... fields) {
    if (node == null) {
      return null;
    }
    for (String field : fields) {
      JsonNode value = node.path(field);
      if (value.isBoolean()) {
        return value.asBoolean();
      }
      String text = firstNonBlank(node, field);
      if (text != null) {
        if ("true".equalsIgnoreCase(text) || "yes".equalsIgnoreCase(text)) {
          return true;
        }
        if ("false".equalsIgnoreCase(text) || "no".equalsIgnoreCase(text)) {
          return false;
        }
      }
    }
    return null;
  }

  private String extractProfileKey(JsonNode item) {
    String direct = firstNonBlank(item, "profileKey", "profile_key", "profileId", "profile_id");
    if (direct != null) {
      return direct;
    }

    JsonNode profileNode = item.path("profile");
    if (!profileNode.isMissingNode() && !profileNode.isNull()) {
      if (profileNode.isTextual()) {
        String text = profileNode.asText();
        if (!text.isBlank()) {
          return text;
        }
      }
      return firstNonBlank(profileNode, "key", "id", "profileKey", "profile_key", "name");
    }

    return null;
  }

  private String extractMemorySourceKey(JsonNode item, String content, String source) {
    String direct = firstNonBlank(item, "id", "memoryId", "entryId", "key", "memoryKey");
    if (direct != null) {
      return direct;
    }
    return hash(source + "::" + content);
  }

  private List<HermesTimelineEvent> parseTimeline(JsonNode timelineNode) {
    List<HermesTimelineEvent> events = new ArrayList<>();
    if (timelineNode == null || !timelineNode.isArray()) {
      return events;
    }

    Iterator<JsonNode> iterator = timelineNode.elements();
    while (iterator.hasNext()) {
      JsonNode item = iterator.next();
      events.add(new HermesTimelineEvent(
        firstInstant(item, "timestamp", "createdAt", "time"),
        defaultIfBlank(firstNonBlank(item, "category", "type", "eventType"), "timeline"),
        item.isTextual() ? item.asText() : defaultIfBlank(firstNonBlank(item, "message", "text", "content"), item.toString())
      ));
    }
    return events;
  }

  private String firstSchedule(JsonNode item) {
    String direct = firstNonBlank(item, "schedule_display", "scheduleDisplay", "cron");
    if (direct != null) {
      return direct;
    }
    JsonNode schedule = item.path("schedule");
    if (!schedule.isMissingNode() && !schedule.isNull()) {
      if (schedule.isTextual()) {
        return schedule.asText();
      }
      return firstNonBlank(schedule, "expr", "expression", "display", "cron");
    }
    return null;
  }

  private String firstAutomationState(JsonNode item) {
    String state = firstNonBlank(item, "state", "status");
    Boolean enabled = firstBoolean(item, "enabled", "active");
    if (Boolean.FALSE.equals(enabled)) {
      return "PAUSED";
    }
    if (item.path("paused_at").isTextual() && !item.path("paused_at").asText().isBlank()) {
      return "PAUSED";
    }
    if (state != null) {
      return state;
    }
    return Boolean.TRUE.equals(enabled) ? "ACTIVE" : "ACTIVE";
  }

  private String normalizeRunStatus(String value) {
    if (value == null) {
      return "RUNNING";
    }
    String normalized = value.trim().toUpperCase();
    return switch (normalized) {
      case "SUCCESS", "SUCCEEDED", "COMPLETED", "DONE" -> "SUCCEEDED";
      case "FAILED", "ERROR" -> "FAILED";
      case "BLOCKED", "PAUSED" -> "BLOCKED";
      default -> "RUNNING";
    };
  }

  private String normalizeProfileStatus(String value) {
    if (value == null) {
      return "READY";
    }
    return switch (value.trim().toUpperCase()) {
      case "DISABLED", "OFFLINE", "INACTIVE" -> "DISABLED";
      default -> "READY";
    };
  }

  private String normalizeMemoryStatus(String value) {
    if (value == null) {
      return "ACTIVE";
    }
    return switch (value.trim().toUpperCase()) {
      case "CONFLICT", "WARNING" -> "CONFLICT";
      case "ARCHIVED", "DISMISSED" -> "ARCHIVED";
      default -> "ACTIVE";
    };
  }

  private String normalizeAutomationState(String value) {
    if (value == null) {
      return "ACTIVE";
    }
    return switch (value.trim().toUpperCase()) {
      case "PAUSED", "DISABLED" -> "PAUSED";
      case "BLOCKED", "ERROR", "FAILED" -> "BLOCKED";
      default -> "ACTIVE";
    };
  }

  private String defaultIfBlank(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value;
  }

  private String urlEncode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private String hash(String value) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest, 0, 12);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 unavailable", exception);
    }
  }

  static class HermesConnectorException extends RuntimeException {
    HermesConnectorException(String message) {
      super(message);
    }

    HermesConnectorException(String message, Throwable cause) {
      super(message, cause);
    }
  }

  private enum EndpointGroup {
    STATUS,
    PROFILES,
    RUNS,
    RUN_DETAIL,
    RUN_LOGS,
    RUN_CHECKPOINTS,
    RUN_ROLLBACK,
    PROFILE_MEMORY,
    PROFILE_SKILLS,
    PROFILE_AUTOMATIONS
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ConnectorConfig(
    List<String> statusPaths,
    List<String> profilePaths,
    List<String> runsPaths,
    List<String> runDetailPaths,
    List<String> runLogsPaths,
    List<String> runCheckpointPaths,
    List<String> runRollbackPaths,
    List<String> profileMemoryPaths,
    List<String> profileSkillPaths,
    List<String> profileAutomationPaths,
    String localFsHome
  ) {
    static ConnectorConfig empty() {
      return new ConnectorConfig(null, null, null, null, null, null, null, null, null, null, null);
    }
  }
}
