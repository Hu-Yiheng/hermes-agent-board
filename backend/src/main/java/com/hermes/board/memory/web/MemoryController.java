package com.hermes.board.memory.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/memory")
public class MemoryController {

  @GetMapping
  public List<Object> listMemoryEntries() {
    return List.of();
  }
}
