package com.hermes.board.board.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "work_item")
public class WorkItem {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "item_type", nullable = false, length = 64)
  private String itemType;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(nullable = false, length = 32)
  private String status;
}
