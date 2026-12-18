package com.umc9th.bizscan.domain.aiAnalysis.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.umc9th.bizscan.domain.aiAnalysis.client.AiAnalysisClient;
import com.umc9th.bizscan.domain.aiAnalysis.config.AnalysisPollingProperties;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.AnalysisProgress;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.AnalysisStatusResponse;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.metrics.AnalysisMetrics;
import com.umc9th.bizscan.domain.aiAnalysis.service.AiAnalysisCommandService;
import com.umc9th.bizscan.domain.aiAnalysis.service.AiAnalysisQueryService;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AiAnalysisFacadeTest {

  private static final String REQUEST_ID = "request-id";
  private static final int SWOT_PROCESSING_INTERVAL_MS = 5000;

  @Mock private AiAnalysisQueryService aiAnalysisQueryService;
  @Mock private AiAnalysisCommandService aiAnalysisCommandService;
  @Mock private AiAnalysisClient aiAnalysisClient;
  @Mock private AnalysisMetrics analysisMetrics;
  private AiAnalysisFacade aiAnalysisFacade;

  @BeforeEach
  void setUp() {
    AnalysisPollingProperties pollingProperties = new AnalysisPollingProperties();
    pollingProperties.setIntervalMs(
        new EnumMap<>(
            Map.of(
                AnalysisStatus.REQUEST, 2000,
                AnalysisStatus.SWOT_PROCESSING, SWOT_PROCESSING_INTERVAL_MS,
                AnalysisStatus.ACTION_PLAN_PROCESSING, 8000,
                AnalysisStatus.ACTION_DETAIL_PROCESSING, 1500)));
    aiAnalysisFacade =
        new AiAnalysisFacade(
            aiAnalysisQueryService,
            aiAnalysisCommandService,
            aiAnalysisClient,
            analysisMetrics,
            pollingProperties);
  }

  @Test
  @DisplayName("시간이 초과된 분석을 폴링하면 FAILED로 저장하고 폴링 간격 0으로 응답한다")
  void getAnalysisStatusFailsTimedOutAnalysis() {
    // given
    given(aiAnalysisQueryService.getAnalysisProgress(REQUEST_ID))
        .willReturn(progress(AnalysisStatus.SWOT_PROCESSING, true));
    given(aiAnalysisCommandService.failIfTimedOut(REQUEST_ID))
        .willReturn(progress(AnalysisStatus.FAILED, false));

    // when
    AnalysisStatusResponse response = aiAnalysisFacade.getAnalysisStatus(REQUEST_ID);

    // then
    assertThat(response)
        .usingRecursiveComparison()
        .isEqualTo(
            new AnalysisStatusResponse(
                AnalysisStatus.FAILED, AnalysisStatus.FAILED.getProgressMessage(), 0));
  }

  @Test
  @DisplayName("시간이 초과되지 않은 분석을 폴링하면 상태를 바꾸지 않고 단계별 폴링 간격으로 응답한다")
  void getAnalysisStatusDoesNotWriteWhenNotTimedOut() {
    // given
    given(aiAnalysisQueryService.getAnalysisProgress(REQUEST_ID))
        .willReturn(progress(AnalysisStatus.SWOT_PROCESSING, false));

    // when
    AnalysisStatusResponse response = aiAnalysisFacade.getAnalysisStatus(REQUEST_ID);

    // then
    assertThat(response)
        .usingRecursiveComparison()
        .isEqualTo(
            new AnalysisStatusResponse(
                AnalysisStatus.SWOT_PROCESSING,
                AnalysisStatus.SWOT_PROCESSING.getProgressMessage(),
                SWOT_PROCESSING_INTERVAL_MS));
    verify(aiAnalysisCommandService, never()).failIfTimedOut(any());
    verify(analysisMetrics, never()).recordCompletionDetectDelay(any(), any());
  }

  @Test
  @DisplayName("COMPLETED를 응답하면 완료 시각으로 완료 감지 지연을 기록한다")
  void getAnalysisStatusRecordsDetectDelayWhenCompleted() {
    // given
    LocalDateTime completedAt = LocalDateTime.of(2026, 12, 9, 12, 0);
    given(aiAnalysisQueryService.getAnalysisProgress(REQUEST_ID))
        .willReturn(
            new AnalysisProgress(
                AnalysisStatus.COMPLETED,
                AnalysisStatus.COMPLETED.getProgressMessage(),
                false,
                completedAt));

    // when
    aiAnalysisFacade.getAnalysisStatus(REQUEST_ID);

    // then
    verify(analysisMetrics).recordCompletionDetectDelay(eq(completedAt), any());
  }

  @Test
  @DisplayName("FAILED를 응답하면 완료 감지 지연을 기록하지 않는다")
  void getAnalysisStatusDoesNotRecordDetectDelayWhenFailed() {
    // given
    given(aiAnalysisQueryService.getAnalysisProgress(REQUEST_ID))
        .willReturn(progress(AnalysisStatus.FAILED, false));

    // when
    aiAnalysisFacade.getAnalysisStatus(REQUEST_ID);

    // then
    verify(analysisMetrics, never()).recordCompletionDetectDelay(any(), any());
  }

  private AnalysisProgress progress(AnalysisStatus status, boolean timedOut) {
    return new AnalysisProgress(status, status.getProgressMessage(), timedOut, null);
  }
}
