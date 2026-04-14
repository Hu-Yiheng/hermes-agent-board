package com.hermes.board.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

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

  @Column(nullable = false, length = 4000)
  private String payload;
}
