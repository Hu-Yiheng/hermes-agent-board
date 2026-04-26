package com.hermes.board.sync;

import com.hermes.board.automation.service.AutomationSyncService;
import com.hermes.board.memory.service.MemorySyncService;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.run.service.RunSyncService;
import com.hermes.board.skill.service.SkillSyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NodeSyncScheduler {

  private static final Logger log = LoggerFactory.getLogger(NodeSyncScheduler.class);

  private final NodeRepository nodeRepository;
  private final NodeSyncService nodeSyncService;
  private final RunSyncService runSyncService;
  private final MemorySyncService memorySyncService;
  private final SkillSyncService skillSyncService;
  private final AutomationSyncService automationSyncService;

  public NodeSyncScheduler(
    NodeRepository nodeRepository,
    NodeSyncService nodeSyncService,
    RunSyncService runSyncService,
    MemorySyncService memorySyncService,
    SkillSyncService skillSyncService,
    AutomationSyncService automationSyncService
  ) {
    this.nodeRepository = nodeRepository;
    this.nodeSyncService = nodeSyncService;
    this.runSyncService = runSyncService;
    this.memorySyncService = memorySyncService;
    this.skillSyncService = skillSyncService;
    this.automationSyncService = automationSyncService;
  }

  @Scheduled(fixedDelay = 60000)
  public void syncAllNodes() {
    nodeRepository.findAll().forEach(node -> {
      try {
        nodeSyncService.syncNode(node.getId());
        if (node.isEnabled()) {
          runSyncService.syncRunsForNode(node.getId());
          memorySyncService.syncMemoryForNode(node.getId());
          skillSyncService.syncSkillsForNode(node.getId());
          automationSyncService.syncAutomationsForNode(node.getId());
        }
      } catch (RuntimeException exception) {
        log.warn("Skipping node {} after sync failure: {}", node.getId(), exception.getMessage());
      }
    });
  }
}
