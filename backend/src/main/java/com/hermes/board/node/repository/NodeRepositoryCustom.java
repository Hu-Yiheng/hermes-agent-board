package com.hermes.board.node.repository;

import com.hermes.board.node.domain.Node;
import java.util.Optional;

public interface NodeRepositoryCustom {

  Optional<Node> findDetailById(Long id);
}
