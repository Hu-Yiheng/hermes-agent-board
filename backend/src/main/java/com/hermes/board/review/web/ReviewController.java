package com.hermes.board.review.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/review")
public class ReviewController {

  @GetMapping
  public List<Object> listReviewItems() {
    return List.of();
  }
}
