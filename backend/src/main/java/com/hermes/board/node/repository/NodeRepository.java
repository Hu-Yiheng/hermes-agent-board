package com.hermes.board.node.repository;

import com.hermes.board.node.domain.Node;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NodeRepository extends JpaRepository<Node, Long>, NodeRepositoryCustom {

  List<Node> findAllByOrderByNameAsc();
}
