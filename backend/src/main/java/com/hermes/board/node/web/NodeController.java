package com.hermes.board.node.web;

import com.hermes.board.automation.service.AutomationSyncService;
import com.hermes.board.memory.service.MemorySyncService;
import com.hermes.board.node.service.NodeService;
import com.hermes.board.run.service.RunSyncService;
import com.hermes.board.skill.service.SkillSyncService;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/nodes")
public class NodeController {

  private final NodeService nodeService;
  private final RunSyncService runSyncService;
  private final MemorySyncService memorySyncService;
  private final SkillSyncService skillSyncService;
  private final AutomationSyncService automationSyncService;

  public NodeController(
    NodeService nodeService,
    RunSyncService runSyncService,
    MemorySyncService memorySyncService,
    SkillSyncService skillSyncService,
    AutomationSyncService automationSyncService
  ) {
    this.nodeService = nodeService;
    this.runSyncService = runSyncService;
    this.memorySyncService = memorySyncService;
    this.skillSyncService = skillSyncService;
    this.automationSyncService = automationSyncService;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public List<NodeResponse> list() {
    return nodeService.list();
  }

  @GetMapping("/{nodeId}")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public NodeResponse get(@PathVariable Long nodeId) {
    return nodeService.get(nodeId);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public NodeResponse create(@RequestBody @Valid CreateNodeRequest request) {
    return nodeService.create(request);
  }

  @PutMapping("/{nodeId}")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public NodeResponse update(@PathVariable Long nodeId, @RequestBody @Valid UpdateNodeRequest request) {
    return nodeService.update(nodeId, request);
  }

  @PostMapping("/{nodeId}/ping")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public NodePingResponse ping(@PathVariable Long nodeId) {
    return nodeService.ping(nodeId);
  }

  @PostMapping("/{nodeId}/sync-profiles")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public NodeSyncProfilesResponse syncProfiles(@PathVariable Long nodeId) {
    return nodeService.syncProfiles(nodeId);
  }

  @PostMapping("/{nodeId}/sync")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public Map<String, Object> syncAll(@PathVariable Long nodeId) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("nodeId", nodeId);

    record Step(String label, Runnable task) {
    }

    List<Step> steps = List.of(
      new Step("profiles", () -> nodeService.syncProfiles(nodeId)),
      new Step("runs", () -> runSyncService.syncRunsForNode(nodeId)),
      new Step("memory", () -> memorySyncService.syncMemoryForNode(nodeId)),
      new Step("skills", () -> skillSyncService.syncSkillsForNode(nodeId)),
      new Step("automations", () -> automationSyncService.syncAutomationsForNode(nodeId))
    );

    Map<String, Object> stages = new LinkedHashMap<>();
    for (Step step : steps) {
      try {
        step.task().run();
        stages.put(step.label(), "ok");
      } catch (RuntimeException exception) {
        stages.put(step.label(), "skipped: " + exception.getMessage());
      }
    }
    result.put("stages", stages);
    return result;
  }
}
