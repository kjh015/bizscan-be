package com.umc9th.bizscan.domain.aiAnalysis.entity;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

  @ParameterizedTest(name = "{0}에서 {1}(으)로 바꾸면 {2}")
  @CsvSource({
    "REQUEST, SWOT_PROCESSING, true",
    "REQUEST, ACTION_PLAN_PROCESSING, true",
    "SWOT_PROCESSING, ACTION_PLAN_PROCESSING, true",
    "ACTION_PLAN_PROCESSING, ACTION_DETAIL_PROCESSING, true",
    "ACTION_DETAIL_PROCESSING, COMPLETED, true",
    "REQUEST, FAILED, true",
    "ACTION_DETAIL_PROCESSING, FAILED, true",
    "SWOT_PROCESSING, SWOT_PROCESSING, false",
    "ACTION_DETAIL_PROCESSING, ACTION_DETAIL_PROCESSING, false",
    "ACTION_DETAIL_PROCESSING, ACTION_PLAN_PROCESSING, false",
    "ACTION_PLAN_PROCESSING, REQUEST, false",
    "COMPLETED, FAILED, false",
    "COMPLETED, COMPLETED, false",
    "FAILED, COMPLETED, false",
    "FAILED, SWOT_PROCESSING, false",
    "FAILED, FAILED, false"
  })
  @DisplayName("진행 중인 분석은 뒤 단계나 FAILED로만 바뀌고, 끝난 분석은 바뀌지 않는다")
  void advanceToChangesStatusOnlyForward(
      AnalysisStatus current, AnalysisStatus target, boolean changed) {
    // given
    AnalysisRequest request = analysisRequest(current, NOW);

    // when
    boolean result = request.advanceTo(target);

    // then
    assertThat(result).isEqualTo(changed);
    assertThat(request.getStatus()).isEqualTo(changed ? target : current);
    assertThat(request.getProgressMessage())
        .isEqualTo((changed ? target : current).getProgressMessage());
  }

  @Test
  @DisplayName("COMPLETED로 바뀌면 완료 시각이 기록된다")
  void advanceToCompletedRecordsCompletedAt() {
    // given
    AnalysisRequest request = analysisRequest(AnalysisStatus.ACTION_DETAIL_PROCESSING, NOW);
    LocalDateTime before = LocalDateTime.now();

    // when
    request.advanceTo(AnalysisStatus.COMPLETED);

    // then
    assertThat(request.getCompletedAt()).isAfterOrEqualTo(before);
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
