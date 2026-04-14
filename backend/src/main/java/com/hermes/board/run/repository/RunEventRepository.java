package com.hermes.board.run.repository;

import com.hermes.board.run.domain.Run;
import com.hermes.board.run.domain.RunEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RunEventRepository extends JpaRepository<RunEvent, Long> {

  void deleteAllByRun(Run run);

  List<RunEvent> findAllByRunOrderByCreatedAtAsc(Run run);
}
