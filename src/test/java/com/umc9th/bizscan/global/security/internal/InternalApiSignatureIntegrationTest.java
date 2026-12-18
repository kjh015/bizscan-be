package com.umc9th.bizscan.global.security.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.umc9th.bizscan.domain.aiAnalysis.entity.Analysis;
import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisRequest;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRepository;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRequestRepository;
import com.umc9th.bizscan.domain.member.entity.Member;
import com.umc9th.bizscan.domain.member.repository.MemberRepository;
import com.umc9th.bizscan.domain.store.entity.Store;
import com.umc9th.bizscan.domain.store.repository.StoreRepository;
import com.umc9th.bizscan.global.apiPayload.code.ErrorCode;
import com.umc9th.bizscan.testsupport.IntegrationTestSupport;
import com.umc9th.bizscan.testsupport.InternalApiRequests;
import com.umc9th.bizscan.testsupport.fixture.AnalysisFixture;
import com.umc9th.bizscan.testsupport.fixture.CallbackFixture;
import com.umc9th.bizscan.testsupport.fixture.MemberFixture;
import com.umc9th.bizscan.testsupport.fixture.StoreFixture;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * AI 서버만 호출할 수 있는 API(콜백, 요약 데이터)가 서명한 요청만 받는지 확인한다.
 *
 * <p>거부한 요청은 분석 상태를 바꾸지 않아야 한다. 그래서 분석을 REQUEST 상태로 만들고, 1차 콜백(SWOT_PROCESSING)이 받아들여졌는지를 상태로 판단한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class InternalApiSignatureIntegrationTest extends IntegrationTestSupport {

  private static final String SWOTS = "/api/analysis/callback/swots";
  private static final String FAIL = "/api/analysis/callback/fail";
  private static final String SUMMARY = "/api/swot/summary";
  private static final long EXPIRED_SECONDS = 301;
  private static final String WRONG_SECRET = "wrong-internal-api-secret-for-bizscan-tests";
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
  private static final int ONE_MEGABYTE = 1024 * 1024;

  @Autowired private TestRestTemplate restTemplate;
  @Autowired private MemberRepository memberRepository;
  @Autowired private StoreRepository storeRepository;
  @Autowired private AnalysisRepository analysisRepository;
  @Autowired private AnalysisRequestRepository analysisRequestRepository;

  @Test
  @DisplayName("서명한 1차 콜백은 받아들여 상태가 SWOT_PROCESSING이 된다")
  void signedCallbackIsAccepted() {
    // given
    String requestId = analysisRequest().getRequestId();
    String body = CallbackFixture.swotStart(requestId);

    // when
    ResponseEntity<String> response =
        post(SWOTS, body, InternalApiRequests.signedJsonHeaders(SWOTS, body));

    // then
    assertThat(response.getStatusCode().value()).isEqualTo(200);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.SWOT_PROCESSING);
  }

  @Test
  @DisplayName("서명 헤더가 없는 콜백은 INTERNAL_SIGNATURE_MISSING으로 거부하고 상태를 바꾸지 않는다")
  void unsignedCallbackIsRejected() {
    // given
    String requestId = analysisRequest().getRequestId();
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);

    // when
    ResponseEntity<String> response = post(SWOTS, CallbackFixture.swotStart(requestId), headers);

    // then
    assertRejected(response, ErrorCode.INTERNAL_SIGNATURE_MISSING);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.REQUEST);
  }

  @Test
  @DisplayName("본문이 1MB를 넘는 콜백은 서명이 맞아도 INTERNAL_BODY_TOO_LARGE로 거부하고 상태를 바꾸지 않는다")
  void oversizedCallbackIsRejected() {
    // given
    String requestId = analysisRequest().getRequestId();
    String start = CallbackFixture.swotStart(requestId);
    String body =
        start + " ".repeat(ONE_MEGABYTE + 1 - start.getBytes(StandardCharsets.UTF_8).length);

    // when
    ResponseEntity<String> response =
        post(SWOTS, body, InternalApiRequests.signedJsonHeaders(SWOTS, body));

    // then
    assertThat(response.getStatusCode().value()).as("응답: %s", response.getBody()).isEqualTo(413);
    assertThat(codeOf(response)).isEqualTo(ErrorCode.INTERNAL_BODY_TOO_LARGE.getCode());
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.REQUEST);
  }

  @Test
  @DisplayName("서명 시각이 300초보다 오래된 콜백은 INTERNAL_SIGNATURE_EXPIRED로 거부하고 상태를 바꾸지 않는다")
  void expiredCallbackIsRejected() {
    // given
    String requestId = analysisRequest().getRequestId();
    String body = CallbackFixture.swotStart(requestId);
    long timestamp = Instant.now().getEpochSecond() - EXPIRED_SECONDS;
    HttpHeaders headers =
        InternalApiRequests.signedJsonHeaders(
            SWOTS, body, timestamp, InternalApiRequests.TEST_SECRET);

    // when
    ResponseEntity<String> response = post(SWOTS, body, headers);

    // then
    assertRejected(response, ErrorCode.INTERNAL_SIGNATURE_EXPIRED);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.REQUEST);
  }

  @Test
  @DisplayName("서명한 뒤 본문을 1바이트 바꾼 콜백은 INTERNAL_SIGNATURE_INVALID로 거부하고 상태를 바꾸지 않는다")
  void tamperedCallbackIsRejected() {
    // given
    String requestId = analysisRequest().getRequestId();
    String body = CallbackFixture.swotStart(requestId);
    HttpHeaders headers = InternalApiRequests.signedJsonHeaders(SWOTS, body);
    String tampered = body.replace("COMMON200_1", "COMMON200_2");

    // when
    ResponseEntity<String> response = post(SWOTS, tampered, headers);

    // then
    assertThat(tampered).hasSameSizeAs(body).isNotEqualTo(body);
    assertRejected(response, ErrorCode.INTERNAL_SIGNATURE_INVALID);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.REQUEST);
  }

  @Test
  @DisplayName("다른 경로용으로 만든 서명을 담은 콜백은 INTERNAL_SIGNATURE_INVALID로 거부하고 상태를 바꾸지 않는다")
  void callbackSignedForAnotherPathIsRejected() {
    // given
    String requestId = analysisRequest().getRequestId();
    String body = CallbackFixture.swotStart(requestId);
    HttpHeaders headers = InternalApiRequests.signedJsonHeaders(FAIL, body);

    // when
    ResponseEntity<String> response = post(SWOTS, body, headers);

    // then
    assertRejected(response, ErrorCode.INTERNAL_SIGNATURE_INVALID);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.REQUEST);
  }

  @Test
  @DisplayName("다른 키로 서명한 콜백은 INTERNAL_SIGNATURE_INVALID로 거부하고 상태를 바꾸지 않는다")
  void callbackSignedWithWrongSecretIsRejected() {
    // given
    String requestId = analysisRequest().getRequestId();
    String body = CallbackFixture.swotStart(requestId);
    HttpHeaders headers =
        InternalApiRequests.signedJsonHeaders(
            SWOTS, body, Instant.now().getEpochSecond(), WRONG_SECRET);

    // when
    ResponseEntity<String> response = post(SWOTS, body, headers);

    // then
    assertRejected(response, ErrorCode.INTERNAL_SIGNATURE_INVALID);
    assertThat(statusOf(requestId)).isEqualTo(AnalysisStatus.REQUEST);
  }

  @Test
  @DisplayName("같은 서명의 요청을 다시 보내면 두 번째는 INTERNAL_SIGNATURE_REPLAYED로 거부한다")
  void replayedCallbackIsRejected() {
    // given
    String requestId = analysisRequest().getRequestId();
    String body = CallbackFixture.fail(requestId);
    HttpHeaders headers = InternalApiRequests.signedJsonHeaders(FAIL, body);

    // when
    ResponseEntity<String> first = post(FAIL, body, headers);
    ResponseEntity<String> second = post(FAIL, body, headers);

    // then
    assertThat(first.getStatusCode().value()).isEqualTo(200);
    assertRejected(second, ErrorCode.INTERNAL_SIGNATURE_REPLAYED);
  }

  @Test
  @DisplayName("같은 초에 같은 본문을 보내도 nonce가 다르면 두 요청을 모두 받는다")
  void sameBodyInSameSecondWithDifferentNoncesIsAccepted() {
    // given
    String requestId = analysisRequest().getRequestId();
    String body = CallbackFixture.fail(requestId);
    long timestamp = Instant.now().getEpochSecond();
    HttpHeaders first =
        InternalApiRequests.signedJsonHeaders(
            FAIL, body, timestamp, InternalApiRequests.newNonce(), InternalApiRequests.TEST_SECRET);
    HttpHeaders second =
        InternalApiRequests.signedJsonHeaders(
            FAIL, body, timestamp, InternalApiRequests.newNonce(), InternalApiRequests.TEST_SECRET);

    // when
    ResponseEntity<String> firstResponse = post(FAIL, body, first);
    ResponseEntity<String> secondResponse = post(FAIL, body, second);

    // then
    assertThat(firstResponse.getStatusCode().value()).isEqualTo(200);
    assertThat(secondResponse.getStatusCode().value())
        .as("응답: %s", secondResponse.getBody())
        .isEqualTo(200);
  }

  @Test
  @DisplayName("서명 없이 요약 데이터를 요청하면 INTERNAL_SIGNATURE_MISSING으로 거부한다")
  void unsignedSummaryRequestIsRejected() {
    // when
    ResponseEntity<String> response =
        restTemplate.exchange(SUMMARY, HttpMethod.GET, HttpEntity.EMPTY, String.class);

    // then
    assertRejected(response, ErrorCode.INTERNAL_SIGNATURE_MISSING);
  }

  private void assertRejected(ResponseEntity<String> response, ErrorCode errorCode) {
    assertThat(response.getStatusCode().value()).as("응답: %s", response.getBody()).isEqualTo(401);
    assertThat(codeOf(response)).isEqualTo(errorCode.getCode());
  }

  private ResponseEntity<String> post(String path, String body, HttpHeaders headers) {
    return restTemplate.postForEntity(path, new HttpEntity<>(body, headers), String.class);
  }

  private AnalysisRequest analysisRequest() {
    Member member = memberRepository.save(MemberFixture.member());
    Store store = storeRepository.save(StoreFixture.store(member));
    Analysis analysis = analysisRepository.save(AnalysisFixture.analysis(store));
    return analysisRequestRepository.save(
        AnalysisFixture.analysisRequest(analysis, AnalysisStatus.REQUEST));
  }

  private AnalysisStatus statusOf(String requestId) {
    return analysisRequestRepository.findByRequestId(requestId).orElseThrow().getStatus();
  }

  private static String codeOf(ResponseEntity<String> response) {
    try {
      return OBJECT_MAPPER.readTree(response.getBody()).path("code").asText();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
