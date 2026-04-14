package com.hermes.board.node.web;

import com.hermes.board.node.service.NodeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/nodes")
public class NodeController {

  private final NodeService nodeService;

  public NodeController(NodeService nodeService) {
    this.nodeService = nodeService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public NodeResponse create(@RequestBody @Valid CreateNodeRequest request) {
    return nodeService.create(request);
  }
}
