package com.umc9th.bizscan.global.security.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * AI 서버로 나가는 요청에 실제로 보낸 경로·query·본문으로 만든 서명이 붙는지 확인한다. 기대값은 {@link InternalApiSignerTest}의 테스트 벡터다.
 */
class InternalApiSigningInterceptorTest {

  private static final String SECRET = "bizscan-signing-test-vector-secret-0001";
  private static final long TIMESTAMP = 1765180800L;
  private static final String NONCE = "c9f0f895fb98ab9159f51fd0297e236d";
  private static final String CALLBACK_PATH = "/api/analysis/callback/swots";
  private static final String CALLBACK_BODY =
      "{\"request_id\":\"550e8400-e29b-41d4-a716-446655440000\",\"status\":\"SWOT_PROCESSING\"}";
  private static final String CALLBACK_SIGNATURE =
      "v1=2e0e2ef2130581816346d9c93d47e43ce0113e7263b7b3db75be147cd5a1efba";
  private static final String SUMMARY_PATH_AND_QUERY =
      "/api/swot/summary?keyword=%EC%84%B1%EC%88%98%EB%8F%99+%EC%B9%B4%ED%8E%98"
          + "&category=%EC%B9%B4%ED%8E%98&address=%EC%84%9C%EC%9A%B8%20%EC%84%B1%EB%8F%99%EA%B5%AC"
          + "&storeName=";
  private static final String SUMMARY_SIGNATURE =
      "v1=f1d4638945147d2b2ff32ac45915d820c2c6bcca25870ccbbef8e3d2ad082b4d";

  private MockWebServer aiServer;
  private RestTemplate restTemplate;

  @BeforeEach
  void setUp() throws IOException {
    aiServer = new MockWebServer();
    aiServer.start();
    InternalApiProperties properties = new InternalApiProperties();
    properties.setSecret(SECRET);
    Clock clock = Clock.fixed(Instant.ofEpochSecond(TIMESTAMP), ZoneOffset.UTC);
    restTemplate = new RestTemplate(new SimpleClientHttpRequestFactory());
    restTemplate.setInterceptors(
        List.of(
            new InternalApiSigningInterceptor(
                new InternalApiSigner(properties), clock, () -> NONCE)));
  }

  @AfterEach
  void tearDown() throws IOException {
    aiServer.shutdown();
  }

  @Test
  @DisplayName("POST 요청에 서명 시각·nonce와 본문 바이트로 만든 서명을 추가한다")
  void postRequestIsSignedWithBody() throws Exception {
    // given
    aiServer.enqueue(new MockResponse().setResponseCode(200));
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);

    // when
    restTemplate.postForEntity(
        aiServer.url(CALLBACK_PATH).uri(), new HttpEntity<>(CALLBACK_BODY, headers), Void.class);

    // then
    RecordedRequest recorded = aiServer.takeRequest();
    assertThat(recorded.getHeader(InternalApiSigner.TIMESTAMP_HEADER))
        .isEqualTo(Long.toString(TIMESTAMP));
    assertThat(recorded.getHeader(InternalApiSigner.NONCE_HEADER)).isEqualTo(NONCE);
    assertThat(recorded.getHeader(InternalApiSigner.SIGNATURE_HEADER))
        .isEqualTo(CALLBACK_SIGNATURE);
  }

  @Test
  @DisplayName("GET 요청은 보낸 query 그대로 서명한다")
  void getRequestIsSignedWithQuery() throws Exception {
    // given
    aiServer.enqueue(new MockResponse().setResponseCode(200));
    URI uri =
        URI.create(aiServer.url("/").toString().replaceAll("/$", "") + SUMMARY_PATH_AND_QUERY);

    // when
    restTemplate.exchange(uri, HttpMethod.GET, HttpEntity.EMPTY, Void.class);

    // then
    RecordedRequest recorded = aiServer.takeRequest();
    assertThat(recorded.getPath()).isEqualTo(SUMMARY_PATH_AND_QUERY);
    assertThat(recorded.getHeader(InternalApiSigner.SIGNATURE_HEADER)).isEqualTo(SUMMARY_SIGNATURE);
  }
}
