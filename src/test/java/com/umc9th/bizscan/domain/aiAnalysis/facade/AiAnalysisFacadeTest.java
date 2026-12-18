package com.umc9th.bizscan.domain.aiAnalysis.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.umc9th.bizscan.domain.aiAnalysis.client.AiAnalysisClient;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.AnalysisProgress;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.AnalysisStatusResponse;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.service.AiAnalysisCommandService;
import com.umc9th.bizscan.domain.aiAnalysis.service.AiAnalysisQueryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AiAnalysisFacadeTest {

  private static final String REQUEST_ID = "request-id";

  @Mock private AiAnalysisQueryService aiAnalysisQueryService;
  @Mock private AiAnalysisCommandService aiAnalysisCommandService;
  @Mock private AiAnalysisClient aiAnalysisClient;
  @InjectMocks private AiAnalysisFacade aiAnalysisFacade;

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
                5000));
    verify(aiAnalysisCommandService, never()).failIfTimedOut(any());
  }

  private AnalysisProgress progress(AnalysisStatus status, boolean timedOut) {
    return new AnalysisProgress(status, status.getProgressMessage(), timedOut);
  }
}
