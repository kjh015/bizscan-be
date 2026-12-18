package com.umc9th.bizscan.domain.aiAnalysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc9th.bizscan.domain.aiAnalysis.dto.request.AnalysisReqDTO;
import com.umc9th.bizscan.domain.aiAnalysis.entity.Analysis;
import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisRequest;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.facade.AiAnalysisFacade;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRequestRepository;
import com.umc9th.bizscan.domain.member.entity.Member;
import com.umc9th.bizscan.domain.member.repository.MemberRepository;
import com.umc9th.bizscan.domain.store.entity.Store;
import com.umc9th.bizscan.domain.store.repository.StoreRepository;
import com.umc9th.bizscan.testsupport.IntegrationTestSupport;
import com.umc9th.bizscan.testsupport.InternalApiRequests;
import com.umc9th.bizscan.testsupport.fixture.AnalysisFixture;
import com.umc9th.bizscan.testsupport.fixture.CallbackFixture;
import com.umc9th.bizscan.testsupport.fixture.MemberFixture;
import com.umc9th.bizscan.testsupport.fixture.StoreFixture;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;

/** 분석 상태가 실제로 바뀔 때만 상태 이력이 한 행씩 남는지 확인한다. 단계별 소요 시간은 이 이력으로 계산한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AnalysisStatusHistoryIntegrationTest extends IntegrationTestSupport {

  private static final String SWOTS = "/api/analysis/callback/swots";
  private static final String ACTION_PLANS = "/api/analysis/callback/action-plans";
  private static final String ACTION_DETAILS = "/api/analysis/callback/action-details";

  @Autowired private TestRestTemplate restTemplate;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private AiAnalysisCommandService aiAnalysisCommandService;
  @Autowired private AiAnalysisFacade aiAnalysisFacade;
  @Autowired private MemberRepository memberRepository;
  @Autowired private StoreRepository storeRepository;
  @Autowired private AnalysisRepository analysisRepository;
  @Autowired private AnalysisRequestRepository analysisRequestRepository;

  @Test
  @DisplayName("분석 요청부터 4차 콜백까지 정상으로 진행하면 REQUEST부터 COMPLETED까지 이력 5행이 시각 순서대로 남는다")
  void normalFlowRecordsFiveHistoryRows() {
    // given
    Member member = memberRepository.save(MemberFixture.member());
    Store store = storeRepository.save(StoreFixture.store(member));
    String requestId =
        aiAnalysisCommandService
            .create(new AnalysisReqDTO.AiAnalysisDTO(store.getId(), false), member.getEmail())
            .getRequestId();

    // when
    post(SWOTS, CallbackFixture.swotStart(requestId));
    post(SWOTS, CallbackFixture.swotResult(requestId));
    post(ACTION_PLANS, CallbackFixture.actionPlans(requestId));
    post(ACTION_DETAILS, CallbackFixture.actionDetails(requestId));

    // then
    List<HistoryRow> history = historyOf(requestId);
    assertThat(history)
        .extracting(HistoryRow::status)
        .containsExactly(
            AnalysisStatus.REQUEST,
            AnalysisStatus.SWOT_PROCESSING,
            AnalysisStatus.ACTION_PLAN_PROCESSING,
            AnalysisStatus.ACTION_DETAIL_PROCESSING,
            AnalysisStatus.COMPLETED);
    assertThat(history).extracting(HistoryRow::occurredAt).isSorted();
  }

  @Test
  @DisplayName("같은 2차 콜백이 두 번 오면 이력이 한 행만 늘어난다")
  void duplicateCallbackDoesNotAddHistory() {
    // given
    String requestId = analysisRequest(AnalysisStatus.SWOT_PROCESSING).getRequestId();

    // when
    Stream.of(CallbackFixture.swotResult(requestId), CallbackFixture.swotResult(requestId))
        .forEach(body -> post(SWOTS, body));

    // then
    assertThat(historyOf(requestId))
        .extracting(HistoryRow::status)
        .containsExactly(AnalysisStatus.ACTION_PLAN_PROCESSING);
  }

  @Test
  @DisplayName("분석 시간 초과로 FAILED가 되면 FAILED 이력이 한 행 남고, 다시 폴링해도 늘지 않는다")
  void timeoutRecordsFailedHistoryOnce() {
    // given
    String requestId = analysisRequest(AnalysisStatus.SWOT_PROCESSING).getRequestId();
    jdbcTemplate.update(
        "UPDATE analysis_request SET created_at = ? WHERE request_id = ?",
        LocalDateTime.now().minusMinutes(AnalysisRequest.TIMEOUT_MINUTES + 1),
        requestId);

    // when
    aiAnalysisFacade.getAnalysisStatus(requestId);
    aiAnalysisFacade.getAnalysisStatus(requestId);

    // then
    assertThat(historyOf(requestId))
        .extracting(HistoryRow::status)
        .containsExactly(AnalysisStatus.FAILED);
  }

  @Test
  @DisplayName("AI 서버 호출이 실패해 FAILED가 되면 FAILED 이력이 한 행 남는다")
  void markFailedRecordsFailedHistory() {
    // given
    String requestId = analysisRequest(AnalysisStatus.REQUEST).getRequestId();

    // when
    aiAnalysisCommandService.markFailed(requestId);

    // then
    assertThat(historyOf(requestId))
        .extracting(HistoryRow::status)
        .containsExactly(AnalysisStatus.FAILED);
  }

  private AnalysisRequest analysisRequest(AnalysisStatus status) {
    Member member = memberRepository.save(MemberFixture.member());
    Store store = storeRepository.save(StoreFixture.store(member));
    Analysis analysis = analysisRepository.save(AnalysisFixture.analysis(store));
    return analysisRequestRepository.save(AnalysisFixture.analysisRequest(analysis, status));
  }

  private void post(String path, String body) {
    HttpHeaders headers = InternalApiRequests.signedJsonHeaders(path, body);
    int statusCode =
        restTemplate
            .postForEntity(path, new HttpEntity<>(body, headers), String.class)
            .getStatusCode()
            .value();
    assertThat(statusCode).isEqualTo(200);
  }

  private List<HistoryRow> historyOf(String requestId) {
    return jdbcTemplate.query(
        "SELECT h.status, h.occurred_at FROM analysis_status_history h"
            + " JOIN analysis_request r ON h.analysis_request_id = r.id"
            + " WHERE r.request_id = ? ORDER BY h.id",
        (rs, rowNum) ->
            new HistoryRow(
                AnalysisStatus.valueOf(rs.getString("status")),
                rs.getObject("occurred_at", Timestamp.class).toLocalDateTime()),
        requestId);
  }

  private record HistoryRow(AnalysisStatus status, LocalDateTime occurredAt) {}
}
