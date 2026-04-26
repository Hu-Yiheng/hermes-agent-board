package com.hermes.board.automation.service;

import com.hermes.board.automation.domain.Automation;
import com.hermes.board.automation.repository.AutomationRepository;
import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.Profile;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.shared.security.SecretCipher;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class AutomationSyncService {

  private final NodeRepository nodeRepository;
  private final ProfileRepository profileRepository;
  private final AutomationRepository automationRepository;
  private final HermesConnectorFactory connectorFactory;
  private final SecretCipher secretCipher;
  private final Clock clock;

  public AutomationSyncService(
    NodeRepository nodeRepository,
    ProfileRepository profileRepository,
    AutomationRepository automationRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher,
    Clock clock
  ) {
    this.nodeRepository = nodeRepository;
    this.profileRepository = profileRepository;
    this.automationRepository = automationRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
    this.clock = clock;
  }

  @Transactional
  public void syncAutomationsForNode(Long nodeId) {
    Node node = nodeRepository.findDetailById(nodeId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Node not found"));

    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    HermesConnector.NodeConnectionSettings settings = new HermesConnector.NodeConnectionSettings(
      node.getId(),
      node.getBaseUrl(),
      secretCipher.decrypt(node.getAccessToken()),
      node.getConnectorConfig()
    );

    LocalDateTime now = LocalDateTime.now(clock);
    List<Profile> profiles = profileRepository.findAllByNodeIdOrderByDisplayNameAsc(nodeId);
    for (Profile profile : profiles) {
      List<HermesConnector.HermesAutomationSnapshot> snapshots = connector.fetchAutomations(settings, profile.getProfileKey());
      for (HermesConnector.HermesAutomationSnapshot snapshot : snapshots) {
        Automation automation = automationRepository.findByProfileIdAndExternalJobId(profile.getId(), snapshot.externalJobId())
          .orElseGet(Automation::new);
        if (automation.getCreatedAt() == null) {
          automation.setCreatedAt(now);
        }
        automation.setProfile(profile);
        automation.setExternalJobId(snapshot.externalJobId());
        automation.setName(snapshot.name());
        automation.setSchedule(snapshot.schedule());
        automation.setState(snapshot.state());
        automation.setPrompt(snapshot.prompt());
        automation.setDeliver(snapshot.deliver());
        automation.setLastRunAt(toLocalDateTime(snapshot.lastRunAt()));
        automation.setNextRunAt(toLocalDateTime(snapshot.nextRunAt()));
        automation.setSuccessRate30d(snapshot.successRate30d());
        automation.setAvgDurationMs(snapshot.avgDurationMs());
        automation.setAvgCostUsd(snapshot.avgCostUsd());
        automation.setSelfContainedScore(snapshot.selfContainedScore());
        automation.setDeliveryHealth(snapshot.deliveryHealth());
        automation.setOverlapRisk(snapshot.overlapRisk());
        automation.setUpdatedAt(now);
        automationRepository.save(automation);
      }
    }
  }

  private LocalDateTime toLocalDateTime(Instant instant) {
    return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
  }
}
