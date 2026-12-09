package com.umc9th.bizscan.domain.aiAnalysis.facade;

import com.umc9th.bizscan.domain.aiAnalysis.client.AiAnalysisClient;
import com.umc9th.bizscan.domain.aiAnalysis.dto.request.AnalysisReqDTO;
import com.umc9th.bizscan.domain.aiAnalysis.dto.request.FastApiAnalysisRequest;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.AnalysisProgress;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.AnalysisRequestResponse;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.AnalysisResDTO;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.AnalysisStatusResponse;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.CatchphraseResponse;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.DiagnosisResponse;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.enums.SwotType;
import com.umc9th.bizscan.domain.aiAnalysis.metrics.AnalysisMetrics;
import com.umc9th.bizscan.domain.aiAnalysis.service.AiAnalysisCommandService;
import com.umc9th.bizscan.domain.aiAnalysis.service.AiAnalysisQueryService;
import com.umc9th.bizscan.global.apiPayload.code.ErrorCode;
import com.umc9th.bizscan.global.apiPayload.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * {@code AiAnalysisController}는 이 클래스만 호출한다. AI 서버의 콜백은 여기를 거치지 않고 {@code
 * AiAnalysisCallbackController}가 {@code CallbackService}를 직접 호출한다.
 *
 * <p>여기서는 트랜잭션을 열지 않고, 각 서비스 메서드가 따로 연다. 분석 요청과 폴링처럼 여러 단계로 이어지는 흐름은 여기서 조합하고, 결과 조회는 서비스에 그대로
 * 위임한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiAnalysisFacade {

  private final AiAnalysisQueryService aiAnalysisQueryService;
  private final AiAnalysisCommandService aiAnalysisCommandService;
  private final AiAnalysisClient aiAnalysisClient;
  private final AnalysisMetrics analysisMetrics;

  // ===== 분석 요청·상태 =====

  /**
   * AI 분석 요청 (프론트에서 최초 1회 호출) requestId 반환 → 프론트에서 폴링
   *
   * <p>분석 요청을 먼저 커밋하고 AI 서버를 호출한다. AI 서버는 요청을 받자마자 콜백을 보내므로, 트랜잭션 안에서 호출하면 콜백이 커밋되지 않은 분석 요청을 찾지
   * 못한다. AI 서버를 기다리는 동안 DB 커넥션을 점유하지 않게 하려는 이유도 있다. 호출이 실패하면 별도 트랜잭션으로 FAILED를 저장한다.
   */
  public AnalysisRequestResponse analyzeStore(AnalysisReqDTO.AiAnalysisDTO dto, String email) {
    FastApiAnalysisRequest fastApiRequest = aiAnalysisCommandService.create(dto, email);
    String requestId = fastApiRequest.getRequestId();

    try {
      aiAnalysisClient.requestAnalysis(fastApiRequest);
    } catch (RestClientException e) {
      log.warn("AI 분석 요청 실패 requestId={} cause={}", requestId, e.getClass().getSimpleName());
      aiAnalysisCommandService.markFailed(requestId);
      throw new GeneralException(ErrorCode.ANALYSIS_SERVER_ERROR);
    }

    return new AnalysisRequestResponse(requestId);
  }

  /**
   * 분석 상태를 조회한다(폴링 API). 진행 중인데 시간이 초과된 분석은 FAILED로 바꿔 반환한다. COMPLETED를 응답할 때는 완료 감지 지연을 메트릭으로
   * 기록한다. DB에는 쓰지 않으므로 폴링은 읽기 트랜잭션 하나로 끝난다.
   */
  public AnalysisStatusResponse getAnalysisStatus(String requestId) {
    AnalysisProgress progress = aiAnalysisQueryService.getAnalysisProgress(requestId);
    if (progress.timedOut()) {
      progress = aiAnalysisCommandService.failIfTimedOut(requestId);
    }
    if (progress.status() == AnalysisStatus.COMPLETED) {
      analysisMetrics.recordCompletionDetectDelay(progress.completedAt(), LocalDateTime.now());
    }
    return new AnalysisStatusResponse(
        progress.status(), progress.progressMessage(), calculatePoolingTime(progress.status()));
  }

  // ===== 분석 결과 조회 =====

  public CatchphraseResponse getLatestCatchphrase(Long storeId) {
    return aiAnalysisQueryService.getLatestCatchphrase(storeId);
  }

  public List<AnalysisResDTO.SwotDTO> getSwots(Long storeId) {
    return aiAnalysisQueryService.getSwots(storeId);
  }

  public DiagnosisResponse getDiagnosis(Long swotId) {
    return aiAnalysisQueryService.getDiagnosis(swotId);
  }

  public List<AnalysisResDTO.ActionPlanDTO> getActionPlans(Long storeId, SwotType swotType) {
    return aiAnalysisQueryService.getActionPlans(storeId, swotType);
  }

  public AnalysisResDTO.ActionPlanDetailDTO getActionPlanDetail(Long actionPlanId) {
    return aiAnalysisQueryService.getActionPlanDetail(actionPlanId);
  }

  /** pollingTime 계산 로직 */
  private int calculatePoolingTime(AnalysisStatus status) {
    return switch (status) {
      case REQUEST -> 2000; // 데이터 정제
      case SWOT_PROCESSING -> 5000; // SWOT 분석
      case ACTION_PLAN_PROCESSING -> 8000; // ActionPlan 생성
      case ACTION_DETAIL_PROCESSING -> 1500; // ActionDetail 생성
      case COMPLETED, FAILED -> 0; // 폴링 종료
    };
  }
}
