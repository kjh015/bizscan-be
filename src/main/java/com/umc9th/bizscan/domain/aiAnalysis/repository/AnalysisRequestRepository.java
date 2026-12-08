package com.umc9th.bizscan.domain.aiAnalysis.repository;

import com.umc9th.bizscan.domain.aiAnalysis.entity.Analysis;
import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisRequest;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnalysisRequestRepository extends JpaRepository<AnalysisRequest, Long> {
  Optional<AnalysisRequest> findByRequestId(String requestId);

  /**
   * 분석 요청 행을 쓰기 잠금(SELECT ... FOR UPDATE)으로 읽는다. 같은 분석의 콜백이 동시에 오면 뒤에 온 요청은 앞 트랜잭션이 끝날 때까지 기다렸다가 바뀐
   * 상태를 읽는다.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT r FROM AnalysisRequest r WHERE r.requestId = :requestId")
  Optional<AnalysisRequest> findByRequestIdForUpdate(@Param("requestId") String requestId);

  /**
   * 진행 중이고 {@code deadline}보다 먼저 생성된 분석 요청을 FAILED로 바꾸고, 바꾼 행 수를 돌려준다. 확인과 변경을 UPDATE 한 문장으로 하므로 그
   * 사이에 콜백이 분석을 끝냈으면 바꾸지 않는다.
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "UPDATE AnalysisRequest r"
          + " SET r.status = com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus.FAILED,"
          + " r.progressMessage = :progressMessage, r.updatedAt = :now"
          + " WHERE r.requestId = :requestId"
          + " AND r.status NOT IN (com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus.COMPLETED,"
          + " com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus.FAILED)"
          + " AND r.createdAt < :deadline")
  int failIfInProgressAndCreatedBefore(
      @Param("requestId") String requestId,
      @Param("deadline") LocalDateTime deadline,
      @Param("progressMessage") String progressMessage,
      @Param("now") LocalDateTime now);

  Optional<AnalysisRequest> findByAnalysis(Analysis existingAnalysis);

  //  Optional<AnalysisRequest> findTopByStoreIdOrderByCreatedAtDesc(Long storeId);
}
