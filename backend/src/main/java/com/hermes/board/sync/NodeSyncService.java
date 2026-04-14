package com.hermes.board.sync;

import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.node.domain.NodeStatus;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.shared.security.SecretCipher;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NodeSyncService {

  private final NodeRepository nodeRepository;
  private final HermesConnectorFactory connectorFactory;
  private final SecretCipher secretCipher;
  private final Clock clock;

  public NodeSyncService(
    NodeRepository nodeRepository,
    HermesConnectorFactory connectorFactory,
    SecretCipher secretCipher,
    Clock clock
  ) {
    this.nodeRepository = nodeRepository;
    this.connectorFactory = connectorFactory;
    this.secretCipher = secretCipher;
    this.clock = clock;
  }

  @Transactional
  public void syncNode(Long nodeId) {
    nodeRepository.findById(nodeId).ifPresent(node -> {
      HermesConnector connector = connectorFactory.create(node.getConnectorType());
      HermesConnector.NodeProbeResult probe = connector.ping(new HermesConnector.NodeConnectionSettings(
        node.getId(),
        node.getBaseUrl(),
        secretCipher.decrypt(node.getAccessToken())
      ));
      node.setStatus(probe.online() ? NodeStatus.ONLINE : NodeStatus.OFFLINE);
      node.setLastError(probe.online() ? null : probe.message());
      node.setLastPingAt(LocalDateTime.now(clock));
      node.setLastSyncedAt(LocalDateTime.now(clock));
    });
  }
}
