package com.hermes.board.analytics.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "metric_snapshot")
public class MetricSnapshot {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "metric_date", nullable = false)
  private LocalDate metricDate;

  @Column(name = "running_runs", nullable = false)
  private Integer runningRuns;

  @Column(name = "blocked_runs", nullable = false)
  private Integer blockedRuns;

  @Column(name = "success_rate", nullable = false, precision = 5, scale = 2)
  private BigDecimal successRate;

  @Column(name = "cost_usd", nullable = false, precision = 12, scale = 2)
  private BigDecimal costUsd;

  public Long getId() {
    return id;
  }

  public LocalDate getMetricDate() {
    return metricDate;
  }

  public void setMetricDate(LocalDate metricDate) {
    this.metricDate = metricDate;
  }

  public Integer getRunningRuns() {
    return runningRuns;
  }

  public void setRunningRuns(Integer runningRuns) {
    this.runningRuns = runningRuns;
  }

  public Integer getBlockedRuns() {
    return blockedRuns;
  }

  public void setBlockedRuns(Integer blockedRuns) {
    this.blockedRuns = blockedRuns;
  }

  public BigDecimal getSuccessRate() {
    return successRate;
  }

  public void setSuccessRate(BigDecimal successRate) {
    this.successRate = successRate;
  }

  public BigDecimal getCostUsd() {
    return costUsd;
  }

  public void setCostUsd(BigDecimal costUsd) {
    this.costUsd = costUsd;
  }
}
