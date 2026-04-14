package com.hermes.board.run.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "run_checkpoint")
public class RunCheckpoint {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "run_id", nullable = false)
  private Run run;

  @Column(name = "external_checkpoint_id", nullable = false, length = 128)
  private String externalCheckpointId;

  @Column(name = "created_at")
  private LocalDateTime createdAt;

  @Column(nullable = false, length = 1000)
  private String summary;

  public Long getId() {
    return id;
  }

  public void setRun(Run run) {
    this.run = run;
  }

  public void setExternalCheckpointId(String externalCheckpointId) {
    this.externalCheckpointId = externalCheckpointId;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public void setSummary(String summary) {
    this.summary = summary;
  }

  public String getExternalCheckpointId() {
    return externalCheckpointId;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public String getSummary() {
    return summary;
  }
}
