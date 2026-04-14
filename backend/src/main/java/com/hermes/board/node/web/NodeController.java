package com.hermes.board.node.web;

import com.hermes.board.node.service.NodeService;
import jakarta.validation.Valid;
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
import java.util.List;

@RestController
@RequestMapping("/api/nodes")
public class NodeController {

  private final NodeService nodeService;

  public NodeController(NodeService nodeService) {
    this.nodeService = nodeService;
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
}
