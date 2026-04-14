package com.hermes.board.board.web;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/board")
public class BoardController {

  @GetMapping
  public Map<String, Object> board() {
    return Map.of("columns", List.of("inbox", "running", "blocked", "needs_review", "promote", "done"));
  }
}
