package com.umc9th.bizscan.testsupport.fixture;

import com.umc9th.bizscan.domain.aiAnalysis.entity.Analysis;
import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisRequest;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.store.entity.Store;
import java.util.UUID;

/**
 * 분석·분석 요청 픽스처. 저장하지 않은 엔티티를 반환한다.
 *
 * <p>{@code AiAnalysisCommandService#create}가 FastAPI를 호출하기 직전까지 저장하는 것과 같은 모양이다. 저장 순서는 회원 → 매장 →
 * 분석 → 분석 요청이다.
 */
public final class AnalysisFixture {

  private AnalysisFixture() {}

  public static Analysis analysis(Store store) {
    return Analysis.builder().store(store).build();
  }

  /** 새 requestId(UUID)를 가진 분석 요청 */
  public static AnalysisRequest analysisRequest(Analysis analysis, AnalysisStatus status) {
    return AnalysisRequest.builder()
        .requestId(UUID.randomUUID().toString())
        .analysis(analysis)
        .status(status)
        .progressMessage(status.getProgressMessage())
        .build();
  }
}
