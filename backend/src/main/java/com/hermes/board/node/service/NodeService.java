package com.hermes.board.node.service;

import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.NodeStatus;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.web.CreateNodeRequest;
import com.hermes.board.node.web.NodeResponse;
import org.springframework.stereotype.Service;

@Service
public class NodeService {

  private final NodeRepository nodeRepository;

  public NodeService(NodeRepository nodeRepository) {
    this.nodeRepository = nodeRepository;
  }

  public NodeResponse create(CreateNodeRequest request) {
    Node node = new Node();
    node.setName(request.name());
    node.setBaseUrl(request.baseUrl());
    node.setAccessToken(request.accessToken());
    node.setStatus(NodeStatus.UNKNOWN);

    Node saved = nodeRepository.save(node);
    return new NodeResponse(saved.getId(), saved.getName(), saved.getBaseUrl(), saved.getStatus().name(), saved.getLastSyncedAt());
  }
}
