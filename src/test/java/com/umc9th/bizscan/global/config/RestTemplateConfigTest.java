package com.umc9th.bizscan.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc9th.bizscan.global.security.internal.InternalApiProperties;
import com.umc9th.bizscan.global.security.internal.InternalApiSigner;
import com.umc9th.bizscan.global.security.internal.InternalApiSigningInterceptor;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.client.RestTemplate;

class RestTemplateConfigTest {

  // Apache HttpClient 5 커넥션 풀의 호스트당 기본 한도(5)보다 하나 많다
  private static final int CONCURRENT_REQUESTS = 6;
  private static final long WAIT_SECONDS = 3;
  private static final String SECRET = "test-only-internal-api-secret-for-rest-template";

  private MockWebServer aiServer;
  private RestTemplate restTemplate;

  @BeforeEach
  void setUp() throws IOException {
    aiServer = new MockWebServer();
    aiServer.start();
    FastApiProperties properties = new FastApiProperties();
    InternalApiProperties internalApiProperties = new InternalApiProperties();
    internalApiProperties.setSecret(SECRET);
    restTemplate =
        new RestTemplateConfig()
            .aiAnalysisRestTemplate(
                new RestTemplateBuilder(),
                properties,
                new InternalApiSigningInterceptor(new InternalApiSigner(internalApiProperties)));
  }

  @AfterEach
  void tearDown() throws IOException {
    aiServer.shutdown();
  }

  @Test
  @DisplayName("AI 서버로 가는 요청은 동시에 6건 이상이어도 기다리지 않고 함께 나간다")
  void aiAnalysisRestTemplateSendsConcurrentRequestsWithoutPoolLimit() throws Exception {
    // given
    CountDownLatch arrived = new CountDownLatch(CONCURRENT_REQUESTS);
    AtomicInteger sawAllArrived = new AtomicInteger();
    aiServer.setDispatcher(
        new Dispatcher() {
          @Override
          public MockResponse dispatch(RecordedRequest request) throws InterruptedException {
            arrived.countDown();
            if (arrived.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
              sawAllArrived.incrementAndGet();
            }
            return new MockResponse().setResponseCode(200);
          }
        });
    ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_REQUESTS);
    String url = aiServer.url("/api/analysis").toString();

    // when
    List<Future<?>> calls = new ArrayList<>();
    for (int i = 0; i < CONCURRENT_REQUESTS; i++) {
      calls.add(executor.submit(() -> restTemplate.postForObject(url, "{}", Void.class)));
    }
    for (Future<?> call : calls) {
      call.get(WAIT_SECONDS * 3, TimeUnit.SECONDS);
    }
    executor.shutdown();

    // then
    assertThat(sawAllArrived).hasValue(CONCURRENT_REQUESTS);
  }
}
