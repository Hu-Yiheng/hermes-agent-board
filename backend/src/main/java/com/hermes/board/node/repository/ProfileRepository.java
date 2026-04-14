package com.hermes.board.node.repository;

import com.hermes.board.node.domain.Profile;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileRepository extends JpaRepository<Profile, Long> {

  Optional<Profile> findByNodeIdAndProfileKey(Long nodeId, String profileKey);

  List<Profile> findAllByNodeIdOrderByDisplayNameAsc(Long nodeId);
}
