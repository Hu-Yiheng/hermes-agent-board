package com.hermes.board.memory.domain;

import com.hermes.board.node.domain.Profile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "memory_entry")
public class MemoryEntry {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "profile_id")
  private Profile profile;

  @Column(nullable = false, length = 4000)
  private String content;

  @Column(nullable = false, length = 32)
  private String status;

  @Column(nullable = false, length = 64)
  private String source;

  @Column(name = "source_key", nullable = false, length = 255)
  private String sourceKey;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  @Column(name = "hit_count_30d", nullable = false)
  private int hitCount30d;

  @Column(name = "usefulness_score", precision = 5, scale = 2)
  private BigDecimal usefulnessScore;

  @Column(name = "last_hit_at")
  private LocalDateTime lastHitAt;

  @Column(name = "is_pinned", nullable = false)
  private boolean pinned;

  @Column(name = "is_stale", nullable = false)
  private boolean stale;

  public Long getId() {
    return id;
  }

  public Profile getProfile() {
    return profile;
  }

  public void setProfile(Profile profile) {
    this.profile = profile;
  }

  public String getContent() {
    return content;
  }

  public void setContent(String content) {
    this.content = content;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public String getSource() {
    return source;
  }

  public void setSource(String source) {
    this.source = source;
  }

  public String getSourceKey() {
    return sourceKey;
  }

  public void setSourceKey(String sourceKey) {
    this.sourceKey = sourceKey;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public LocalDateTime getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(LocalDateTime updatedAt) {
    this.updatedAt = updatedAt;
  }

  public int getHitCount30d() {
    return hitCount30d;
  }

  public void setHitCount30d(int hitCount30d) {
    this.hitCount30d = hitCount30d;
  }

  public BigDecimal getUsefulnessScore() {
    return usefulnessScore;
  }

  public void setUsefulnessScore(BigDecimal usefulnessScore) {
    this.usefulnessScore = usefulnessScore;
  }

  public LocalDateTime getLastHitAt() {
    return lastHitAt;
  }

  public void setLastHitAt(LocalDateTime lastHitAt) {
    this.lastHitAt = lastHitAt;
  }

  public boolean isPinned() {
    return pinned;
  }

  public void setPinned(boolean pinned) {
    this.pinned = pinned;
  }

  public boolean isStale() {
    return stale;
  }

  public void setStale(boolean stale) {
    this.stale = stale;
  }
}
