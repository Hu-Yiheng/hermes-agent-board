package com.hermes.board.node.service;

import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.NodeConnectorType;
import com.hermes.board.node.domain.Profile;
import com.hermes.board.node.domain.ProfileStatus;
import com.hermes.board.node.domain.NodeStatus;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.node.web.CreateNodeRequest;
import com.hermes.board.node.web.NodePingResponse;
import com.hermes.board.node.web.NodeProfileResponse;
import com.hermes.board.node.web.NodeResponse;
import com.hermes.board.node.web.NodeSyncProfilesResponse;
import com.hermes.board.node.web.UpdateNodeRequest;
import com.hermes.board.shared.security.SecretCipher;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class NodeService {

  private final NodeRepository nodeRepository;
  private final ProfileRepository profileRepository;
  private final SecretCipher secretCipher;
  private final HermesConnectorFactory connectorFactory;
  private final Clock clock;

  public NodeService(
    NodeRepository nodeRepository,
    ProfileRepository profileRepository,
    SecretCipher secretCipher,
    HermesConnectorFactory connectorFactory,
    Clock clock
  ) {
    this.nodeRepository = nodeRepository;
    this.profileRepository = profileRepository;
    this.secretCipher = secretCipher;
    this.connectorFactory = connectorFactory;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<NodeResponse> list() {
    return nodeRepository.findAllByOrderByNameAsc()
      .stream()
      .map(node -> {
        List<NodeProfileResponse> profiles = profileRepository
          .findAllByNodeIdOrderByDisplayNameAsc(node.getId())
          .stream()
          .map(this::toProfileResponse)
          .toList();
        return toResponse(node, profiles);
      })
      .toList();
  }

  @Transactional(readOnly = true)
  public NodeResponse get(Long nodeId) {
    Node node = nodeRepository.findDetailById(nodeId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Node not found"));

    List<NodeProfileResponse> profiles = node.getProfiles().stream()
      .map(profile -> new NodeProfileResponse(profile.getId(), profile.getProfileKey(), profile.getDisplayName(), profile.getStatus().name()))
      .toList();
    return toResponse(node, profiles);
  }

  @Transactional
  public NodeResponse create(CreateNodeRequest request) {
    Node node = new Node();
    node.setName(request.name());
    node.setDescription(request.description());
    node.setBaseUrl(request.baseUrl());
    node.setAccessToken(secretCipher.encrypt(request.accessToken()));
    node.setEnabled(Boolean.TRUE.equals(request.enabled()));
    node.setStatus(NodeStatus.UNKNOWN);
    node.setConnectorType(request.connectorType() == null ? NodeConnectorType.HERMES_DASHBOARD : request.connectorType());
    node.setConnectorConfig(blankToNull(request.connectorConfig()));

    Node saved = nodeRepository.save(node);
    return toResponse(saved, List.of());
  }

  @Transactional
  public NodeResponse update(Long nodeId, UpdateNodeRequest request) {
    Node node = nodeRepository.findById(nodeId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Node not found"));

    node.setName(request.name());
    node.setDescription(request.description());
    node.setBaseUrl(request.baseUrl());
    node.setEnabled(Boolean.TRUE.equals(request.enabled()));
    node.setConnectorType(request.connectorType() == null ? NodeConnectorType.HERMES_DASHBOARD : request.connectorType());
    node.setConnectorConfig(blankToNull(request.connectorConfig()));
    if (request.accessToken() != null && !request.accessToken().isBlank()) {
      node.setAccessToken(secretCipher.encrypt(request.accessToken()));
    }

    return toResponse(node, profileRepository.findAllByNodeIdOrderByDisplayNameAsc(nodeId).stream().map(this::toProfileResponse).toList());
  }

  @Transactional
  public NodePingResponse ping(Long nodeId) {
    Node node = nodeRepository.findById(nodeId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Node not found"));

    HermesConnector.NodeProbeResult result = connectorFactory.create(node.getConnectorType())
      .ping(connectionSettings(node));

    node.setLastPingAt(LocalDateTime.now(clock));
    node.setStatus(result.online() ? NodeStatus.ONLINE : NodeStatus.OFFLINE);
    node.setLastError(result.online() ? null : result.message());
    return new NodePingResponse(node.getId(), result.online(), result.message());
  }

  @Transactional
  public NodeSyncProfilesResponse syncProfiles(Long nodeId) {
    Node node = nodeRepository.findDetailById(nodeId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Node not found"));

    HermesConnector connector = connectorFactory.create(node.getConnectorType());
    List<HermesConnector.HermesProfileSnapshot> snapshots = connector.fetchProfiles(connectionSettings(node));

    if (snapshots.isEmpty() && profileRepository.findAllByNodeIdOrderByDisplayNameAsc(nodeId).isEmpty()) {
      snapshots = List.of(new HermesConnector.HermesProfileSnapshot("default", "Default Profile", "READY"));
    }

    snapshots.forEach(snapshot -> {
      Profile profile = profileRepository.findByNodeIdAndProfileKey(nodeId, snapshot.profileKey())
        .orElseGet(() -> {
          Profile created = new Profile();
          created.setNode(node);
          created.setProfileKey(snapshot.profileKey());
          return created;
        });

      profile.setDisplayName(snapshot.displayName());
      profile.setStatus("DISABLED".equals(snapshot.status()) ? ProfileStatus.DISABLED : ProfileStatus.READY);
      profileRepository.save(profile);
    });

    node.setStatus(NodeStatus.ONLINE);
    node.setLastError(null);
    node.setLastPingAt(LocalDateTime.now(clock));

    List<NodeProfileResponse> profiles = profileRepository.findAllByNodeIdOrderByDisplayNameAsc(nodeId)
      .stream()
      .map(this::toProfileResponse)
      .toList();

    return new NodeSyncProfilesResponse(nodeId, profiles.size(), profiles);
  }

  private HermesConnector.NodeConnectionSettings connectionSettings(Node node) {
    return new HermesConnector.NodeConnectionSettings(
      node.getId(),
      node.getBaseUrl(),
      secretCipher.decrypt(node.getAccessToken()),
      node.getConnectorConfig()
    );
  }

  private NodeResponse toResponse(Node node, List<NodeProfileResponse> profiles) {
    return new NodeResponse(
      node.getId(),
      node.getName(),
      node.getDescription(),
      node.getBaseUrl(),
      node.isEnabled(),
      node.getStatus().name(),
      node.getLastError(),
      node.getLastPingAt(),
      node.getLastSyncedAt(),
      node.getConnectorType().name(),
      node.getConnectorConfig(),
      secretCipher.mask(node.getAccessToken()),
      profiles
    );
  }

  private String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  private NodeProfileResponse toProfileResponse(Profile profile) {
    return new NodeProfileResponse(profile.getId(), profile.getProfileKey(), profile.getDisplayName(), profile.getStatus().name());
  }
}
