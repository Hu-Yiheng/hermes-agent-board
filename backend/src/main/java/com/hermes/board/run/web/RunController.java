package com.hermes.board.run.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/runs")
public class RunController {

  @GetMapping
  public List<RunSummaryResponse> listRuns() {
    return List.of();
  }

  @GetMapping("/{runId}")
  public RunDetailResponse getRun(@PathVariable Long runId) {
    return new RunDetailResponse(runId, "Run " + runId, "RUNNING", List.of("timeline placeholder"));
  }
}
