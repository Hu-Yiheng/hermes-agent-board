package com.hermes.board.run.web;

import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.Profile;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.shared.security.SecretCipher;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/runs")
public class RunStreamController {

  private static final Logger log = LoggerFactory.getLogger(RunStreamController.class);
  private static final long STREAM_TIMEOUT_MS = Duration.ofMinutes(30).toMillis();

  private final NodeRepository nodeRepository;
  private final ProfileRepository profileRepository;
  private final HermesConnectorFactory connectorFactory;
  private final SecretCipher secretCipher;
  private final HttpClient httpClient = HttpClient.newBuilder()
    .connectTimeout(Duration.ofSeconds(15))
    .build();

  public RunStreamController(
    NodeRepository nodeRepository,
    ProfileRepository profileRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher
  ) {
    this.nodeRepository = nodeRepository;
    this.profileRepository = profileRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
  }

  @PostMapping("/start")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @org.springframework.transaction.annotation.Transactional(readOnly = true)
  public Map<String, Object> start(@RequestBody @Valid StartRunRequest request) {
    Profile profile = profileRepository.findById(request.profileId())
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Profile not found"));
    Node node = profile.getNode();
    if (node == null) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,
        "Profile is not attached to a Hermes node");
    }
    Long nodeId = node.getId();
    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = settings(node);
    try {
      HermesConnector.StartRunResult result = connector.startRun(settings,
        new HermesConnector.StartRunRequest(request.input(), request.instructions()));
      return Map.of(
        "nodeId", nodeId,
        "externalRunId", result.externalRunId(),
        "status", result.status()
      );
    } catch (RuntimeException exception) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_GATEWAY,
        "Hermes refused to start the run: " + exception.getMessage(), exception);
    }
  }

  @GetMapping(path = "/stream/{nodeId}/{externalRunId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  public SseEmitter stream(@PathVariable Long nodeId, @PathVariable String externalRunId) {
    Node node = nodeRepository.findById(nodeId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Node not found"));
    SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
    String token = secretCipher.decrypt(node.getAccessToken());
    String upstreamUrl = (node.getBaseUrl().endsWith("/") ? node.getBaseUrl().substring(0, node.getBaseUrl().length() - 1) : node.getBaseUrl())
      + "/v1/runs/" + externalRunId + "/events";

    CompletableFuture.runAsync(() -> proxy(emitter, upstreamUrl, token));
    return emitter;
  }

  private void proxy(SseEmitter emitter, String upstreamUrl, String token) {
    try {
      HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
        .uri(URI.create(upstreamUrl))
        .timeout(Duration.ofMinutes(20))
        .header("Accept", "text/event-stream");
      if (token != null && !token.isBlank()) {
        requestBuilder.header("Authorization", "Bearer " + token);
        requestBuilder.header("X-API-Key", token);
      }
      HttpResponse<java.util.stream.Stream<String>> response = httpClient.send(
        requestBuilder.build(), HttpResponse.BodyHandlers.ofLines());

      if (response.statusCode() >= 400) {
        emitter.completeWithError(new IllegalStateException("Upstream returned " + response.statusCode()));
        return;
      }

      try (var lines = response.body()) {
        java.util.Iterator<String> iterator = lines.iterator();
        while (iterator.hasNext()) {
          String line = iterator.next();
          if (line == null) {
            continue;
          }
          if (line.startsWith("data:")) {
            String payload = line.substring(5).trim();
            try {
              emitter.send(SseEmitter.event().name("event").data(payload, MediaType.APPLICATION_JSON));
            } catch (IOException ioException) {
              log.debug("SSE client disconnected: {}", ioException.getMessage());
              return;
            }
          } else if (line.startsWith(":")) {
            // comment / heartbeat
            try {
              emitter.send(SseEmitter.event().comment(line.substring(1).trim()));
            } catch (IOException ignored) {
              return;
            }
          }
        }
      }
      emitter.complete();
    } catch (Exception exception) {
      log.warn("Failed proxying SSE from {}: {}", upstreamUrl, exception.getMessage());
      emitter.completeWithError(exception);
    }
  }

  private HermesConnector.NodeConnectionSettings settings(Node node) {
    return new HermesConnector.NodeConnectionSettings(
      node.getId(),
      node.getBaseUrl(),
      secretCipher.decrypt(node.getAccessToken()),
      node.getConnectorConfig()
    );
  }

  public record StartRunRequest(
    @NotNull Long profileId,
    @NotBlank String input,
    String instructions
  ) {
  }
}
