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
@Table(name = "run_event")
public class RunEvent {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "run_id", nullable = false)
  private Run run;

  @Column(name = "event_type", nullable = false, length = 64)
  private String eventType;

  @Column(name = "event_category", nullable = false, length = 32)
  private String eventCategory;

  @Column(name = "event_level", nullable = false, length = 16)
  private String eventLevel;

  @Column(nullable = false, length = 2000)
  private String message;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  public String getEventType() {
    return eventType;
  }

  public String getEventCategory() {
    return eventCategory;
  }

  public String getEventLevel() {
    return eventLevel;
  }

  public String getMessage() {
    return message;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setRun(Run run) {
    this.run = run;
  }

  public void setEventType(String eventType) {
    this.eventType = eventType;
  }

  public void setEventCategory(String eventCategory) {
    this.eventCategory = eventCategory;
  }

  public void setEventLevel(String eventLevel) {
    this.eventLevel = eventLevel;
  }

  public void setMessage(String message) {
    this.message = message;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }
}
