package com.hermes.board.run.repository;

import com.hermes.board.run.domain.Run;
import com.hermes.board.run.domain.RunCheckpoint;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RunCheckpointRepository extends JpaRepository<RunCheckpoint, Long> {

  void deleteAllByRun(Run run);

  List<RunCheckpoint> findAllByRunOrderByCreatedAtAsc(Run run);

  Optional<RunCheckpoint> findByRunAndExternalCheckpointId(Run run, String externalCheckpointId);
}
