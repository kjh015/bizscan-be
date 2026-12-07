package com.umc9th.bizscan.domain.aiAnalysis.entity;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AnalysisRequestTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 12, 0);

  @ParameterizedTest(name = "{0}이고 생성 후 5분이 지나면 시간 초과다")
  @EnumSource(
      value = AnalysisStatus.class,
      names = {"COMPLETED", "FAILED"},
      mode = EnumSource.Mode.EXCLUDE)
  @DisplayName("진행 중인 분석은 생성 후 5분이 지나면 시간 초과다")
  void isTimedOutWhenInProgressAndOverFiveMinutes(AnalysisStatus status) {
    // given
    AnalysisRequest request = analysisRequest(status, NOW.minusMinutes(5).minusSeconds(1));

    // when & then
    assertThat(request.isTimedOut(NOW)).isTrue();
  }

  @ParameterizedTest(name = "{0}이면 생성 후 5분이 지나도 시간 초과가 아니다")
  @EnumSource(
      value = AnalysisStatus.class,
      names = {"COMPLETED", "FAILED"})
  @DisplayName("끝난 분석은 생성 후 5분이 지나도 시간 초과가 아니다")
  void isNotTimedOutWhenFinished(AnalysisStatus status) {
    // given
    AnalysisRequest request = analysisRequest(status, NOW.minusMinutes(10));

    // when & then
    assertThat(request.isTimedOut(NOW)).isFalse();
  }

  @Test
  @DisplayName("진행 중인 분석도 생성 후 5분이 지나지 않으면 시간 초과가 아니다")
  void isNotTimedOutWithinFiveMinutes() {
    // given
    AnalysisRequest request =
        analysisRequest(AnalysisStatus.ACTION_PLAN_PROCESSING, NOW.minusMinutes(5));

    // when & then
    assertThat(request.isTimedOut(NOW)).isFalse();
  }

  private AnalysisRequest analysisRequest(AnalysisStatus status, LocalDateTime createdAt) {
    return AnalysisRequest.builder()
        .requestId("request-id")
        .status(status)
        .progressMessage(status.getProgressMessage())
        .createdAt(createdAt)
        .build();
  }
}
