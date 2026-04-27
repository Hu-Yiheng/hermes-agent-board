package com.hermes.board.run.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "run_score")
public class RunScore {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "run_id", nullable = false)
  private Long runId;

  @Column(nullable = false, length = 64)
  private String scorer;

  @Column(nullable = false, length = 64)
  private String metric;

  @Column(nullable = false, precision = 4, scale = 2)
  private BigDecimal score;

  @Column(length = 2000)
  private String comment;

  @Column(name = "external_eval_run_id", length = 128)
  private String externalEvalRunId;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  public Long getId() {
    return id;
  }

  public Long getRunId() {
    return runId;
  }

  public void setRunId(Long runId) {
    this.runId = runId;
  }

  public String getScorer() {
    return scorer;
  }

  public void setScorer(String scorer) {
    this.scorer = scorer;
  }

  public String getMetric() {
    return metric;
  }

  public void setMetric(String metric) {
    this.metric = metric;
  }

  public BigDecimal getScore() {
    return score;
  }

  public void setScore(BigDecimal score) {
    this.score = score;
  }

  public String getComment() {
    return comment;
  }

  public void setComment(String comment) {
    this.comment = comment;
  }

  public String getExternalEvalRunId() {
    return externalEvalRunId;
  }

  public void setExternalEvalRunId(String externalEvalRunId) {
    this.externalEvalRunId = externalEvalRunId;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }
}
