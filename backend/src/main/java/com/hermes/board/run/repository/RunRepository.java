package com.hermes.board.run.repository;

import com.hermes.board.run.domain.Run;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RunRepository extends JpaRepository<Run, Long>, JpaSpecificationExecutor<Run> {

  Optional<Run> findByProfileIdAndExternalRunId(Long profileId, String externalRunId);

  Optional<Run> findByExternalRunIdAndProfileNodeId(String externalRunId, Long nodeId);

  Optional<Run> findById(Long id);

  long countByUpdatedAtAfter(LocalDateTime updatedAt);

  java.util.List<Run> findAllByParentExternalRunIdOrderByStartedAtAsc(String parentExternalRunId);

  Optional<Run> findFirstByExternalRunId(String externalRunId);
}
