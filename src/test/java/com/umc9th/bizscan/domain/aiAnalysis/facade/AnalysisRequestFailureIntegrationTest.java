package com.umc9th.bizscan.domain.aiAnalysis.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.umc9th.bizscan.domain.aiAnalysis.dto.request.AnalysisReqDTO;
import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisRequest;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRequestRepository;
import com.umc9th.bizscan.domain.member.entity.Member;
import com.umc9th.bizscan.domain.member.repository.MemberRepository;
import com.umc9th.bizscan.domain.store.entity.Store;
import com.umc9th.bizscan.domain.store.repository.StoreRepository;
import com.umc9th.bizscan.global.apiPayload.code.ErrorCode;
import com.umc9th.bizscan.global.apiPayload.exception.GeneralException;
import com.umc9th.bizscan.testsupport.IntegrationTestSupport;
import com.umc9th.bizscan.testsupport.fixture.MemberFixture;
import com.umc9th.bizscan.testsupport.fixture.StoreFixture;
import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.SocketPolicy;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** AI 서버 호출이 실패하거나 응답하지 않을 때 분석 요청이 FAILED로 남고 정해진 시간 안에 끝나는지 확인한다. */
class AnalysisRequestFailureIntegrationTest extends IntegrationTestSupport {

  private static final MockWebServer AI_SERVER = new MockWebServer();

  @Autowired private AiAnalysisFacade aiAnalysisFacade;
  @Autowired private MemberRepository memberRepository;
  @Autowired private StoreRepository storeRepository;
  @Autowired private AnalysisRepository analysisRepository;
  @Autowired private AnalysisRequestRepository analysisRequestRepository;

  @DynamicPropertySource
  static void aiServerProperties(DynamicPropertyRegistry registry) {
    registry.add("ai.fastapi.base-url", () -> AI_SERVER.url("/").toString().replaceAll("/$", ""));
    // 무응답 테스트가 오래 걸리지 않게 운영 기본값(5s)보다 짧게 설정한다
    registry.add("ai.fastapi.read-timeout", () -> "1s");
  }

  @AfterAll
  static void tearDown() throws IOException {
    AI_SERVER.shutdown();
  }

  @Test
  @DisplayName("AI 서버가 500을 반환하면 ANALYSIS_SERVER_ERROR로 실패하고 분석 요청이 FAILED로 저장된다")
  void analyzeStoreSavesFailedStatusWhenAiServerReturnsError() {
    // given
    Store store = savedStore();
    AI_SERVER.enqueue(new MockResponse().setResponseCode(500));

    // when & then
    assertThatThrownBy(() -> analyze(store))
        .isInstanceOfSatisfying(
            GeneralException.class,
            e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ANALYSIS_SERVER_ERROR));
    assertThat(analysisRequestOf(store))
        .hasValueSatisfying(
            request -> assertThat(request.getStatus()).isEqualTo(AnalysisStatus.FAILED));
  }

  @Test
  @Timeout(value = 10, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
  @DisplayName("AI 서버가 응답하지 않으면 읽기 타임아웃 후 ANALYSIS_SERVER_ERROR로 실패하고 분석 요청이 FAILED로 저장된다")
  void analyzeStoreFailsWithinReadTimeoutWhenAiServerHangs() {
    // given
    Store store = savedStore();
    AI_SERVER.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE));

    // when & then
    assertThatThrownBy(() -> analyze(store))
        .isInstanceOfSatisfying(
            GeneralException.class,
            e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ANALYSIS_SERVER_ERROR));
    assertThat(analysisRequestOf(store))
        .hasValueSatisfying(
            request -> assertThat(request.getStatus()).isEqualTo(AnalysisStatus.FAILED));
  }

  private Store savedStore() {
    Member member = memberRepository.save(MemberFixture.member());
    return storeRepository.save(StoreFixture.store(member));
  }

  private void analyze(Store store) {
    aiAnalysisFacade.analyzeStore(
        new AnalysisReqDTO.AiAnalysisDTO(store.getId(), false), store.getMember().getEmail());
  }

  private Optional<AnalysisRequest> analysisRequestOf(Store store) {
    return analysisRepository.findByStore(store).flatMap(analysisRequestRepository::findByAnalysis);
  }
}
