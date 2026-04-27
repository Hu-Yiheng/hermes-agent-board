package com.hermes.board.run.repository;

import com.hermes.board.run.domain.RunScore;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RunScoreRepository extends JpaRepository<RunScore, Long> {

  List<RunScore> findAllByRunIdOrderByCreatedAtDesc(Long runId);
}
