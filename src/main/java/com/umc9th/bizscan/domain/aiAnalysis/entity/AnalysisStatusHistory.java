package com.umc9th.bizscan.domain.aiAnalysis.entity;

import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * 분석 요청의 상태가 바뀐 시각을 한 행씩 기록한다. 단계별 소요 시간을 서버 시계 하나로 계산할 때 사용한다.
 *
 * <p>{@link AnalysisRequest#advanceTo}가 상태를 실제로 바꿀 때만 기록하므로 무시한 중복 콜백은 행을 남기지 않는다. 엔티티를 거치지 않고
 * UPDATE 한 문장으로 상태를 바꾸는 곳은 직접 저장한다. 분석을 다시 요청하면 이전 분석 요청과 함께 DB에서 지워진다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
    indexes =
        @Index(
            name = "idx_status_history_request_occurred",
            columnList = "analysis_request_id, occurred_at"))
public class AnalysisStatusHistory {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "analysis_request_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private AnalysisRequest analysisRequest;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 50)
  private AnalysisStatus status;

  @Column(nullable = false)
  private LocalDateTime occurredAt;

  private AnalysisStatusHistory(
      AnalysisRequest analysisRequest, AnalysisStatus status, LocalDateTime occurredAt) {
    this.analysisRequest = analysisRequest;
    this.status = status;
    this.occurredAt = occurredAt;
  }

  /** 분석 요청의 지금 상태를 {@code occurredAt}에 바뀐 것으로 기록한다 */
  public static AnalysisStatusHistory of(
      AnalysisRequest analysisRequest, LocalDateTime occurredAt) {
    return new AnalysisStatusHistory(analysisRequest, analysisRequest.getStatus(), occurredAt);
  }
}
