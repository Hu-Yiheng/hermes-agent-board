package com.hermes.board.memory.web;

import com.hermes.board.memory.domain.MemoryEntry;
import com.hermes.board.memory.repository.MemoryEntryRepository;
import com.hermes.board.review.repository.ReviewItemRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/memory")
public class MemoryController {

  private final MemoryEntryRepository memoryEntryRepository;
  private final ReviewItemRepository reviewItemRepository;

  public MemoryController(MemoryEntryRepository memoryEntryRepository, ReviewItemRepository reviewItemRepository) {
    this.memoryEntryRepository = memoryEntryRepository;
    this.reviewItemRepository = reviewItemRepository;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER')")
  @Transactional(readOnly = true)
  public List<MemoryEntryResponse> listMemoryEntries(@RequestParam(required = false) String status) {
    String filter = status == null || status.isBlank() ? null : status.trim().toUpperCase();
    return memoryEntryRepository.findAllByOrderByUpdatedAtDesc().stream()
      .filter(entry -> filter == null || filter.equals(entry.getStatus()))
      .map(this::toResponse)
      .toList();
  }

  @PatchMapping("/{memoryId}")
  @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER')")
  @Transactional
  public MemoryEntryResponse update(@PathVariable Long memoryId, @RequestBody UpdateMemoryEntryRequest request) {
    MemoryEntry memoryEntry = memoryEntryRepository.findById(memoryId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Memory entry not found"));

    if (request.content() != null && !request.content().isBlank()) {
      memoryEntry.setContent(request.content());
    }
    if (request.status() != null && !request.status().isBlank()) {
      memoryEntry.setStatus(request.status().toUpperCase());
    }
    if (request.pinned() != null) {
      memoryEntry.setPinned(request.pinned());
    }
    memoryEntry.setUpdatedAt(LocalDateTime.now());

    if (!"CONFLICT".equalsIgnoreCase(memoryEntry.getStatus())) {
      reviewItemRepository.findByReviewTypeAndLinkedMemoryId("MEMORY_CONFLICT", memoryId)
        .ifPresent(reviewItem -> {
          reviewItem.setStatus("APPROVED");
          reviewItem.setResolvedAt(LocalDateTime.now());
          reviewItemRepository.save(reviewItem);
        });
    }

    return toResponse(memoryEntryRepository.save(memoryEntry));
  }

  @PostMapping("/{memoryId}/archive")
  @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER')")
  public MemoryEntryResponse archive(@PathVariable Long memoryId) {
    return update(memoryId, new UpdateMemoryEntryRequest(null, "ARCHIVED", null));
  }

  @PostMapping("/{memoryId}/pin")
  @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER')")
  public MemoryEntryResponse pin(@PathVariable Long memoryId) {
    return update(memoryId, new UpdateMemoryEntryRequest(null, null, true));
  }

  @PostMapping("/{memoryId}/unpin")
  @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER')")
  public MemoryEntryResponse unpin(@PathVariable Long memoryId) {
    return update(memoryId, new UpdateMemoryEntryRequest(null, null, false));
  }

  private MemoryEntryResponse toResponse(MemoryEntry memoryEntry) {
    return new MemoryEntryResponse(
      memoryEntry.getId(),
      memoryEntry.getProfile() != null ? memoryEntry.getProfile().getId() : null,
      memoryEntry.getProfile() != null ? memoryEntry.getProfile().getDisplayName() : null,
      memoryEntry.getContent(),
      memoryEntry.getStatus(),
      memoryEntry.getSource(),
      memoryEntry.getHitCount30d(),
      memoryEntry.getUsefulnessScore(),
      memoryEntry.getLastHitAt(),
      memoryEntry.isPinned(),
      memoryEntry.isStale(),
      memoryEntry.getUpdatedAt()
    );
  }
}
