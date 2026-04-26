package com.hermes.board.automation.web;

import com.hermes.board.automation.domain.Automation;
import com.hermes.board.automation.repository.AutomationRepository;
import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.Profile;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.shared.security.SecretCipher;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/automations")
public class AutomationController {

  private final AutomationRepository automationRepository;
  private final ProfileRepository profileRepository;
  private final HermesConnectorFactory connectorFactory;
  private final SecretCipher secretCipher;

  public AutomationController(
    AutomationRepository automationRepository,
    ProfileRepository profileRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher
  ) {
    this.automationRepository = automationRepository;
    this.profileRepository = profileRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  @Transactional(readOnly = true)
  public List<AutomationResponse> list(@RequestParam(required = false) Long profileId) {
    List<Automation> rows = profileId == null
      ? automationRepository.findAllByOrderByUpdatedAtDesc()
      : automationRepository.findAllByProfileIdOrderByUpdatedAtDesc(profileId);
    return rows.stream().map(this::toResponse).toList();
  }

  @PostMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public ResponseEntity<AutomationResponse> create(@RequestBody @Valid CreateAutomationRequest request) {
    Profile profile = profileRepository.findById(request.profileId())
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Profile not found"));

    Automation automation = new Automation();
    automation.setProfile(profile);
    automation.setName(request.name());
    automation.setSchedule(request.schedule());
    automation.setState("ACTIVE");
    automation.setPrompt(request.prompt());
    automation.setDeliver(request.deliver());
    automation.setCreatedAt(LocalDateTime.now());
    automation.setUpdatedAt(LocalDateTime.now());

    HermesConnector.HermesAutomationSnapshot snapshot = createOnHermes(profile.getNode(),
      new HermesConnector.AutomationCreateRequest(
        request.name(),
        request.schedule(),
        request.prompt(),
        request.deliver(),
        null,
        null
      ));
    automation.setExternalJobId(snapshot != null ? snapshot.externalJobId() : "local-" + UUID.randomUUID());
    if (snapshot != null) {
      automation.setSchedule(snapshot.schedule());
      automation.setState(snapshot.state());
      automation.setPrompt(snapshot.prompt() != null ? snapshot.prompt() : automation.getPrompt());
      automation.setDeliver(snapshot.deliver() != null ? snapshot.deliver() : automation.getDeliver());
      automation.setLastRunAt(toLocalDateTime(snapshot.lastRunAt()));
      automation.setNextRunAt(toLocalDateTime(snapshot.nextRunAt()));
      automation.setSuccessRate30d(snapshot.successRate30d());
      automation.setAvgDurationMs(snapshot.avgDurationMs());
      automation.setAvgCostUsd(snapshot.avgCostUsd());
      automation.setSelfContainedScore(snapshot.selfContainedScore());
      automation.setDeliveryHealth(snapshot.deliveryHealth());
      automation.setOverlapRisk(snapshot.overlapRisk());
    }
    Automation saved = automationRepository.save(automation);
    return ResponseEntity.status(201).body(toResponse(saved));
  }

  @PostMapping("/{automationId}/trigger")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public AutomationResponse trigger(@PathVariable Long automationId) {
    Automation automation = automationRepository.findById(automationId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Automation not found"));
    callHermes(automation, (connector, settings) -> connector.triggerAutomation(settings, automation.getExternalJobId()));
    automation.setLastRunAt(LocalDateTime.now());
    automation.setUpdatedAt(LocalDateTime.now());
    return toResponse(automationRepository.save(automation));
  }

  @PostMapping("/{automationId}/pause")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public AutomationResponse pause(@PathVariable Long automationId) {
    Automation automation = automationRepository.findById(automationId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Automation not found"));
    callHermes(automation, (connector, settings) -> connector.pauseAutomation(settings, automation.getExternalJobId()));
    automation.setState("PAUSED");
    automation.setUpdatedAt(LocalDateTime.now());
    return toResponse(automationRepository.save(automation));
  }

  @PostMapping("/{automationId}/resume")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public AutomationResponse resume(@PathVariable Long automationId) {
    Automation automation = automationRepository.findById(automationId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Automation not found"));
    callHermes(automation, (connector, settings) -> connector.resumeAutomation(settings, automation.getExternalJobId()));
    automation.setState("ACTIVE");
    automation.setUpdatedAt(LocalDateTime.now());
    return toResponse(automationRepository.save(automation));
  }

  @DeleteMapping("/{automationId}")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public ResponseEntity<Void> delete(@PathVariable Long automationId) {
    Automation automation = automationRepository.findById(automationId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Automation not found"));
    callHermes(automation, (connector, settings) -> connector.deleteAutomation(settings, automation.getExternalJobId()));
    automationRepository.delete(automation);
    return ResponseEntity.noContent().build();
  }

  private HermesConnector.HermesAutomationSnapshot createOnHermes(Node node, HermesConnector.AutomationCreateRequest request) {
    if (node == null || node.getBaseUrl() == null || node.getBaseUrl().isBlank()) {
      return null;
    }
    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = settings(node);
    try {
      return connector.createAutomation(settings, request);
    } catch (RuntimeException exception) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_GATEWAY,
        "Hermes refused to create the job: " + exception.getMessage(), exception);
    }
  }

  private void callHermes(Automation automation, java.util.function.BiConsumer<HermesConnector, HermesConnector.NodeConnectionSettings> action) {
    if (automation.getProfile() == null || automation.getProfile().getNode() == null) {
      return;
    }
    if (automation.getExternalJobId() == null || automation.getExternalJobId().startsWith("local-")) {
      return;
    }
    Node node = automation.getProfile().getNode();
    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    try {
      action.accept(connector, settings(node));
    } catch (RuntimeException exception) {
      throw new ResponseStatusException(org.springframework.http.HttpStatus.BAD_GATEWAY,
        "Hermes refused the request: " + exception.getMessage(), exception);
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

  private LocalDateTime toLocalDateTime(java.time.Instant instant) {
    return instant == null ? null : LocalDateTime.ofInstant(instant, java.time.ZoneOffset.UTC);
  }

  private AutomationResponse toResponse(Automation automation) {
    return new AutomationResponse(
      automation.getId(),
      automation.getProfile() != null ? automation.getProfile().getId() : null,
      automation.getProfile() != null ? automation.getProfile().getDisplayName() : null,
      automation.getExternalJobId(),
      automation.getName(),
      automation.getSchedule(),
      automation.getState(),
      automation.getPrompt(),
      automation.getDeliver(),
      automation.getLastRunAt(),
      automation.getNextRunAt(),
      automation.getSuccessRate30d(),
      automation.getAvgDurationMs(),
      automation.getAvgCostUsd(),
      automation.getSelfContainedScore(),
      automation.getDeliveryHealth(),
      automation.getOverlapRisk(),
      automation.getUpdatedAt()
    );
  }
}
