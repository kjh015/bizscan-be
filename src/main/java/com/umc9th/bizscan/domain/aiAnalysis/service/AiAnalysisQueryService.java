package com.umc9th.bizscan.domain.aiAnalysis.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.*;
import com.umc9th.bizscan.domain.aiAnalysis.entity.*;
import com.umc9th.bizscan.domain.aiAnalysis.enums.RelatedSwotType;
import com.umc9th.bizscan.domain.aiAnalysis.enums.SwotType;
import com.umc9th.bizscan.domain.aiAnalysis.repository.ActionPlanRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRequestRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.SwotRepository;
import com.umc9th.bizscan.global.apiPayload.code.ErrorCode;
import com.umc9th.bizscan.global.apiPayload.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiAnalysisQueryService {

  private final SwotRepository swotRepository;
  private final ActionPlanRepository actionPlanRepository;
  private final AnalysisRequestRepository analysisRequestRepository;
  private final AnalysisRepository analysisRepository;
  private final ObjectMapper objectMapper;

  private final Environment env;

  /** 폴링할 때 분석 진행 상태를 조회한다. 시간이 초과됐는지만 알려주고 상태는 바꾸지 않는다 */
  public AnalysisProgress getAnalysisProgress(String requestId) {
    AnalysisRequest request =
        analysisRequestRepository
            .findByRequestId(requestId)
            .orElseThrow(() -> new GeneralException(ErrorCode.ANALYSIS_REQUEST_NOT_FOUND));
    return AnalysisProgress.of(request, LocalDateTime.now());
  }

  /** ai 캐치프레이즈 badge */
  public CatchphraseResponse getLatestCatchphrase(Long storeId) {
    Analysis analysis =
        analysisRepository
            .findByStoreId(storeId)
            .orElseThrow(() -> new GeneralException(ErrorCode.ANALYSIS_NOT_FOUND));

    return new CatchphraseResponse(analysis.getCatchphrase());
  }

  public List<AnalysisResDTO.SwotDTO> getSwots(Long storeId) {
    Analysis analysis =
        analysisRepository
            .findByStoreIdWithSwot(storeId)
            .orElseThrow(() -> new GeneralException(ErrorCode.ANALYSIS_NOT_FOUND));

    return analysis.getSwots().stream().map(AnalysisResDTO.SwotDTO::of).toList();
  }

  public DiagnosisResponse getDiagnosis(Long swotId) {
    Swot swot =
        swotRepository
            .findById(swotId)
            .orElseThrow(() -> new GeneralException(ErrorCode.SWOT_NOT_FOUND));

    return new DiagnosisResponse(swot.getDiagnosis());
  }

  public List<AnalysisResDTO.ActionPlanDTO> getActionPlans(Long storeId, SwotType swotType) {
    // BatchSize 적용 (N+1 및 MultipleBagFetchException 문제 방지)
    Analysis analysis =
        analysisRepository
            .findByStoreId(storeId)
            .orElseThrow(() -> new GeneralException(ErrorCode.ANALYSIS_NOT_FOUND));

    // 1. 해당 분석의 모든 ActionPlan을 스트림으로 변환
    Stream<ActionPlan> planStream = analysis.getActionPlans().stream();

    // 2. 필터 타입이 들어온 경우 필터링 수행
    if (swotType != null) {
      // S를 넣으면 [SO, ST] 리스트가 나옴
      List<RelatedSwotType> targetTypes = RelatedSwotType.findAllByComponent(swotType);

      // ActionPlan의 swotType이 targetTypes에 포함되는 것만 남김
      planStream = planStream.filter(plan -> targetTypes.contains(plan.getRelatedSwot()));
    }

    return planStream.map(AnalysisResDTO.ActionPlanDTO::of).toList();
  }

  public AnalysisResDTO.ActionPlanDetailDTO getActionPlanDetail(Long actionPlanId) {
    // BatchSize 적용
    ActionPlan actionPlan =
        actionPlanRepository
            .findById(actionPlanId)
            .orElseThrow(() -> new GeneralException(ErrorCode.ACTION_PLAN_NOT_FOUND));

    List<AnalysisResDTO.ActionDetailDTO> details =
        actionPlan.getDetails().stream().map(AnalysisResDTO.ActionDetailDTO::of).toList();

    return AnalysisResDTO.ActionPlanDetailDTO.of(actionPlan, details);
  }

  // Utils

  private String buildCallbackUrl(String path) {
    return UriComponentsBuilder.fromHttpUrl(env.getProperty("ai.callback.base-url"))
        .path(env.getProperty(path))
        .toUriString();
  }
}
