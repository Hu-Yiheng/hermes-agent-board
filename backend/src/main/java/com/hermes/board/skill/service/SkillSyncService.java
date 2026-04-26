package com.hermes.board.skill.service;

import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.Profile;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.shared.security.SecretCipher;
import com.hermes.board.skill.domain.Skill;
import com.hermes.board.skill.repository.SkillRepository;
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
public class SkillSyncService {

  private final NodeRepository nodeRepository;
  private final ProfileRepository profileRepository;
  private final SkillRepository skillRepository;
  private final HermesConnectorFactory connectorFactory;
  private final SecretCipher secretCipher;
  private final Clock clock;

  public SkillSyncService(
    NodeRepository nodeRepository,
    ProfileRepository profileRepository,
    SkillRepository skillRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher,
    Clock clock
  ) {
    this.nodeRepository = nodeRepository;
    this.profileRepository = profileRepository;
    this.skillRepository = skillRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
    this.clock = clock;
  }

  @Transactional
  public void syncSkillsForNode(Long nodeId) {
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
      List<HermesConnector.HermesSkillSnapshot> snapshots = connector.fetchSkills(settings, profile.getProfileKey());
      for (HermesConnector.HermesSkillSnapshot snapshot : snapshots) {
        Skill skill = skillRepository.findByProfileIdAndExternalSkillId(profile.getId(), snapshot.externalSkillId())
          .orElseGet(Skill::new);
        if (skill.getCreatedAt() == null) {
          skill.setCreatedAt(now);
        }
        skill.setProfile(profile);
        skill.setExternalSkillId(snapshot.externalSkillId());
        skill.setName(snapshot.name());
        skill.setCategory(snapshot.category());
        skill.setDescription(snapshot.description());
        skill.setSourceType(snapshot.sourceType());
        skill.setEnabled(snapshot.enabled() == null ? skill.isEnabled() : snapshot.enabled());
        skill.setVersion(snapshot.version() == null ? Math.max(skill.getVersion(), 1) : snapshot.version());
        skill.setUseCount7d(snapshot.useCount7d() == null ? 0 : snapshot.useCount7d());
        skill.setUseCount30d(snapshot.useCount30d() == null ? 0 : snapshot.useCount30d());
        skill.setSuccessRate30d(snapshot.successRate30d());
        skill.setAvgDurationSavedSec(snapshot.avgDurationSavedSec());
        skill.setAvgCostSavedUsd(snapshot.avgCostSavedUsd());
        skill.setLastUsedAt(toLocalDateTime(snapshot.lastUsedAt()));
        skill.setUpdatedAt(now);
        skillRepository.save(skill);
      }
    }
  }

  private LocalDateTime toLocalDateTime(Instant instant) {
    return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
  }
}
