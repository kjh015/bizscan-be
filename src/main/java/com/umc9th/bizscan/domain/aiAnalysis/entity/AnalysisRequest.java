package com.umc9th.bizscan.domain.aiAnalysis.entity;

import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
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

  /** 진행 중인 분석이 이 시간(분)을 넘기면 실패로 본다. 폴링할 때 확인한다 */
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

  public void updateStatus(AnalysisStatus status) {
    this.status = status;
    this.progressMessage = status.getProgressMessage();

    if (status == AnalysisStatus.COMPLETED) {
      this.completedAt = LocalDateTime.now();
    }
  }

  public void fail() {
    updateStatus(AnalysisStatus.FAILED);
  }

  /**
   * 진행 중인데 생성 후 {@link #TIMEOUT_MINUTES}분이 지났으면 true를 돌려준다. AI 서버의 콜백이 끊긴 분석은 이 기준으로 정리한다
   */
  public boolean isTimedOut(LocalDateTime now) {
    boolean inProgress = status != AnalysisStatus.COMPLETED && status != AnalysisStatus.FAILED;
    return inProgress && getCreatedAt().plusMinutes(TIMEOUT_MINUTES).isBefore(now);
  }
}
