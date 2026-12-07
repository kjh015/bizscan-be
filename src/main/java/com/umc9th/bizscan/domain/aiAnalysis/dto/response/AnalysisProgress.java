package com.umc9th.bizscan.domain.aiAnalysis.dto.response;

import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisRequest;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import java.time.LocalDateTime;

/**
 * 서비스가 트랜잭션 안에서 분석 요청의 진행 상태를 담아 Facade에 넘긴다. API 응답은 {@link AnalysisStatusResponse}로 따로
 * 만든다.
 *
 * @param timedOut 진행 중인데 시간이 초과됐으면 true ({@link AnalysisRequest#isTimedOut})
 */
public record AnalysisProgress(AnalysisStatus status, String progressMessage, boolean timedOut) {

  public static AnalysisProgress of(AnalysisRequest request, LocalDateTime now) {
    return new AnalysisProgress(
        request.getStatus(), request.getProgressMessage(), request.isTimedOut(now));
  }
}
