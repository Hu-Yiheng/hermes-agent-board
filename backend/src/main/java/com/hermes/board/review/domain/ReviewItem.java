package com.hermes.board.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "review_item")
public class ReviewItem {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "review_type", nullable = false, length = 64)
  private String reviewType;

  @Column(nullable = false, length = 32)
  private String status;

  @Column(length = 255)
  private String title;

  @Column(length = 1000)
  private String summary;

  @Column(name = "linked_run_id")
  private Long linkedRunId;

  @Column(name = "linked_memory_id")
  private Long linkedMemoryId;

  @Column(nullable = false, length = 4000)
  private String payload;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "resolved_at")
  private LocalDateTime resolvedAt;

  @Column(name = "resolution_note", length = 255)
  private String resolutionNote;

  public Long getId() {
    return id;
  }

  public String getReviewType() {
    return reviewType;
  }

  public void setReviewType(String reviewType) {
    this.reviewType = reviewType;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public String getSummary() {
    return summary;
  }

  public void setSummary(String summary) {
    this.summary = summary;
  }

  public Long getLinkedRunId() {
    return linkedRunId;
  }

  public void setLinkedRunId(Long linkedRunId) {
    this.linkedRunId = linkedRunId;
  }

  public Long getLinkedMemoryId() {
    return linkedMemoryId;
  }

  public void setLinkedMemoryId(Long linkedMemoryId) {
    this.linkedMemoryId = linkedMemoryId;
  }

  public String getPayload() {
    return payload;
  }

  public void setPayload(String payload) {
    this.payload = payload;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public LocalDateTime getResolvedAt() {
    return resolvedAt;
  }

  public void setResolvedAt(LocalDateTime resolvedAt) {
    this.resolvedAt = resolvedAt;
  }

  public String getResolutionNote() {
    return resolutionNote;
  }

  public void setResolutionNote(String resolutionNote) {
    this.resolutionNote = resolutionNote;
  }
}
