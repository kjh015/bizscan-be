package com.umc9th.bizscan.domain.aiAnalysis.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.time.LocalDateTime;
import org.springframework.stereotype.Component;

/**
 * 분석 흐름의 측정값을 Micrometer에 기록한다. Prometheus는 {@code /actuator/prometheus}에서 수집한다.
 *
 * <p>완료 감지 지연은 분석이 COMPLETED로 바뀐 시각부터 폴링 API가 COMPLETED를 응답한 시각까지다. 클라이언트는 종료 상태를 받으면 폴링을 멈추므로 분석마다
 * 한 번 기록된다. 완료 뒤에 같은 분석을 다시 조회하면 그때도 기록된다.
 */
@Component
public class AnalysisMetrics {

  private final Timer completionDetectDelay;

  public AnalysisMetrics(MeterRegistry registry) {
    this.completionDetectDelay =
        Timer.builder("analysis.completion.detect.delay")
            .description("분석 완료 시각부터 폴링 API가 COMPLETED를 응답하기까지의 지연")
            .serviceLevelObjectives(
                Duration.ofMillis(100),
                Duration.ofMillis(250),
                Duration.ofMillis(500),
                Duration.ofMillis(750),
                Duration.ofSeconds(1),
                Duration.ofMillis(1500),
                Duration.ofSeconds(2),
                Duration.ofSeconds(3),
                Duration.ofSeconds(4),
                Duration.ofSeconds(5),
                Duration.ofSeconds(6),
                Duration.ofSeconds(8),
                Duration.ofSeconds(10),
                Duration.ofSeconds(15),
                Duration.ofSeconds(20),
                Duration.ofSeconds(30),
                Duration.ofSeconds(60))
            .register(registry);
  }

  /** 완료 시각이 없는 분석(이 기록을 도입하기 전에 끝난 분석 등)은 기록하지 않는다 */
  public void recordCompletionDetectDelay(LocalDateTime completedAt, LocalDateTime respondedAt) {
    if (completedAt == null) {
      return;
    }
    completionDetectDelay.record(Duration.between(completedAt, respondedAt));
  }
}
