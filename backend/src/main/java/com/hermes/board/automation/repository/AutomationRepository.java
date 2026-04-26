package com.hermes.board.automation.repository;

import com.hermes.board.automation.domain.Automation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AutomationRepository extends JpaRepository<Automation, Long> {

  Optional<Automation> findByProfileIdAndExternalJobId(Long profileId, String externalJobId);

  List<Automation> findAllByOrderByUpdatedAtDesc();

  List<Automation> findAllByProfileIdOrderByUpdatedAtDesc(Long profileId);
}
