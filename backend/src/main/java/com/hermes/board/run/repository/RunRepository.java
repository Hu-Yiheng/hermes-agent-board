package com.hermes.board.run.repository;

import com.hermes.board.run.domain.Run;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RunRepository extends JpaRepository<Run, Long> {
}
