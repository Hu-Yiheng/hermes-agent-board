package com.hermes.board.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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
  private static final List<String> PROFILE_MEMORY_PATHS = List.of(
    "/api/profiles/%s/memory",
    "/profiles/%s/memory",
    "/api/memory?profile=%s",
    "/memory?profile=%s"
  );

  private final RestClient restClient;
  private final ObjectMapper objectMapper;

  public RestClientHermesConnector(RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
    this.restClient = restClientBuilder.build();
    this.objectMapper = objectMapper;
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
    JsonNode array = getFirstArray(settings, configuredPaths(settings, EndpointGroup.PROFILES, PROFILE_PATHS), "profiles", "data", "items");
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
    JsonNode array = getFirstArray(settings, configuredPaths(settings, EndpointGroup.RUNS, RUNS_PATHS), "runs", "sessions", "data", "items");
    List<HermesRunSnapshot> runs = new ArrayList<>();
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
        firstNonBlank(item, "blockerReason", "error", "reason")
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
        firstInstant(item, "updatedAt", "updated_at", "modifiedAt")
      ));
    });
    return memories;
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
        // Memory endpoints are optional on some Hermes deployments.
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
      case PROFILE_MEMORY -> config.profileMemoryPaths();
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

  private static class HermesConnectorException extends RuntimeException {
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
    PROFILE_MEMORY
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  private record ConnectorConfig(
    List<String> statusPaths,
    List<String> profilePaths,
    List<String> runsPaths,
    List<String> runDetailPaths,
    List<String> runLogsPaths,
    List<String> runCheckpointPaths,
    List<String> profileMemoryPaths
  ) {
    static ConnectorConfig empty() {
      return new ConnectorConfig(null, null, null, null, null, null, null);
    }
  }
}
