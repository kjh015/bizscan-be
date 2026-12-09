package com.umc9th.bizscan.domain.aiAnalysis.facade;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc9th.bizscan.domain.member.entity.Member;
import com.umc9th.bizscan.domain.member.repository.MemberRepository;
import com.umc9th.bizscan.domain.store.entity.Store;
import com.umc9th.bizscan.domain.store.repository.StoreRepository;
import com.umc9th.bizscan.testsupport.IntegrationTestSupport;
import com.umc9th.bizscan.testsupport.fixture.MemberFixture;
import com.umc9th.bizscan.testsupport.fixture.StoreFixture;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 분석 요청 API가 AI 서버 응답을 기다리는 동안 DB 커넥션을 점유하지 않는지 확인한다.
 *
 * <p>서비스를 직접 호출하면 웹 요청 범위의 영속성 컨텍스트(Open Session In View)가 없어 이 문제가 보이지 않는다. 그래서 실제 HTTP로 API를
 * 호출한다. AI 서버가 응답하지 않는 동안 요청마다 커넥션을 하나씩 점유하면, 동시 요청이 풀 크기를 넘을 때 콜백과 다른 API가 커넥션을 얻지 못한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AnalysisRequestConnectionIntegrationTest extends IntegrationTestSupport {

  private static final MockWebServer AI_SERVER = new MockWebServer();
  private static final Duration TIMEOUT = Duration.ofSeconds(10);
  private static final HttpClient HTTP_CLIENT =
      HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

  @LocalServerPort private int port;
  @Autowired private DataSource dataSource;
  @Autowired private MemberRepository memberRepository;
  @Autowired private StoreRepository storeRepository;

  @DynamicPropertySource
  static void aiServerProperties(DynamicPropertyRegistry registry) {
    registry.add("ai.fastapi.base-url", () -> AI_SERVER.url("/").toString().replaceAll("/$", ""));
  }

  @AfterAll
  static void tearDown() throws IOException {
    AI_SERVER.shutdown();
  }

  @Test
  @DisplayName("분석 요청 API는 AI 서버 응답을 기다리는 동안 DB 커넥션을 점유하지 않는다")
  void analyzeStoreHoldsNoConnectionWhileWaitingForAiServer() throws Exception {
    // given
    Member member = memberRepository.save(MemberFixture.member());
    Store store = storeRepository.save(StoreFixture.store(member));
    String token = login(member.getEmail());
    CountDownLatch received = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    AI_SERVER.setDispatcher(new WaitingDispatcher(received, release));

    // when
    CompletableFuture<HttpResponse<String>> response =
        HTTP_CLIENT.sendAsync(
            post(
                "/api/analysis",
                "{\"storeId\":" + store.getId() + ",\"retry\":false}",
                "Bearer " + token),
            HttpResponse.BodyHandlers.ofString());
    boolean aiServerCalled = received.await(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    int activeWhileWaiting =
        dataSource.unwrap(HikariDataSource.class).getHikariPoolMXBean().getActiveConnections();
    release.countDown();

    // then
    assertThat(aiServerCalled).isTrue();
    assertThat(activeWhileWaiting).isZero();
    assertThat(response.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS).statusCode()).isEqualTo(200);
  }

  private String login(String email) throws IOException, InterruptedException {
    String body = "{\"email\":\"" + email + "\",\"password\":\"" + MemberFixture.PASSWORD + "\"}";
    HttpResponse<String> response =
        HTTP_CLIENT.send(
            post("/api/tokens/login", body, null), HttpResponse.BodyHandlers.ofString());
    assertThat(response.statusCode()).as("로그인 응답: %s", response.body()).isEqualTo(200);
    return response
        .headers()
        .firstValue("Authorization")
        .orElseThrow()
        .substring("Bearer ".length());
  }

  private HttpRequest post(String path, String body, String authorization) {
    HttpRequest.Builder builder =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .timeout(TIMEOUT)
            .POST(HttpRequest.BodyPublishers.ofString(body));
    if (authorization != null) {
      builder.header("Authorization", authorization);
    }
    return builder.build();
  }

  /** 분석 요청을 받았다고 알리고, 테스트가 풀어줄 때까지 응답을 미룬다 */
  private static class WaitingDispatcher extends Dispatcher {

    private final CountDownLatch received;
    private final CountDownLatch release;

    WaitingDispatcher(CountDownLatch received, CountDownLatch release) {
      this.received = received;
      this.release = release;
    }

    @Override
    public MockResponse dispatch(RecordedRequest request) throws InterruptedException {
      received.countDown();
      release.await(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
      return new MockResponse().setResponseCode(200);
    }
  }
}
