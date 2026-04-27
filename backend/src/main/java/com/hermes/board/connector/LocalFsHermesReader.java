package com.hermes.board.connector;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Reads runs/memory/skills directly from a Hermes home directory on disk.
 * Hermes 0.8.x ships state.db (sessions/messages tables) plus markdown
 * memories/skills, and there is no list HTTP endpoint for any of them. This
 * reader fills that gap whenever the connector_config carries a localFsHome.
 */
@Component
public class LocalFsHermesReader {

  private static final Logger log = LoggerFactory.getLogger(LocalFsHermesReader.class);
  private static final Pattern FRONTMATTER = Pattern.compile("(?s)^---\\s*\\n(.*?)\\n---\\s*\\n");
  private static final Pattern YAML_LINE = Pattern.compile("^([A-Za-z0-9_]+):\\s*(.*)$");

  public List<HermesConnector.HermesRunSnapshot> readSessions(String home) {
    Path stateDb = Path.of(home, "state.db");
    if (!Files.exists(stateDb)) {
      return List.of();
    }
    String url = "jdbc:sqlite:" + stateDb.toAbsolutePath();

    java.util.Map<String, Integer> childCounts = new java.util.HashMap<>();
    try (Connection connection = DriverManager.getConnection(url);
         PreparedStatement countStmt = connection.prepareStatement(
           "select parent_session_id, count(*) c from sessions where parent_session_id is not null group by parent_session_id");
         ResultSet rs = countStmt.executeQuery()) {
      while (rs.next()) {
        childCounts.put(rs.getString(1), rs.getInt(2));
      }
    } catch (SQLException exception) {
      log.warn("Failed counting child sessions in {}: {}", stateDb, exception.getMessage());
    }

    String sql = "select id, source, model, billing_provider, parent_session_id, started_at, ended_at, "
      + "end_reason, message_count, tool_call_count, input_tokens, output_tokens, "
      + "estimated_cost_usd, actual_cost_usd, title from sessions order by started_at desc";

    List<HermesConnector.HermesRunSnapshot> snapshots = new ArrayList<>();
    try (Connection connection = DriverManager.getConnection(url);
         PreparedStatement statement = connection.prepareStatement(sql);
         ResultSet rs = statement.executeQuery()) {
      while (rs.next()) {
        Instant startedAt = epochInstant(rs.getDouble("started_at"));
        double endedAtRaw = rs.getDouble("ended_at");
        Instant finishedAt = rs.wasNull() ? null : epochInstant(endedAtRaw);
        String endReason = rs.getString("end_reason");
        String status = mapEndReasonToStatus(endReason, finishedAt);
        long durationMs = (finishedAt != null && startedAt != null)
          ? Math.max(0L, finishedAt.toEpochMilli() - startedAt.toEpochMilli())
          : 0L;
        BigDecimal cost = readCost(rs);
        Integer toolCalls = readNullableInt(rs, "tool_call_count");
        String sessionId = rs.getString("id");
        Integer childCount = childCounts.get(sessionId);
        String parentId = rs.getString("parent_session_id");
        String title = rs.getString("title");
        if (title == null || title.isBlank()) {
          title = endReason == null ? sessionId : endReason + " · " + sessionId;
        }
        snapshots.add(new HermesConnector.HermesRunSnapshot(
          sessionId,
          title,
          status,
          null,
          startedAt,
          finishedAt,
          finishedAt == null ? startedAt : finishedAt,
          "FAILED".equals(status) ? endReason : null,
          rs.getString("source"),
          rs.getString("model"),
          rs.getString("billing_provider"),
          durationMs == 0 ? null : durationMs,
          toolCalls,
          childCount,
          cost,
          null,
          null,
          parentId != null ? Boolean.TRUE : null,
          parentId
        ));
      }
    } catch (SQLException exception) {
      log.warn("Failed reading hermes state.db at {}: {}", stateDb, exception.getMessage());
    }
    return snapshots;
  }

  public java.util.List<ToolStat> aggregateToolStats(String home) {
    Path stateDb = Path.of(home, "state.db");
    if (!Files.exists(stateDb)) {
      return java.util.List.of();
    }
    String url = "jdbc:sqlite:" + stateDb.toAbsolutePath();
    java.util.Map<String, String> nameByCallId = new java.util.HashMap<>();
    java.util.Map<String, Long> startByCallId = new java.util.HashMap<>();
    java.util.Map<String, Stat> aggregate = new java.util.LinkedHashMap<>();

    try (Connection connection = DriverManager.getConnection(url);
         PreparedStatement statement = connection.prepareStatement(
           "select role, tool_calls, tool_call_id, content, timestamp from messages "
             + "where (role = 'assistant' and tool_calls is not null) or role = 'tool' "
             + "order by session_id, timestamp asc, id asc");
         ResultSet rs = statement.executeQuery()) {
      while (rs.next()) {
        String role = rs.getString("role");
        if ("assistant".equals(role)) {
          String toolCalls = rs.getString("tool_calls");
          long ts = (long) (rs.getDouble("timestamp") * 1000);
          if (toolCalls == null || toolCalls.isBlank()) {
            continue;
          }
          java.util.regex.Matcher matcher = TOOL_CALL_DETAIL.matcher(toolCalls);
          while (matcher.find()) {
            String callId = matcher.group(1);
            String name = matcher.group(2);
            nameByCallId.put(callId, name);
            startByCallId.put(callId, ts);
          }
        } else if ("tool".equals(role)) {
          String callId = rs.getString("tool_call_id");
          if (callId == null) {
            continue;
          }
          String name = nameByCallId.get(callId);
          if (name == null) {
            continue;
          }
          String content = rs.getString("content");
          long ts = (long) (rs.getDouble("timestamp") * 1000);
          Long start = startByCallId.get(callId);
          long durationMs = (start != null) ? Math.max(0L, ts - start) : 0L;
          boolean failed = isFailureResult(content);
          Stat s = aggregate.computeIfAbsent(name, k -> new Stat());
          s.total += 1;
          if (failed) {
            s.failures += 1;
            if (s.errorSamples.size() < 3 && content != null) {
              s.errorSamples.add(content.length() > 200 ? content.substring(0, 200) + "…" : content);
            }
          }
          s.totalDurationMs += durationMs;
        }
      }
    } catch (SQLException exception) {
      log.warn("Failed aggregating tool stats from {}: {}", stateDb, exception.getMessage());
    }

    java.util.List<ToolStat> output = new java.util.ArrayList<>(aggregate.size());
    for (java.util.Map.Entry<String, Stat> entry : aggregate.entrySet()) {
      Stat s = entry.getValue();
      long avgMs = s.total == 0 ? 0L : s.totalDurationMs / s.total;
      double successRate = s.total == 0 ? 0.0 : (s.total - s.failures) * 100.0 / s.total;
      output.add(new ToolStat(entry.getKey(), s.total, s.failures, successRate, avgMs, java.util.List.copyOf(s.errorSamples)));
    }
    output.sort((a, b) -> Integer.compare(b.totalCalls(), a.totalCalls()));
    return output;
  }

  private boolean isFailureResult(String content) {
    if (content == null || content.isBlank()) {
      return true;
    }
    String trimmed = content.strip();
    if (!trimmed.startsWith("{")) {
      return false;
    }
    String lower = trimmed.toLowerCase();
    if (lower.contains("\"status\": \"error\"") || lower.contains("\"status\":\"error\"")) {
      return true;
    }
    if (lower.contains("\"success\": false") || lower.contains("\"success\":false")) {
      return true;
    }
    if (lower.contains("traceback (")) {
      return true;
    }
    return false;
  }

  private static final java.util.regex.Pattern TOOL_CALL_DETAIL =
    java.util.regex.Pattern.compile(
      "\"(?:id|call_id)\"\\s*:\\s*\"([^\"]+)\"[^}]*?\"function\"\\s*:\\s*\\{[^}]*?\"name\"\\s*:\\s*\"([^\"]+)\""
    );

  private static class Stat {
    int total;
    int failures;
    long totalDurationMs;
    java.util.List<String> errorSamples = new java.util.ArrayList<>();
  }

  public record ToolStat(
    String tool,
    int totalCalls,
    int failureCount,
    double successRate,
    long avgDurationMs,
    java.util.List<String> errorSamples
  ) {
  }

  public java.util.Optional<String> readFirstUserPrompt(String home, String sessionId) {
    Path stateDb = Path.of(home, "state.db");
    if (!Files.exists(stateDb) || sessionId == null || sessionId.isBlank()) {
      return java.util.Optional.empty();
    }
    String url = "jdbc:sqlite:" + stateDb.toAbsolutePath();
    String sql = "select content from messages where session_id = ? and role = 'user' order by timestamp asc, id asc limit 1";
    try (Connection connection = DriverManager.getConnection(url);
         PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, sessionId);
      try (ResultSet rs = statement.executeQuery()) {
        if (rs.next()) {
          String content = rs.getString(1);
          return java.util.Optional.ofNullable(content);
        }
      }
    } catch (SQLException exception) {
      log.warn("Failed reading first user prompt for {}: {}", sessionId, exception.getMessage());
    }
    return java.util.Optional.empty();
  }

  public List<HermesConnector.HermesTimelineEvent> readSessionEvents(String home, String sessionId) {
    Path stateDb = Path.of(home, "state.db");
    if (!Files.exists(stateDb) || sessionId == null || sessionId.isBlank()) {
      return List.of();
    }
    String url = "jdbc:sqlite:" + stateDb.toAbsolutePath();
    String sql = "select role, content, tool_calls, tool_name, finish_reason, timestamp "
      + "from messages where session_id = ? order by timestamp asc, id asc";
    List<HermesConnector.HermesTimelineEvent> events = new ArrayList<>();
    try (Connection connection = DriverManager.getConnection(url);
         PreparedStatement statement = connection.prepareStatement(sql)) {
      statement.setString(1, sessionId);
      try (ResultSet rs = statement.executeQuery()) {
        while (rs.next()) {
          Instant when = epochInstant(rs.getDouble("timestamp"));
          String role = rs.getString("role");
          String content = rs.getString("content");
          String toolCalls = rs.getString("tool_calls");
          String toolName = rs.getString("tool_name");
          String finishReason = rs.getString("finish_reason");

          String category = role == null ? "message" : role;
          String message = summariseContent(content, toolName, finishReason);
          if (message == null || message.isBlank()) {
            if (toolCalls != null && !toolCalls.isBlank()) {
              message = summariseToolCalls(toolCalls);
              category = "tool_call";
            } else if (finishReason != null) {
              message = "[" + finishReason + "]";
            } else {
              message = "[" + category + "]";
            }
          }
          events.add(new HermesConnector.HermesTimelineEvent(when, category, message));

          if (toolCalls != null && !toolCalls.isBlank() && !"tool_call".equals(category)) {
            String summary = summariseToolCalls(toolCalls);
            if (summary != null) {
              events.add(new HermesConnector.HermesTimelineEvent(when, "tool_call", summary));
            }
          }
        }
      }
    } catch (SQLException exception) {
      log.warn("Failed reading messages for session {}: {}", sessionId, exception.getMessage());
    }
    return events;
  }

  private String summariseContent(String content, String toolName, String finishReason) {
    if (content == null || content.isBlank()) {
      return null;
    }
    String text = content;
    if (text.length() > 800) {
      text = text.substring(0, 800) + "…";
    }
    if (toolName != null && !toolName.isBlank()) {
      return toolName + ": " + text;
    }
    if (finishReason != null && !finishReason.isBlank()) {
      return text + " [" + finishReason + "]";
    }
    return text;
  }

  private String summariseToolCalls(String json) {
    if (json == null || json.isBlank() || "null".equalsIgnoreCase(json)) {
      return null;
    }
    java.util.regex.Matcher matcher = TOOL_CALL_NAME.matcher(json);
    List<String> names = new ArrayList<>();
    while (matcher.find()) {
      names.add(matcher.group(1));
    }
    if (names.isEmpty()) {
      return "tool_call: " + (json.length() > 160 ? json.substring(0, 160) + "…" : json);
    }
    return "tool_call → " + String.join(", ", names);
  }

  private static final java.util.regex.Pattern TOOL_CALL_NAME =
    java.util.regex.Pattern.compile("\"function\"\\s*:\\s*\\{\\s*\"name\"\\s*:\\s*\"([^\"]+)\"");

  public List<HermesConnector.HermesMemorySnapshot> readMemories(String home) {
    Path memoryDir = Path.of(home, "memories");
    if (!Files.isDirectory(memoryDir)) {
      return List.of();
    }
    List<HermesConnector.HermesMemorySnapshot> entries = new ArrayList<>();
    String[] files = {"MEMORY.md", "USER.md", "SOUL.md"};
    for (String name : files) {
      Path path = memoryDir.resolve(name);
      if (!Files.isRegularFile(path)) {
        continue;
      }
      String content;
      Instant lastModified;
      try {
        content = Files.readString(path, StandardCharsets.UTF_8);
        lastModified = Files.getLastModifiedTime(path).toInstant();
      } catch (IOException exception) {
        log.warn("Failed reading {}: {}", path, exception.getMessage());
        continue;
      }
      String source = name.replace(".md", "").toUpperCase();
      String[] chunks = content.split("(?m)^§\\s*$");
      for (String chunk : chunks) {
        String trimmed = chunk.strip();
        if (trimmed.isEmpty()) {
          continue;
        }
        entries.add(new HermesConnector.HermesMemorySnapshot(
          hash(source + "::" + trimmed),
          trimmed,
          "ACTIVE",
          source,
          lastModified,
          lastModified,
          null,
          null,
          lastModified
        ));
      }
    }
    return entries;
  }

  public List<HermesConnector.HermesSkillSnapshot> readSkills(String home) {
    Path skillsDir = Path.of(home, "skills");
    if (!Files.isDirectory(skillsDir)) {
      return List.of();
    }
    List<HermesConnector.HermesSkillSnapshot> skills = new ArrayList<>();
    try (Stream<Path> stream = Files.walk(skillsDir, 4)) {
      stream
        .filter(Files::isRegularFile)
        .filter(p -> p.getFileName().toString().equals("SKILL.md"))
        .forEach(skillPath -> {
          try {
            String body = Files.readString(skillPath, StandardCharsets.UTF_8);
            Matcher matcher = FRONTMATTER.matcher(body);
            String name = skillPath.getParent().getFileName().toString();
            String description = null;
            String version = "1";
            if (matcher.find()) {
              for (String line : matcher.group(1).split("\\n")) {
                Matcher kv = YAML_LINE.matcher(line);
                if (!kv.matches()) {
                  continue;
                }
                String key = kv.group(1);
                String value = kv.group(2).trim();
                if ("name".equals(key) && !value.isBlank()) {
                  name = value;
                }
                if ("description".equals(key)) {
                  description = stripQuotes(value);
                }
                if ("version".equals(key)) {
                  version = value;
                }
              }
            }
            String category = skillPath.getParent().getParent() != null && !skillPath.getParent().getParent().equals(skillsDir)
              ? skillPath.getParent().getParent().getFileName().toString()
              : "general";
            Integer versionInt = parseMajorVersion(version);
            Instant updatedAt = Files.getLastModifiedTime(skillPath).toInstant();
            skills.add(new HermesConnector.HermesSkillSnapshot(
              skillPath.getParent().toString(),
              name,
              category,
              description,
              "bundled",
              true,
              versionInt,
              updatedAt,
              null,
              null,
              null,
              null,
              null
            ));
          } catch (IOException exception) {
            log.warn("Failed reading skill {}: {}", skillPath, exception.getMessage());
          }
        });
    } catch (IOException exception) {
      log.warn("Failed walking skills dir {}: {}", skillsDir, exception.getMessage());
    }
    return skills;
  }

  private Instant epochInstant(double seconds) {
    long millis = (long) (seconds * 1000);
    return Instant.ofEpochMilli(millis);
  }

  private String mapEndReasonToStatus(String endReason, Instant finishedAt) {
    if (endReason == null) {
      return finishedAt == null ? "RUNNING" : "SUCCEEDED";
    }
    String lower = endReason.toLowerCase();
    if (lower.contains("error") || lower.contains("fail")) {
      return "FAILED";
    }
    if (lower.contains("blocked") || lower.contains("paused")) {
      return "BLOCKED";
    }
    if (finishedAt == null) {
      return "RUNNING";
    }
    return "SUCCEEDED";
  }

  private BigDecimal readCost(ResultSet rs) throws SQLException {
    double actual = rs.getDouble("actual_cost_usd");
    if (!rs.wasNull() && actual > 0) {
      return BigDecimal.valueOf(actual).setScale(4, RoundingMode.HALF_UP);
    }
    double estimated = rs.getDouble("estimated_cost_usd");
    if (!rs.wasNull() && estimated > 0) {
      return BigDecimal.valueOf(estimated).setScale(4, RoundingMode.HALF_UP);
    }
    return null;
  }

  private Integer readNullableInt(ResultSet rs, String column) throws SQLException {
    int value = rs.getInt(column);
    return rs.wasNull() ? null : value;
  }

  private Integer parseMajorVersion(String value) {
    if (value == null) {
      return 1;
    }
    String stripped = stripQuotes(value).split("\\.")[0];
    try {
      return Integer.parseInt(stripped);
    } catch (NumberFormatException ignored) {
      return 1;
    }
  }

  private String stripQuotes(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    if ((trimmed.startsWith("\"") && trimmed.endsWith("\""))
      || (trimmed.startsWith("'") && trimmed.endsWith("'"))) {
      return trimmed.substring(1, trimmed.length() - 1);
    }
    return trimmed;
  }

  private String hash(String value) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest, 0, 12);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 unavailable", exception);
    }
  }
}
