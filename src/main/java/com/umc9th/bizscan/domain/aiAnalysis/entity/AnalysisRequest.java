package com.umc9th.bizscan.domain.aiAnalysis.entity;

import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@SuperBuilder
public class AnalysisRequest extends BaseEntity {

  /** 진행 중인 분석이 이 시간(분)을 넘기면 실패로 간주한다. 폴링할 때 확인한다 */
  public static final long TIMEOUT_MINUTES = 5;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  // 프론트에서 들고 다닐 ID (폴링용)
  @Column(nullable = false, unique = true)
  private String requestId;

  // 어떤 분석인지
  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "analysis_id")
  @OnDelete(action = OnDeleteAction.CASCADE)
  private Analysis analysis;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 50)
  private AnalysisStatus status;

  // 진행 중 메시지 (폴링 응답용)
  @Column(length = 255)
  private String progressMessage;

  // 완료 시간
  private LocalDateTime completedAt;

  /**
   * 상태가 바뀐 이력이다. {@link #advanceTo}와 {@link #request}가 행을 추가하고, 분석 요청을 저장하거나 트랜잭션이 끝날 때 함께 저장된다.
   * 추가만 하므로 기존 이력을 읽어 오지 않는다.
   */
  @Getter(AccessLevel.NONE)
  @Builder.Default
  @OneToMany(mappedBy = "analysisRequest", cascade = CascadeType.PERSIST)
  private List<AnalysisStatusHistory> statusHistories = new ArrayList<>();

  /** REQUEST 상태의 분석 요청을 만들고 그 상태를 첫 이력으로 기록한다 */
  public static AnalysisRequest request(String requestId, Analysis analysis) {
    AnalysisRequest request =
        AnalysisRequest.builder()
            .requestId(requestId)
            .analysis(analysis)
            .status(AnalysisStatus.REQUEST)
            .progressMessage(AnalysisStatus.REQUEST.getProgressMessage())
            .build();
    request.recordStatus(LocalDateTime.now());
    return request;
  }

  // ===== 상태 전이 메서드 =====

  //  public void updateProgress(String message) {
  //    this.progressMessage = message;
  //  }
  //
  //  public void complete(String catchphrase) {
  //    this.status = AnalysisStatus.COMPLETED;
  //    this.completedAt = LocalDateTime.now();
  //    this.progressMessage = null;
  //  }

  /**
   * 상태를 {@code target}으로 바꾸고, 실제로 바꿨으면 이력을 기록하고 true를 반환한다. 같은 콜백이 다시 오거나 늦게 와도 상태가 되돌아가지 않도록 상태
   * 변경은 모두 이 메서드로 한다. 바꾸지 않았으면 이력도 남기지 않는다.
   *
   * <ul>
   *   <li>이미 끝난 분석(COMPLETED, FAILED)이면 바꾸지 않는다
   *   <li>진행 중이면 FAILED로는 언제든 바꾼다
   *   <li>진행 중이면 지금보다 뒤 단계로만 바꾼다. 같거나 앞 단계는 이미 처리한 콜백으로 간주한다. 단계를 건너뛰는 것은 허용한다(1차 콜백은 데이터가 없어 유실되어도
   *       된다)
   * </ul>
   */
  public boolean advanceTo(AnalysisStatus target) {
    if (status.isTerminal()) {
      return false;
    }
    if (target != AnalysisStatus.FAILED && !target.isAfter(status)) {
      return false;
    }
    LocalDateTime now = LocalDateTime.now();
    this.status = target;
    this.progressMessage = target.getProgressMessage();
    if (target == AnalysisStatus.COMPLETED) {
      this.completedAt = now;
    }
    recordStatus(now);
    return true;
  }

  private void recordStatus(LocalDateTime occurredAt) {
    statusHistories.add(AnalysisStatusHistory.of(this, occurredAt));
  }

  /** 진행 중인데 생성 후 {@link #TIMEOUT_MINUTES}분이 지났으면 true를 반환한다. AI 서버의 콜백이 끊긴 분석은 이 기준으로 정리한다 */
  public boolean isTimedOut(LocalDateTime now) {
    return !status.isTerminal() && getCreatedAt().isBefore(timeoutDeadline(now));
  }

  /** 이 시각보다 먼저 생성된 진행 중인 분석은 시간이 초과된 것이다 */
  public static LocalDateTime timeoutDeadline(LocalDateTime now) {
    return now.minusMinutes(TIMEOUT_MINUTES);
  }
}
