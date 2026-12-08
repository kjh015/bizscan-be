package com.umc9th.bizscan.domain.aiAnalysis.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 분석 진행 상태. 진행 단계는 {@code step}이 커지는 순서로만 나아간다.
 *
 * <p>{@link #COMPLETED}와 {@link #FAILED}는 종료 상태다. {@link #FAILED}는 어느 진행 단계에서든 갈 수 있으므로 단계 순서에 넣지
 * 않는다.
 */
@Getter
@RequiredArgsConstructor
public enum AnalysisStatus {
  REQUEST(0, "매장 데이터를 분석 중입니다."), // 분석 요청 직후 (초반)
  SWOT_PROCESSING(1, "분석을 진행 중입니다."), // SWOT 생성 중
  ACTION_PLAN_PROCESSING(2, "실행 전략을 생성 중입니다."), // ActionPlan 생성 중
  ACTION_DETAIL_PROCESSING(3, "마무리 작업을 진행 중입니다."), // ActionDetail 생성 중
  COMPLETED(4, "완료되었습니다."),
  FAILED(-1, "분석에 실패했습니다.");

  private final int step;
  private final String progressMessage;

  /** 분석이 끝나 더 바뀌지 않는 상태면 true를 돌려준다 */
  public boolean isTerminal() {
    return this == COMPLETED || this == FAILED;
  }

  /** 진행 단계가 {@code other}보다 뒤면 true를 돌려준다. {@link #FAILED}는 어느 단계보다도 뒤가 아니다 */
  public boolean isAfter(AnalysisStatus other) {
    return this != FAILED && other != FAILED && step > other.step;
  }
}
