package com.hermes.board.node.repository;

import com.hermes.board.node.domain.Node;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class NodeRepositoryImpl implements NodeRepositoryCustom {

  private final EntityManager entityManager;

  public NodeRepositoryImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public Optional<Node> findDetailById(Long id) {
    return entityManager.createQuery(
        "select distinct n from Node n left join fetch n.profiles where n.id = :id",
        Node.class
      )
      .setParameter("id", id)
      .getResultStream()
      .findFirst();
  }
}
