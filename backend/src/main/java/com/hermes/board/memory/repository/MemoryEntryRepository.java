package com.hermes.board.memory.repository;

import com.hermes.board.memory.domain.MemoryEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemoryEntryRepository extends JpaRepository<MemoryEntry, Long> {

  List<MemoryEntry> findAllByOrderByUpdatedAtDesc();
}
