package com.hermes.board.automation.web;

import com.hermes.board.automation.domain.Automation;
import com.hermes.board.automation.repository.AutomationRepository;
import com.hermes.board.node.domain.Profile;
import com.hermes.board.node.repository.ProfileRepository;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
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

  public AutomationController(AutomationRepository automationRepository, ProfileRepository profileRepository) {
    this.automationRepository = automationRepository;
    this.profileRepository = profileRepository;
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
    automation.setExternalJobId("local-" + UUID.randomUUID());
    automation.setName(request.name());
    automation.setSchedule(request.schedule());
    automation.setState("ACTIVE");
    automation.setPrompt(request.prompt());
    automation.setDeliver(request.deliver());
    automation.setCreatedAt(LocalDateTime.now());
    automation.setUpdatedAt(LocalDateTime.now());
    Automation saved = automationRepository.save(automation);
    return ResponseEntity.status(201).body(toResponse(saved));
  }

  @PostMapping("/{automationId}/trigger")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public AutomationResponse trigger(@PathVariable Long automationId) {
    Automation automation = automationRepository.findById(automationId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Automation not found"));
    automation.setLastRunAt(LocalDateTime.now());
    automation.setUpdatedAt(LocalDateTime.now());
    return toResponse(automationRepository.save(automation));
  }

  @PostMapping("/{automationId}/pause")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public AutomationResponse pause(@PathVariable Long automationId) {
    return updateState(automationId, "PAUSED");
  }

  @PostMapping("/{automationId}/resume")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public AutomationResponse resume(@PathVariable Long automationId) {
    return updateState(automationId, "ACTIVE");
  }

  private AutomationResponse updateState(Long automationId, String state) {
    Automation automation = automationRepository.findById(automationId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Automation not found"));
    automation.setState(state);
    automation.setUpdatedAt(LocalDateTime.now());
    return toResponse(automationRepository.save(automation));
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
