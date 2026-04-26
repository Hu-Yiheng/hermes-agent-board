package com.hermes.board.sync;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hermes.board.automation.service.AutomationSyncService;
import com.hermes.board.memory.service.MemorySyncService;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.run.service.RunSyncService;
import com.hermes.board.skill.service.SkillSyncService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NodeSyncSchedulerTests {

  @Mock
  private NodeRepository nodeRepository;

  @Mock
  private NodeSyncService nodeSyncService;

  @Mock
  private RunSyncService runSyncService;

  @Mock
  private MemorySyncService memorySyncService;

  @Mock
  private SkillSyncService skillSyncService;

  @Mock
  private AutomationSyncService automationSyncService;

  @InjectMocks
  private NodeSyncScheduler nodeSyncScheduler;

  @Test
  void syncAllNodesContinuesWhenOneNodeFails() {
    Node failingNode = node(1L, true);
    Node healthyNode = node(2L, true);
    when(nodeRepository.findAll()).thenReturn(List.of(failingNode, healthyNode));
    doThrow(new IllegalStateException("boom")).when(nodeSyncService).syncNode(1L);

    assertDoesNotThrow(() -> nodeSyncScheduler.syncAllNodes());

    InOrder order = inOrder(nodeSyncService, runSyncService);
    order.verify(nodeSyncService).syncNode(1L);
    order.verify(nodeSyncService).syncNode(2L);
    order.verify(runSyncService).syncRunsForNode(2L);
    verify(runSyncService).syncRunsForNode(2L);
  }

  @Test
  void syncAllNodesRunsAllSyncsAfterRunSyncForHealthyEnabledNodes() {
    Node healthyNode = node(10L, true);
    when(nodeRepository.findAll()).thenReturn(List.of(healthyNode));

    nodeSyncScheduler.syncAllNodes();

    InOrder order = inOrder(nodeSyncService, runSyncService, memorySyncService, skillSyncService, automationSyncService);
    order.verify(nodeSyncService).syncNode(10L);
    order.verify(runSyncService).syncRunsForNode(10L);
    order.verify(memorySyncService).syncMemoryForNode(10L);
    order.verify(skillSyncService).syncSkillsForNode(10L);
    order.verify(automationSyncService).syncAutomationsForNode(10L);
  }

  private Node node(Long id, boolean enabled) {
    Node node = new Node();
    try {
      java.lang.reflect.Field idField = Node.class.getDeclaredField("id");
      idField.setAccessible(true);
      idField.set(node, id);
    } catch (ReflectiveOperationException exception) {
      throw new IllegalStateException(exception);
    }
    node.setEnabled(enabled);
    return node;
  }
}
