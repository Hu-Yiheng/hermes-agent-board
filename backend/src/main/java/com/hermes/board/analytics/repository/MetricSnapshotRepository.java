package com.hermes.board.analytics.repository;

import com.hermes.board.analytics.domain.MetricSnapshot;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MetricSnapshotRepository extends JpaRepository<MetricSnapshot, Long> {

  Optional<MetricSnapshot> findByMetricDate(LocalDate metricDate);

  List<MetricSnapshot> findTop7ByOrderByMetricDateDesc();

  List<MetricSnapshot> findAllByMetricDateGreaterThanEqualOrderByMetricDateAsc(LocalDate from);
}
