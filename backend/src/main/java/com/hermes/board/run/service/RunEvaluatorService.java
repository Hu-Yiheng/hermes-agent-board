package com.hermes.board.run.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.connector.LocalFsHermesReader;
import com.hermes.board.node.domain.Node;
import com.hermes.board.run.domain.Run;
import com.hermes.board.run.domain.RunScore;
import com.hermes.board.run.repository.RunRepository;
import com.hermes.board.run.repository.RunScoreRepository;
import com.hermes.board.shared.security.SecretCipher;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RunEvaluatorService {

  private static final Logger log = LoggerFactory.getLogger(RunEvaluatorService.class);
  private static final Map<String, String> METRIC_PROMPTS = Map.of(
    "relevance", "On a scale from 1 to 5, how relevant is the assistant's final answer to the user's original prompt? Reply with ONLY a single number (e.g. 4) on the first line, optionally followed by a one-sentence justification on the next line.",
    "quality", "On a scale from 1 to 5, judge the overall quality of the assistant's final answer (clarity, completeness, accuracy). Reply with ONLY a single number on the first line, optionally followed by a one-sentence justification.",
    "hallucination", "On a scale from 1 to 5, judge whether the assistant invented facts not supported by tool results or context. 5 = no hallucination, 1 = severe hallucination. Reply with ONLY a single number on the first line, optionally followed by a one-sentence justification."
  );
  private static final Pattern SCORE_PATTERN = Pattern.compile("(?m)^\\s*([0-5](?:\\.\\d+)?)\\s*(?:/\\s*5)?\\s*$");

  private final RunRepository runRepository;
  private final RunScoreRepository runScoreRepository;
  private final HermesConnectorFactory connectorFactory;
  private final SecretCipher secretCipher;
  private final LocalFsHermesReader localFsReader;
  private final ObjectMapper objectMapper;
  private final Clock clock;
  private final HttpClient httpClient = HttpClient.newBuilder()
    .connectTimeout(Duration.ofSeconds(15))
    .build();

  public RunEvaluatorService(
    RunRepository runRepository,
    RunScoreRepository runScoreRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher,
    LocalFsHermesReader localFsReader,
    ObjectMapper objectMapper,
    Clock clock
  ) {
    this.runRepository = runRepository;
    this.runScoreRepository = runScoreRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
    this.localFsReader = localFsReader;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  @Transactional
  public RunScore manualScore(Long runId, BigDecimal score, String metric, String comment, String scorer) {
    Run run = runRepository.findById(runId)
      .orElseThrow(() -> new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Run not found"));
    RunScore row = new RunScore();
    row.setRunId(run.getId());
    row.setScorer("user:" + (scorer == null ? "anonymous" : scorer));
    row.setMetric(metric == null || metric.isBlank() ? "manual" : metric);
    row.setScore(score.setScale(2, RoundingMode.HALF_UP));
    row.setComment(comment);
    row.setCreatedAt(LocalDateTime.now(clock));
    return runScoreRepository.save(row);
  }

  @Transactional
  public RunScore llmJudge(Long runId, String metric) {
    String judgePrompt = METRIC_PROMPTS.get(metric == null ? "relevance" : metric);
    if (judgePrompt == null) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,
        "Unknown metric — use one of: " + METRIC_PROMPTS.keySet());
    }
    Run run = runRepository.findById(runId)
      .orElseThrow(() -> new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Run not found"));
    if (run.getProfile() == null || run.getProfile().getNode() == null) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,
        "Run is not attached to a Hermes node");
    }
    Node node = run.getProfile().getNode();
    String home = nodeFsHome(node);
    String userPrompt = home == null ? null : localFsReader.readFirstUserPrompt(home, run.getExternalRunId()).orElse(null);
    if (userPrompt == null || userPrompt.isBlank()) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,
        "Could not derive the original user prompt for this run");
    }
    String input = "You are an evaluator. Read the prompt and the assistant's final answer below.\n\n"
      + "PROMPT:\n" + truncate(userPrompt, 3000) + "\n\n"
      + "ASSISTANT FINAL OUTPUT:\n" + truncate(extractFinalAnswer(home, run.getExternalRunId()), 3000) + "\n\n"
      + "TASK: " + judgePrompt;

    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = new HermesConnector.NodeConnectionSettings(
      node.getId(), node.getBaseUrl(), secretCipher.decrypt(node.getAccessToken()), node.getConnectorConfig()
    );
    HermesConnector.StartRunResult start = connector.startRun(settings,
      new HermesConnector.StartRunRequest(input, "Be brief and decisive — single number on the first line."));
    String output = blockingReadOutput(node, start.externalRunId(), Duration.ofMinutes(2));

    BigDecimal scoreValue = parseScore(output);
    if (scoreValue == null) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_GATEWAY,
        "Judge did not return a parseable 1-5 score. Raw output: " + truncate(output, 200));
    }
    RunScore row = new RunScore();
    row.setRunId(run.getId());
    row.setScorer("llm:" + (metric == null ? "relevance" : metric));
    row.setMetric(metric == null ? "relevance" : metric);
    row.setScore(scoreValue);
    row.setComment(truncate(output, 1000));
    row.setExternalEvalRunId(start.externalRunId());
    row.setCreatedAt(LocalDateTime.now(clock));
    return runScoreRepository.save(row);
  }

  public List<String> supportedMetrics() {
    return List.copyOf(METRIC_PROMPTS.keySet());
  }

  private String extractFinalAnswer(String home, String externalRunId) {
    if (home == null) {
      return "";
    }
    List<HermesConnector.HermesTimelineEvent> events = localFsReader.readSessionEvents(home, externalRunId);
    String last = "";
    for (HermesConnector.HermesTimelineEvent event : events) {
      if ("assistant".equalsIgnoreCase(event.category()) && event.message() != null && !event.message().isBlank()) {
        last = event.message();
      }
    }
    return last;
  }

  private String blockingReadOutput(Node node, String externalRunId, Duration timeout) {
    String token = secretCipher.decrypt(node.getAccessToken());
    String upstream = (node.getBaseUrl().endsWith("/")
      ? node.getBaseUrl().substring(0, node.getBaseUrl().length() - 1)
      : node.getBaseUrl()) + "/v1/runs/" + externalRunId + "/events";
    StringBuilder accumulated = new StringBuilder();
    String finalOutput = null;
    try {
      HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create(upstream))
        .timeout(timeout)
        .header("Accept", "text/event-stream")
        .header("Authorization", "Bearer " + token)
        .header("X-API-Key", token)
        .build();
      HttpResponse<java.util.stream.Stream<String>> response = httpClient.send(request, HttpResponse.BodyHandlers.ofLines());
      try (var lines = response.body()) {
        Iterator<String> it = lines.iterator();
        long deadline = System.currentTimeMillis() + timeout.toMillis();
        while (it.hasNext() && System.currentTimeMillis() < deadline) {
          String line = it.next();
          if (line == null || !line.startsWith("data:")) {
            continue;
          }
          JsonNode payload = objectMapper.readTree(line.substring(5).trim());
          String event = payload.path("event").asText("");
          if ("message.delta".equals(event) && payload.has("delta")) {
            accumulated.append(payload.path("delta").asText(""));
          } else if ("run.completed".equals(event)) {
            finalOutput = payload.path("output").asText(null);
            break;
          }
        }
      }
    } catch (Exception exception) {
      log.warn("Failed reading evaluator stream for {}: {}", externalRunId, exception.getMessage());
    }
    return finalOutput != null && !finalOutput.isBlank() ? finalOutput : accumulated.toString();
  }

  private BigDecimal parseScore(String output) {
    if (output == null || output.isBlank()) {
      return null;
    }
    Matcher matcher = SCORE_PATTERN.matcher(output.strip());
    if (matcher.find()) {
      try {
        BigDecimal value = new BigDecimal(matcher.group(1));
        if (value.compareTo(BigDecimal.ZERO) >= 0 && value.compareTo(BigDecimal.valueOf(5)) <= 0) {
          return value.setScale(2, RoundingMode.HALF_UP);
        }
      } catch (NumberFormatException ignored) {
        // fall through
      }
    }
    Matcher inline = Pattern.compile("\\b([0-5](?:\\.\\d+)?)\\b").matcher(output);
    while (inline.find()) {
      try {
        BigDecimal value = new BigDecimal(inline.group(1));
        if (value.compareTo(BigDecimal.ZERO) >= 0 && value.compareTo(BigDecimal.valueOf(5)) <= 0) {
          return value.setScale(2, RoundingMode.HALF_UP);
        }
      } catch (NumberFormatException ignored) {
        // fall through
      }
    }
    return null;
  }

  private String truncate(String value, int max) {
    if (value == null) {
      return "";
    }
    return value.length() <= max ? value : value.substring(0, max) + "…";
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
}
