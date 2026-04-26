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
        Integer messageCount = readNullableInt(rs, "message_count");
        String title = rs.getString("title");
        if (title == null || title.isBlank()) {
          title = endReason == null ? rs.getString("id") : endReason + " · " + rs.getString("id");
        }
        snapshots.add(new HermesConnector.HermesRunSnapshot(
          rs.getString("id"),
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
          messageCount,
          cost,
          null,
          null,
          rs.getString("parent_session_id") != null ? Boolean.TRUE : null
        ));
      }
    } catch (SQLException exception) {
      log.warn("Failed reading hermes state.db at {}: {}", stateDb, exception.getMessage());
    }
    return snapshots;
  }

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
