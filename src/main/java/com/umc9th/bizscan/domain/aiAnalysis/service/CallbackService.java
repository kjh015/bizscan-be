package com.umc9th.bizscan.domain.aiAnalysis.service;

import com.umc9th.bizscan.domain.aiAnalysis.converter.ActionPlanConverter;
import com.umc9th.bizscan.domain.aiAnalysis.converter.SwotConverter;
import com.umc9th.bizscan.domain.aiAnalysis.dto.request.ActionPlanCallbackReqDTO;
import com.umc9th.bizscan.domain.aiAnalysis.dto.request.CommonCallback;
import com.umc9th.bizscan.domain.aiAnalysis.dto.request.SwotCallbackReqDTO;
import com.umc9th.bizscan.domain.aiAnalysis.entity.*;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.enums.RelatedSwotType;
import com.umc9th.bizscan.domain.aiAnalysis.enums.TagType;
import com.umc9th.bizscan.domain.aiAnalysis.repository.*;
import com.umc9th.bizscan.global.apiPayload.code.ErrorCode;
import com.umc9th.bizscan.global.apiPayload.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 서버의 콜백을 받아 결과를 저장하고 분석 상태를 바꾼다.
 *
 * <p>AI 서버는 타임아웃·5xx면 같은 콜백을 다시 보내므로 같은 콜백이 여러 번, 동시에 올 수 있다. 분석이 폴링 시간 초과로 끝난 뒤에 늦게 올 수도 있다. 그래서 각
 * 메서드는 분석 요청 행을 잠그고 {@link AnalysisRequest#advanceTo}로 먼저 상태 변경을 시도한 뒤, 바뀐 경우에만 결과를 저장한다. 바뀌지 않으면
 * 이미 처리했거나 끝난 분석의 콜백이므로 저장하지 않고 정상 응답한다(4xx를 받으면 AI 서버가 fail 콜백을 보낸다).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallbackService {
  private final SwotRepository swotRepository;
  private final AnalysisRequestRepository analysisRequestRepository;
  private final ActionPlanRepository actionPlanRepository;
  private final ActionPlanTagRepository actionPlanTagRepository;
  private final ActionDetailRepository actionDetailRepository;

  /** 1차(SWOT_PROCESSING)·2차(ACTION_PLAN_PROCESSING) 콜백을 받는다. 2차는 캐치프레이즈와 SWOT을 저장한다 */
  @Transactional
  public void saveSwot(SwotCallbackReqDTO.SwotCallbackDTO request) {
    AnalysisRequest analysisRequest = lock(request.requestId());
    AnalysisStatus target = swotCallbackTarget(request.status());
    if (target == null) {
      log.info(
          "[saveSwot] 알 수 없는 상태의 콜백을 무시한다 - RequestId: {}, Incoming: {}",
          request.requestId(),
          request.status());
      return;
    }
    if (target == AnalysisStatus.ACTION_PLAN_PROCESSING && request.result() == null) {
      throw new GeneralException(ErrorCode.INVALID_CALLBACK_DATA);
    }
    if (!advance(analysisRequest, target)) {
      return;
    }
    if (target == AnalysisStatus.SWOT_PROCESSING) {
      return;
    }

    Analysis analysis = analysisRequest.getAnalysis();
    SwotCallbackReqDTO.SwotReqDTO result = request.result();
    analysis.updateCatchphrase(result.catchphrase().catchphrase());

    SwotCallbackReqDTO.SwotResult swot = result.swot();
    List<SwotCallbackReqDTO.SwotItem> swotItems =
        List.of(swot.strengths(), swot.weaknesses(), swot.opportunities(), swot.threats());
    for (SwotCallbackReqDTO.SwotItem item : swotItems) {
      swotRepository.save(SwotConverter.toSwot(item, analysis));
    }
  }

  /** 3차 콜백: 전략 선정 결과 저장 */
  @Transactional
  public void saveActionPlans(ActionPlanCallbackReqDTO.FinalSelectCallbackDTO request) {
    log.info(
        "[saveActionPlans] 3차 콜백 시작 - RequestId: {}, Selections Count: {}",
        request.requestId(),
        request.result().finalSelect().selections().size());

    AnalysisRequest analysisRequest = lock(request.requestId());
    if (!advance(analysisRequest, AnalysisStatus.ACTION_DETAIL_PROCESSING)) {
      return;
    }

    Analysis analysis = analysisRequest.getAnalysis();

    for (ActionPlanCallbackReqDTO.FinalSelect selection :
        request.result().finalSelect().selections()) {
      // Enum 변환
      RelatedSwotType swotType = RelatedSwotType.from(selection.related_swot());

      // ActionPlan 생성 및 저장
      ActionPlan actionPlan =
          actionPlanRepository.save(
              ActionPlanConverter.toActionPlan(selection, analysis, swotType));

      // 태그 생성 및 저장
      List<String> tags = selection.tags();
      for (int i = 0; i < tags.size(); i++) {
        TagType type = toTagType(i);
        String content = tags.get(i);
        actionPlanTagRepository.save(
            ActionPlanConverter.toActionPlanTag(content, actionPlan, type));
      }
      log.debug(
          "[saveActionPlans] ActionPlan 및 태그 저장 완료 - Plan ID: {}, Tags: {}",
          actionPlan.getId(),
          tags);
    }

    log.info(
        "[saveActionPlans] 3차 콜백 완료 - RequestId: {}, Next Status: {}",
        request.requestId(),
        analysisRequest.getStatus());
  }

  /** 4차 콜백: 상세 실행 계획 저장 */
  @Transactional
  public void saveActionDetails(ActionPlanCallbackReqDTO.ActionDetailCallbackDTO request) {
    log.info("[saveActionDetails] 4차 콜백 시작 - RequestId: {}", request.requestId());

    AnalysisRequest analysisRequest = lock(request.requestId());
    if (!advance(analysisRequest, AnalysisStatus.COMPLETED)) {
      return;
    }

    Analysis analysis = analysisRequest.getAnalysis();

    for (ActionPlanCallbackReqDTO.ActionPlan planDto : request.result().actionPlan().plans()) {
      ActionPlan actionPlan =
          actionPlanRepository
              .findByAnalysisAndAiRefId(analysis, planDto.id())
              .orElseThrow(
                  () -> {
                    log.warn(
                        "[saveActionDetails] ActionPlan을 찾을 수 없음 - AnalysisId: {}, RefId: {}",
                        analysis.getId(),
                        planDto.id());
                    return new GeneralException(ErrorCode.ACTION_PLAN_NOT_FOUND);
                  });

      // 세부 실행 계획 리스트 저장
      planDto
          .actionDetail()
          .forEach(
              detailDto ->
                  actionDetailRepository.save(
                      ActionPlanConverter.toActionDetail(detailDto, actionPlan)));
      log.debug(
          "[saveActionDetails] 세부 실행 계획 저장 완료 - ActionPlan ID: {}, Detail Count: {}",
          actionPlan.getId(),
          planDto.actionDetail().size());
    }

    log.info(
        "[saveActionDetails] 4차 콜백 완료 및 분석 종료 - RequestId: {}, Final Status: {}",
        request.requestId(),
        analysisRequest.getStatus());
  }

  // Util
  private TagType toTagType(int index) {
    return switch (index) {
      case 0 -> TagType.GOAL;
      case 1 -> TagType.DIFFICULTY;
      case 2 -> TagType.CATEGORY;
      default -> TagType.CATEGORY; // 범위를 벗어날 경우 기본값 혹은 예외 처리
    };
  }

  /** 실패 콜백을 받는다. 진행 중인 분석만 FAILED로 바꾸고, 이미 끝난 분석은 변경하지 않는다 */
  @Transactional
  public void failAnalysis(CommonCallback request) {
    AnalysisRequest analysisRequest = lock(request.requestId());
    if (!advance(analysisRequest, AnalysisStatus.FAILED)) {
      return;
    }
    log.warn(
        "[failAnalysis] AI 분석 실패 처리 완료 - RequestId: {}, Status: {}",
        request.requestId(),
        request.status());
  }

  /** 분석 요청 행을 잠그고 읽는다. 같은 분석의 다른 콜백은 이 트랜잭션이 끝날 때까지 기다린다 */
  private AnalysisRequest lock(String requestId) {
    return analysisRequestRepository
        .findByRequestIdForUpdate(requestId)
        .orElseThrow(
            () -> {
              log.error("[callback] AnalysisRequest 조회 실패 - RequestId: {}", requestId);
              return new GeneralException(ErrorCode.ANALYSIS_REQUEST_NOT_FOUND);
            });
  }

  /** 상태 변경을 시도하고, 변경하지 못하면 무시한 콜백으로 로그를 남기고 false를 반환한다 */
  private boolean advance(AnalysisRequest analysisRequest, AnalysisStatus target) {
    AnalysisStatus current = analysisRequest.getStatus();
    if (analysisRequest.advanceTo(target)) {
      return true;
    }
    log.info(
        "[callback] 이미 처리했거나 끝난 분석의 콜백을 무시한다 - RequestId: {}, Current: {}, Incoming: {}",
        analysisRequest.getRequestId(),
        current,
        target);
    return false;
  }

  /** 1·2차 콜백의 상태 문자열을 목표 상태로 바꾼다. 두 상태가 아니면 null을 반환한다 */
  private AnalysisStatus swotCallbackTarget(String status) {
    if ("SWOT_PROCESSING".equals(status)) {
      return AnalysisStatus.SWOT_PROCESSING;
    }
    if ("ACTION_PLAN_PROCESSING".equals(status)) {
      return AnalysisStatus.ACTION_PLAN_PROCESSING;
    }
    return null;
  }
}
