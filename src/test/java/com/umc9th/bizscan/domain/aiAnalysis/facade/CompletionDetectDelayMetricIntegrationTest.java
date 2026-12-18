package com.umc9th.bizscan.domain.aiAnalysis.facade;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc9th.bizscan.domain.aiAnalysis.entity.Analysis;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRequestRepository;
import com.umc9th.bizscan.domain.member.entity.Member;
import com.umc9th.bizscan.domain.member.repository.MemberRepository;
import com.umc9th.bizscan.domain.store.entity.Store;
import com.umc9th.bizscan.domain.store.repository.StoreRepository;
import com.umc9th.bizscan.testsupport.IntegrationTestSupport;
import com.umc9th.bizscan.testsupport.fixture.AnalysisFixture;
import com.umc9th.bizscan.testsupport.fixture.MemberFixture;
import com.umc9th.bizscan.testsupport.fixture.StoreFixture;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** 폴링 API가 COMPLETED를 응답할 때만 완료 감지 지연이 메트릭으로 기록되는지 확인한다. */
class CompletionDetectDelayMetricIntegrationTest extends IntegrationTestSupport {

  private static final String METRIC = "analysis.completion.detect.delay";

  @Autowired private AiAnalysisFacade aiAnalysisFacade;
  @Autowired private MeterRegistry meterRegistry;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private MemberRepository memberRepository;
  @Autowired private StoreRepository storeRepository;
  @Autowired private AnalysisRepository analysisRepository;
  @Autowired private AnalysisRequestRepository analysisRequestRepository;

  @Test
  @DisplayName("진행 중인 분석을 폴링하면 완료 감지 지연을 기록하지 않는다")
  void inProgressPollingDoesNotRecord() {
    // given
    String requestId = analysisRequest(AnalysisStatus.ACTION_DETAIL_PROCESSING);
    long before = timer().count();

    // when
    aiAnalysisFacade.getAnalysisStatus(requestId);

    // then
    assertThat(timer().count()).isEqualTo(before);
  }

  @Test
  @DisplayName("COMPLETED인 분석을 폴링하면 완료 시각부터 응답 시각까지를 한 번 기록하고 DB는 바꾸지 않는다")
  void completedPollingRecordsDelay() {
    // given
    String requestId = analysisRequest(AnalysisStatus.COMPLETED);
    LocalDateTime completedAt = LocalDateTime.now().minusSeconds(2);
    jdbcTemplate.update(
        "UPDATE analysis_request SET completed_at = ? WHERE request_id = ?",
        completedAt,
        requestId);
    String updatedAtBefore = updatedAtOf(requestId);
    long countBefore = timer().count();
    double totalBefore = timer().totalTime(TimeUnit.MILLISECONDS);

    // when
    aiAnalysisFacade.getAnalysisStatus(requestId);

    // then
    assertThat(timer().count()).isEqualTo(countBefore + 1);
    assertThat(timer().totalTime(TimeUnit.MILLISECONDS) - totalBefore).isGreaterThanOrEqualTo(2000);
    assertThat(updatedAtOf(requestId)).isEqualTo(updatedAtBefore);
  }

  private Timer timer() {
    return meterRegistry.get(METRIC).timer();
  }

  private String analysisRequest(AnalysisStatus status) {
    Member member = memberRepository.save(MemberFixture.member());
    Store store = storeRepository.save(StoreFixture.store(member));
    Analysis analysis = analysisRepository.save(AnalysisFixture.analysis(store));
    return analysisRequestRepository
        .save(AnalysisFixture.analysisRequest(analysis, status))
        .getRequestId();
  }

  private String updatedAtOf(String requestId) {
    return jdbcTemplate.queryForObject(
        "SELECT CAST(updated_at AS CHAR) FROM analysis_request WHERE request_id = ?",
        String.class,
        requestId);
  }
}
