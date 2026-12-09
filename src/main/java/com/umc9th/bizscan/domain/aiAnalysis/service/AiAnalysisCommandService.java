package com.umc9th.bizscan.domain.aiAnalysis.service;

import com.umc9th.bizscan.domain.aiAnalysis.dto.request.AnalysisReqDTO;
import com.umc9th.bizscan.domain.aiAnalysis.dto.request.FastApiAnalysisRequest;
import com.umc9th.bizscan.domain.aiAnalysis.dto.response.AnalysisProgress;
import com.umc9th.bizscan.domain.aiAnalysis.entity.Analysis;
import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisRequest;
import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisStatusHistory;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRequestRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisStatusHistoryRepository;
import com.umc9th.bizscan.domain.store.entity.Store;
import com.umc9th.bizscan.domain.store.entity.StoreTag;
import com.umc9th.bizscan.domain.store.repository.StoreRepository;
import com.umc9th.bizscan.domain.store.repository.StoreTagRepository;
import com.umc9th.bizscan.global.apiPayload.code.ErrorCode;
import com.umc9th.bizscan.global.apiPayload.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 분석 요청을 DB에 저장한다. AI 서버는 호출하지 않는다.
 *
 * <p>{@code AiAnalysisFacade#analyzeStore}가 {@link #create}가 커밋된 뒤에 AI 서버를 호출하고, 실패하면 {@link
 * #markFailed}를 호출한다.
 */
@Service
@RequiredArgsConstructor
public class AiAnalysisCommandService {

  private final StoreRepository storeRepository;
  private final StoreTagRepository storeTagRepository;
  private final AnalysisRepository analysisRepository;
  private final AnalysisRequestRepository analysisRequestRepository;
  private final AnalysisStatusHistoryRepository analysisStatusHistoryRepository;

  @Value("${ai.callback.base-url}")
  private String callbackBaseUrl;

  /** 매장·소유자를 검사하고 분석과 분석 요청(REQUEST)을 저장한 뒤, AI 서버에 보낼 요청을 만들어 반환한다 */
  @Transactional
  public FastApiAnalysisRequest create(AnalysisReqDTO.AiAnalysisDTO dto, String email) {
    Long storeId = dto.storeId();
    Boolean retry = dto.retry();

    // 0. 매장 조회 (Spring에서만 DB 접근)
    Store store =
        storeRepository
            .findById(storeId)
            .orElseThrow(() -> new GeneralException(ErrorCode.STORE_NOT_FOUND));
    // 매장의 소유자 이메일과 현재 요청자의 이메일을 비교 (Store 엔티티에 Member 연관관계가 있다고 가정)
    if (!store.getMember().getEmail().equals(email)) {
      // 본인 매장이 아닌 경우 권한 에러 발생
      throw new GeneralException(ErrorCode.ANALYSIS_FORBIDDEN);
    }

    // 재시도 로직: 기존 분석 이력 체크 및 실패 시 삭제
    analysisRepository
        .findByStore(store)
        .ifPresent(
            existingAnalysis -> {
              // 해당 분석의 요청 상태 확인
              AnalysisRequest existingRequest =
                  analysisRequestRepository.findByAnalysis(existingAnalysis).orElse(null);

              if (existingRequest != null) {
                // 상태가 FAILED인 경우 || (완료 AND retry=True) 삭제 후 재시도
                if (existingRequest.getStatus() == AnalysisStatus.FAILED
                    || (existingRequest.getStatus() == AnalysisStatus.COMPLETED && retry)) {
                  // @OnDelete를 활용한 Bulk삭제
                  // JPA의 delete()는 @OnDelete와 상관없이 엔티티를 하나씩 조회 후 삭제하므로 N+1 발생
                  // @Query로 DB에 Delete 쿼리를 직접 날려 DB 레벨에서 단일 쿼리로 연쇄 삭제를 수행함
                  analysisRepository.deleteByIdBulk(existingAnalysis.getId());

                  store.deleteAnalysis();
                } else if (existingRequest.getStatus() == AnalysisStatus.COMPLETED) {
                  // 이미 분석이 완료된 경우
                  throw new GeneralException(ErrorCode.ANALYSIS_ALREADY_IN_COMPLETED);
                } else {
                  // 이미 분석이 진행 중인 경우
                  throw new GeneralException(ErrorCode.ANALYSIS_ALREADY_IN_PROGRESS);
                }
              }
            });

    List<StoreTag> storeTags = storeTagRepository.findAllByStoreFetchTag(store);

    // 1. requestId 생성
    String requestId = UUID.randomUUID().toString();

    // 추가: 분석 Entity 저장
    Analysis analysis = Analysis.builder().store(store).build();

    analysisRepository.save(analysis);

    // 2. 분석 요청 상태 저장 (REQUEST 이력도 함께 저장된다)
    analysisRequestRepository.save(AnalysisRequest.request(requestId, analysis));

    // 3. FastAPI 요청 DTO 생성 (지연 로딩되는 매장 정보를 읽으므로 트랜잭션 안에서 만든다)
    return toFastApiRequest(store, storeTags, requestId);
  }

  /** AI 서버 호출이 실패한 분석 요청을 FAILED로 저장한다 */
  @Transactional
  public void markFailed(String requestId) {
    analysisRequestRepository
        .findByRequestId(requestId)
        .ifPresent(request -> request.advanceTo(AnalysisStatus.FAILED));
  }

  /**
   * 시간이 초과된 분석 요청을 FAILED로 저장한다. 조회한 뒤에 콜백이 상태를 바꿨을 수 있으므로 엔티티를 읽고 바꾸지 않고 조건부 UPDATE로 바꾼다. 콜백이 행을
   * 잠그고 있으면 그 트랜잭션이 끝난 뒤의 상태로 판정한다. 엔티티를 거치지 않으므로 상태 이력은 여기서 직접 저장한다.
   */
  @Transactional
  public AnalysisProgress failIfTimedOut(String requestId) {
    LocalDateTime now = LocalDateTime.now();
    int failed =
        analysisRequestRepository.failIfInProgressAndCreatedBefore(
            requestId,
            AnalysisRequest.timeoutDeadline(now),
            AnalysisStatus.FAILED.getProgressMessage(),
            now);
    AnalysisRequest request =
        analysisRequestRepository
            .findByRequestId(requestId)
            .orElseThrow(() -> new GeneralException(ErrorCode.ANALYSIS_REQUEST_NOT_FOUND));
    if (failed > 0) {
      analysisStatusHistoryRepository.save(AnalysisStatusHistory.of(request, now));
    }
    return AnalysisProgress.of(request, now);
  }

  private FastApiAnalysisRequest toFastApiRequest(
      Store store, List<StoreTag> storeTags, String requestId) {
    // 1. Tag 엔티티 리스트를 FastAPI용 TagInfoRequest 리스트로 변환
    List<FastApiAnalysisRequest.TagInfoRequest> tagInfos =
        storeTags.stream()
            .map(
                st ->
                    FastApiAnalysisRequest.TagInfoRequest.builder()
                        .type(st.getTag().getType().getKorean()) // "분위기"
                        .name(st.getTag().getName().getKorean()) // "#뷰맛집"
                        .build())
            .toList();

    return FastApiAnalysisRequest.builder()
        // callback 식별용
        .requestId(requestId)
        .swotCallbackUrl(callbackBaseUrl + "/api/analysis/callback/swots")
        .actionPlanCallbackUrl(callbackBaseUrl + "/api/analysis/callback/action-plans")
        .actionDetailCallbackUrl(callbackBaseUrl + "/api/analysis/callback/action-details")
        .failCallbackUrl(callbackBaseUrl + "/api/analysis/callback/fail")

        // store 기본 정보
        .storeId(store.getId())
        .name(store.getName())
        .address(store.getAddress())

        // Enum → 한글 변환
        .category(store.getCategory().getKorean())
        .categoryDetail(store.getCategoryDetail().getKorean())
        .price(store.getPrice().getKorean())
        .target(store.getTarget().getKorean())
        .painPoint(store.getPainPoint().getKorean())

        // 기타
        .signature(store.getSignature())
        .tags(tagInfos)
        .build();
  }
}
