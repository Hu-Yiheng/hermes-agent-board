package com.hermes.board.sync;

import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.run.service.RunSyncService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NodeSyncScheduler {

  private final NodeRepository nodeRepository;
  private final NodeSyncService nodeSyncService;
  private final RunSyncService runSyncService;

  public NodeSyncScheduler(NodeRepository nodeRepository, NodeSyncService nodeSyncService, RunSyncService runSyncService) {
    this.nodeRepository = nodeRepository;
    this.nodeSyncService = nodeSyncService;
    this.runSyncService = runSyncService;
  }

  @Scheduled(fixedDelay = 60000)
  public void syncAllNodes() {
    nodeRepository.findAll().forEach(node -> {
      nodeSyncService.syncNode(node.getId());
      if (node.isEnabled()) {
        runSyncService.syncRunsForNode(node.getId());
      }
    });
  }
}
