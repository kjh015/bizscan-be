package com.umc9th.bizscan.domain.aiAnalysis.service;

import static org.assertj.core.api.Assertions.assertThat;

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

/**
 * 같은 콜백이 다시 오거나, 분석이 끝난 뒤에 콜백이 와도 결과가 한 번 처리한 것과 같은지 확인한다.
 *
 * <p>AI 서버는 타임아웃·5xx면 같은 콜백을 다시 보내고, 4xx를 받으면 fail 콜백을 보낸다. 그래서 무시한 콜백도 200으로 응답해야 한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CallbackIdempotencyIntegrationTest extends IntegrationTestSupport {

  private static final String SWOTS = "/api/analysis/callback/swots";
  private static final String ACTION_PLANS = "/api/analysis/callback/action-plans";
  private static final String ACTION_DETAILS = "/api/analysis/callback/action-details";
  private static final String FAIL = "/api/analysis/callback/fail";

  @Autowired private TestRestTemplate restTemplate;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private AiAnalysisFacade aiAnalysisFacade;
  @Autowired private MemberRepository memberRepository;
  @Autowired private StoreRepository storeRepository;
  @Autowired private AnalysisRepository analysisRepository;
  @Autowired private AnalysisRequestRepository analysisRequestRepository;

  @Test
  @DisplayName("같은 2차 콜백이 두 번 오면 SWOT이 4건만 저장된다")
  void swotResultCallbackSavesSwotsOnceWhenSentTwice() {
    // given
    AnalysisRequest request = analysisRequest(AnalysisStatus.SWOT_PROCESSING);
    String requestId = request.getRequestId();

    // when
    List<Integer> statusCodes =
        Stream.of(CallbackFixture.swotResult(requestId), CallbackFixture.swotResult(requestId))
            .map(body -> post(SWOTS, body))
            .toList();

    // then
    assertThat(statusCodes).containsOnly(200);
    assertThat(swotCount(request)).isEqualTo(CallbackFixture.SWOT_COUNT);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.ACTION_PLAN_PROCESSING);
  }

  @Test
  @DisplayName("같은 3차 콜백이 두 번 오면 실행 전략과 태그가 한 번만 저장된다")
  void actionPlanCallbackSavesPlansOnceWhenSentTwice() {
    // given
    AnalysisRequest request = analysisRequest(AnalysisStatus.ACTION_PLAN_PROCESSING);
    String requestId = request.getRequestId();

    // when
    List<Integer> statusCodes =
        Stream.of(CallbackFixture.actionPlans(requestId), CallbackFixture.actionPlans(requestId))
            .map(body -> post(ACTION_PLANS, body))
            .toList();

    // then
    assertThat(statusCodes).containsOnly(200);
    assertThat(actionPlanCount(request)).isEqualTo(CallbackFixture.ACTION_PLAN_COUNT);
    assertThat(actionPlanTagCount(request)).isEqualTo(CallbackFixture.ACTION_PLAN_TAG_COUNT);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.ACTION_DETAIL_PROCESSING);
  }

  @Test
  @DisplayName("같은 4차 콜백이 두 번 오면 상세 실행 전략이 한 번만 저장되고 COMPLETED가 된다")
  void actionDetailCallbackSavesDetailsOnceWhenSentTwice() {
    // given
    AnalysisRequest request = analysisRequest(AnalysisStatus.ACTION_PLAN_PROCESSING);
    String requestId = request.getRequestId();
    post(ACTION_PLANS, CallbackFixture.actionPlans(requestId));

    // when
    List<Integer> statusCodes =
        Stream.of(
                CallbackFixture.actionDetails(requestId), CallbackFixture.actionDetails(requestId))
            .map(body -> post(ACTION_DETAILS, body))
            .toList();

    // then
    assertThat(statusCodes).containsOnly(200);
    assertThat(actionDetailCount(request)).isEqualTo(CallbackFixture.ACTION_DETAIL_COUNT);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.COMPLETED);
  }

  @Test
  @DisplayName("3차 콜백 뒤에 늦은 2차 콜백이 오면 SWOT을 저장하지 않고 상태도 되돌리지 않는다")
  void swotResultCallbackIsIgnoredWhenAnalysisIsAlreadyAhead() {
    // given
    AnalysisRequest request = analysisRequest(AnalysisStatus.ACTION_PLAN_PROCESSING);
    String requestId = request.getRequestId();
    post(ACTION_PLANS, CallbackFixture.actionPlans(requestId));

    // when
    int statusCode = post(SWOTS, CallbackFixture.swotResult(requestId));

    // then
    assertThat(statusCode).isEqualTo(200);
    assertThat(swotCount(request)).isZero();
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.ACTION_DETAIL_PROCESSING);
  }

  @Test
  @DisplayName("COMPLETED인 분석에 fail 콜백이 오면 상태가 COMPLETED로 남는다")
  void failCallbackKeepsCompletedStatus() {
    // given
    AnalysisRequest request = analysisRequest(AnalysisStatus.ACTION_PLAN_PROCESSING);
    String requestId = request.getRequestId();
    post(ACTION_PLANS, CallbackFixture.actionPlans(requestId));
    post(ACTION_DETAILS, CallbackFixture.actionDetails(requestId));

    // when
    int statusCode = post(FAIL, CallbackFixture.fail(requestId));

    // then
    assertThat(statusCode).isEqualTo(200);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.COMPLETED);
  }

  @Test
  @DisplayName("분석 시간 초과로 FAILED가 된 분석에 4차 콜백이 오면 상세 실행 전략을 저장하지 않고 FAILED로 남는다")
  void actionDetailCallbackIsIgnoredWhenAnalysisTimedOut() {
    // given
    AnalysisRequest request = analysisRequest(AnalysisStatus.ACTION_PLAN_PROCESSING);
    String requestId = request.getRequestId();
    post(ACTION_PLANS, CallbackFixture.actionPlans(requestId));
    jdbcTemplate.update(
        "UPDATE analysis_request SET created_at = ? WHERE request_id = ?",
        LocalDateTime.now().minusMinutes(AnalysisRequest.TIMEOUT_MINUTES + 1),
        requestId);
    aiAnalysisFacade.getAnalysisStatus(requestId);

    // when
    int statusCode = post(ACTION_DETAILS, CallbackFixture.actionDetails(requestId));

    // then
    assertThat(statusCode).isEqualTo(200);
    assertThat(actionDetailCount(request)).isZero();
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.FAILED);
  }

  private AnalysisRequest analysisRequest(AnalysisStatus status) {
    Member member = memberRepository.save(MemberFixture.member());
    Store store = storeRepository.save(StoreFixture.store(member));
    Analysis analysis = analysisRepository.save(AnalysisFixture.analysis(store));
    return analysisRequestRepository.save(AnalysisFixture.analysisRequest(analysis, status));
  }

  private int post(String path, String body) {
    HttpHeaders headers = InternalApiRequests.signedJsonHeaders(path, body);
    return restTemplate
        .postForEntity(path, new HttpEntity<>(body, headers), String.class)
        .getStatusCode()
        .value();
  }

  private AnalysisStatus statusOf(String requestId) {
    return analysisRequestRepository.findByRequestId(requestId).orElseThrow().getStatus();
  }

  private int swotCount(AnalysisRequest request) {
    return count("SELECT COUNT(*) FROM swot WHERE analysis_id = ?", request);
  }

  private int actionPlanCount(AnalysisRequest request) {
    return count("SELECT COUNT(*) FROM action_plan WHERE analysis_id = ?", request);
  }

  private int actionPlanTagCount(AnalysisRequest request) {
    return count(
        "SELECT COUNT(*) FROM action_plan_tag t JOIN action_plan p ON t.action_plan_id = p.id"
            + " WHERE p.analysis_id = ?",
        request);
  }

  private int actionDetailCount(AnalysisRequest request) {
    return count(
        "SELECT COUNT(*) FROM action_detail d JOIN action_plan p ON d.action_plan_id = p.id"
            + " WHERE p.analysis_id = ?",
        request);
  }

  private int count(String sql, AnalysisRequest request) {
    return jdbcTemplate.queryForObject(sql, Integer.class, request.getAnalysis().getId());
  }
}
