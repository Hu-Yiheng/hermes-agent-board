package com.hermes.board.sync;

import com.hermes.board.node.repository.NodeRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NodeSyncScheduler {

  private final NodeRepository nodeRepository;
  private final NodeSyncService nodeSyncService;

  public NodeSyncScheduler(NodeRepository nodeRepository, NodeSyncService nodeSyncService) {
    this.nodeRepository = nodeRepository;
    this.nodeSyncService = nodeSyncService;
  }

  @Scheduled(fixedDelay = 60000)
  public void syncAllNodes() {
    nodeRepository.findAll().forEach(node -> nodeSyncService.syncNode(node.getId()));
  }
}
