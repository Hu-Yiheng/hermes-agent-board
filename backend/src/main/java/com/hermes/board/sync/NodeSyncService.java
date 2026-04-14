package com.hermes.board.sync;

import com.hermes.board.connector.HermesConnector;
import com.hermes.board.connector.HermesConnectorFactory;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.NodeStatus;
import com.hermes.board.node.repository.NodeRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NodeSyncService {

  private final NodeRepository nodeRepository;
  private final HermesConnectorFactory connectorFactory;
  private final Clock clock;

  public NodeSyncService(NodeRepository nodeRepository, HermesConnectorFactory connectorFactory, Clock clock) {
    this.nodeRepository = nodeRepository;
    this.connectorFactory = connectorFactory;
    this.clock = clock;
  }

  @Transactional
  public void syncNode(Long nodeId) {
    nodeRepository.findById(nodeId).ifPresent(node -> {
      HermesConnector connector = connectorFactory.create(node);
      node.setStatus(connector.ping(node) ? NodeStatus.ONLINE : NodeStatus.OFFLINE);
      node.setLastSyncedAt(LocalDateTime.now(clock));
    });
  }
}
