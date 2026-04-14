package com.hermes.board.node.repository;

import com.hermes.board.node.domain.Node;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NodeRepository extends JpaRepository<Node, Long> {
}
