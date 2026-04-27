package com.hermes.board.run.web;

import com.hermes.board.auth.service.UserPrincipal;
import com.hermes.board.run.domain.RunScore;
import com.hermes.board.run.repository.RunScoreRepository;
import com.hermes.board.run.service.RunEvaluatorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/runs/{runId}")
public class RunScoreController {

  private final RunEvaluatorService evaluatorService;
  private final RunScoreRepository runScoreRepository;

  public RunScoreController(RunEvaluatorService evaluatorService, RunScoreRepository runScoreRepository) {
    this.evaluatorService = evaluatorService;
    this.runScoreRepository = runScoreRepository;
  }

  @GetMapping("/scores")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  @Transactional(readOnly = true)
  public List<RunScoreResponse> list(@PathVariable Long runId) {
    return runScoreRepository.findAllByRunIdOrderByCreatedAtDesc(runId).stream()
      .map(this::toResponse)
      .toList();
  }

  @PostMapping("/score")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  public RunScoreResponse score(
    @PathVariable Long runId,
    @RequestBody @Valid ScoreRequest request,
    @AuthenticationPrincipal UserPrincipal principal
  ) {
    String scorer = principal == null ? null : principal.username();
    RunScore saved = evaluatorService.manualScore(
      runId, request.score(), request.metric(), request.comment(), scorer
    );
    return toResponse(saved);
  }

  @PostMapping("/evaluate")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  public RunScoreResponse evaluate(
    @PathVariable Long runId,
    @RequestParam(defaultValue = "relevance") String metric
  ) {
    return toResponse(evaluatorService.llmJudge(runId, metric));
  }

  @GetMapping("/score/metrics")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  public Map<String, Object> metrics(@PathVariable Long runId) {
    return Map.of("supported", evaluatorService.supportedMetrics());
  }

  private RunScoreResponse toResponse(RunScore row) {
    return new RunScoreResponse(
      row.getId(),
      row.getRunId(),
      row.getScorer(),
      row.getMetric(),
      row.getScore(),
      row.getComment(),
      row.getExternalEvalRunId(),
      row.getCreatedAt()
    );
  }

  public record ScoreRequest(
    @NotNull @DecimalMin("0.0") @DecimalMax("5.0") BigDecimal score,
    String metric,
    String comment
  ) {
  }

  public record RunScoreResponse(
    Long id,
    Long runId,
    String scorer,
    String metric,
    BigDecimal score,
    String comment,
    String externalEvalRunId,
    LocalDateTime createdAt
  ) {
  }
}
