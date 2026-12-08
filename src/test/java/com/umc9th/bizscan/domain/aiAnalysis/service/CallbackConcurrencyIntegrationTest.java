package com.umc9th.bizscan.domain.aiAnalysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc9th.bizscan.domain.aiAnalysis.entity.Analysis;
import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisRequest;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRequestRepository;
import com.umc9th.bizscan.domain.member.entity.Member;
import com.umc9th.bizscan.domain.member.repository.MemberRepository;
import com.umc9th.bizscan.domain.store.entity.Store;
import com.umc9th.bizscan.domain.store.repository.StoreRepository;
import com.umc9th.bizscan.testsupport.IntegrationTestSupport;
import com.umc9th.bizscan.testsupport.fixture.AnalysisFixture;
import com.umc9th.bizscan.testsupport.fixture.CallbackFixture;
import com.umc9th.bizscan.testsupport.fixture.MemberFixture;
import com.umc9th.bizscan.testsupport.fixture.StoreFixture;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/** 같은 콜백이 동시에 여러 번 와도 결과가 한 번만 저장되는지 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CallbackConcurrencyIntegrationTest extends IntegrationTestSupport {

  private static final int THREADS = 10;
  private static final long WAIT_SECONDS = 30;
  private static final String ACTION_PLANS = "/api/analysis/callback/action-plans";

  @Autowired private TestRestTemplate restTemplate;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private MemberRepository memberRepository;
  @Autowired private StoreRepository storeRepository;
  @Autowired private AnalysisRepository analysisRepository;
  @Autowired private AnalysisRequestRepository analysisRequestRepository;

  @Test
  @DisplayName("같은 3차 콜백이 동시에 10번 오면 모두 200을 받고 전략은 한 번만 저장된다")
  void actionPlanCallbackSavesPlansOnceWhenSentConcurrently() throws Exception {
    // given
    AnalysisRequest request = analysisRequest(AnalysisStatus.ACTION_PLAN_PROCESSING);
    String body = CallbackFixture.actionPlans(request.getRequestId());
    CountDownLatch ready = new CountDownLatch(THREADS);
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService executor = Executors.newFixedThreadPool(THREADS);
    List<Future<Integer>> results = new ArrayList<>();

    // when
    for (int i = 0; i < THREADS; i++) {
      results.add(
          executor.submit(
              () -> {
                ready.countDown();
                start.await(WAIT_SECONDS, TimeUnit.SECONDS);
                return post(ACTION_PLANS, body);
              }));
    }
    ready.await(WAIT_SECONDS, TimeUnit.SECONDS);
    start.countDown();
    executor.shutdown();
    boolean finished = executor.awaitTermination(WAIT_SECONDS, TimeUnit.SECONDS);
    List<Integer> statusCodes = new ArrayList<>();
    for (Future<Integer> result : results) {
      statusCodes.add(result.get());
    }

    // then
    assertThat(finished).isTrue();
    assertThat(statusCodes).hasSize(THREADS).containsOnly(200);
    assertThat(actionPlanCount(request)).isEqualTo(CallbackFixture.ACTION_PLAN_COUNT);
    assertThat(analysisRequestRepository.findByRequestId(request.getRequestId()))
        .hasValueSatisfying(
            saved ->
                assertThat(saved.getStatus()).isEqualTo(AnalysisStatus.ACTION_DETAIL_PROCESSING));
  }

  private AnalysisRequest analysisRequest(AnalysisStatus status) {
    Member member = memberRepository.save(MemberFixture.member());
    Store store = storeRepository.save(StoreFixture.store(member));
    Analysis analysis = analysisRepository.save(AnalysisFixture.analysis(store));
    return analysisRequestRepository.save(AnalysisFixture.analysisRequest(analysis, status));
  }

  private int post(String path, String body) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return restTemplate
        .postForEntity(path, new HttpEntity<>(body, headers), String.class)
        .getStatusCode()
        .value();
  }

  private int actionPlanCount(AnalysisRequest request) {
    return jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM action_plan WHERE analysis_id = ?",
        Integer.class,
        request.getAnalysis().getId());
  }
}
