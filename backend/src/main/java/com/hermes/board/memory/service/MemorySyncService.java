package com.hermes.board.memory.service;

import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.memory.domain.MemoryEntry;
import com.hermes.board.memory.repository.MemoryEntryRepository;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.Profile;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.shared.security.SecretCipher;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class MemorySyncService {

  private static final long STALE_THRESHOLD_DAYS = 60;

  private final NodeRepository nodeRepository;
  private final ProfileRepository profileRepository;
  private final MemoryEntryRepository memoryEntryRepository;
  private final HermesConnectorFactory connectorFactory;
  private final SecretCipher secretCipher;
  private final Clock clock;

  public MemorySyncService(
    NodeRepository nodeRepository,
    ProfileRepository profileRepository,
    MemoryEntryRepository memoryEntryRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher,
    Clock clock
  ) {
    this.nodeRepository = nodeRepository;
    this.profileRepository = profileRepository;
    this.memoryEntryRepository = memoryEntryRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
    this.clock = clock;
  }

  @Transactional
  public void syncMemoryForNode(Long nodeId) {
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
      List<HermesConnector.HermesMemorySnapshot> snapshots = connector.fetchMemoryEntries(settings, profile.getProfileKey());
      for (HermesConnector.HermesMemorySnapshot snapshot : snapshots) {
        MemoryEntry entry = memoryEntryRepository.findByProfileIdAndSourceAndSourceKey(profile.getId(), snapshot.source(), snapshot.sourceKey())
          .orElseGet(MemoryEntry::new);
        entry.setProfile(profile);
        entry.setSource(snapshot.source());
        entry.setSourceKey(snapshot.sourceKey());
        entry.setContent(snapshot.content());
        entry.setStatus(snapshot.status());
        if (entry.getCreatedAt() == null) {
          entry.setCreatedAt(toLocalDateTime(snapshot.createdAt(), now));
        }
        entry.setUpdatedAt(toLocalDateTime(prefer(snapshot.updatedAt(), snapshot.createdAt()), now));
        if (snapshot.hitCount() != null) {
          entry.setHitCount30d(snapshot.hitCount());
        }
        if (snapshot.usefulnessScore() != null) {
          entry.setUsefulnessScore(snapshot.usefulnessScore());
        }
        if (snapshot.lastHitAt() != null) {
          entry.setLastHitAt(toLocalDateTime(snapshot.lastHitAt(), null));
        }
        entry.setStale(isStale(entry, now));
        memoryEntryRepository.save(entry);
      }
    }
  }

  private boolean isStale(MemoryEntry entry, LocalDateTime now) {
    LocalDateTime reference = entry.getLastHitAt() != null ? entry.getLastHitAt() : entry.getUpdatedAt();
    if (reference == null) {
      return false;
    }
    return ChronoUnit.DAYS.between(reference, now) >= STALE_THRESHOLD_DAYS && entry.getHitCount30d() == 0;
  }

  private Instant prefer(Instant first, Instant fallback) {
    return first != null ? first : fallback;
  }

  private LocalDateTime toLocalDateTime(Instant instant, LocalDateTime fallback) {
    return instant == null ? fallback : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
  }
}
