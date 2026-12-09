package com.umc9th.bizscan.domain.aiAnalysis.facade;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.umc9th.bizscan.domain.aiAnalysis.dto.request.AnalysisReqDTO;
import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import com.umc9th.bizscan.domain.aiAnalysis.repository.AnalysisRequestRepository;
import com.umc9th.bizscan.domain.member.entity.Member;
import com.umc9th.bizscan.domain.member.repository.MemberRepository;
import com.umc9th.bizscan.domain.store.entity.Store;
import com.umc9th.bizscan.domain.store.repository.StoreRepository;
import com.umc9th.bizscan.testsupport.IntegrationTestSupport;
import com.umc9th.bizscan.testsupport.InternalApiRequests;
import com.umc9th.bizscan.testsupport.fixture.MemberFixture;
import com.umc9th.bizscan.testsupport.fixture.StoreFixture;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * AI 서버가 분석 요청에 응답하기 전에 1차 콜백을 보내는 경우.
 *
 * <p>실제 AI 서버는 요청을 받자마자 백그라운드 작업을 시작하므로, 1차 콜백이 분석 요청 트랜잭션의 커밋보다 먼저 도착할 수 있다. 여기서는 Mock 서버가 응답하기 전에
 * 콜백을 보내고 그 결과를 기다려 이 순서를 항상 재현한다.
 *
 * <p>콜백 URL은 애플리케이션이 {@code ai.callback.base-url}로 만들고, 그 값은 빈 생성 시점에 읽힌다. 그때는 아직 {@code
 * local.server.port}가 없으므로 빈 포트를 미리 선택해 서버 포트와 콜백 주소에 함께 넣는다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
class AnalysisRequestRaceIntegrationTest extends IntegrationTestSupport {

  private static final MockWebServer AI_SERVER = new MockWebServer();
  private static final int SERVER_PORT = freePort();
  private static final HttpClient HTTP_CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private final AtomicReference<HttpResponse<String>> firstCallbackResponse =
      new AtomicReference<>();

  @Autowired private AiAnalysisFacade aiAnalysisFacade;
  @Autowired private MemberRepository memberRepository;
  @Autowired private StoreRepository storeRepository;
  @Autowired private AnalysisRequestRepository analysisRequestRepository;

  @DynamicPropertySource
  static void aiServerProperties(DynamicPropertyRegistry registry) {
    registry.add("ai.fastapi.base-url", () -> AI_SERVER.url("/").toString().replaceAll("/$", ""));
    registry.add("server.port", () -> SERVER_PORT);
    registry.add("ai.callback.base-url", () -> "http://localhost:" + SERVER_PORT);
  }

  @AfterAll
  static void tearDown() throws IOException {
    AI_SERVER.shutdown();
  }

  @BeforeEach
  void setUp() {
    AI_SERVER.setDispatcher(new SwotCallbackBeforeResponseDispatcher());
  }

  @Test
  @DisplayName("AI 서버가 응답하기 전에 1차 콜백을 보내도 콜백이 성공하고 상태가 SWOT_PROCESSING이 된다")
  void firstCallbackSucceedsWhenSentBeforeAiServerResponds() {
    // given
    Member member = memberRepository.save(MemberFixture.member());
    Store store = storeRepository.save(StoreFixture.store(member));

    // when
    String requestId =
        aiAnalysisFacade
            .analyzeStore(new AnalysisReqDTO.AiAnalysisDTO(store.getId(), false), member.getEmail())
            .getRequestId();

    // then
    HttpResponse<String> callback = firstCallbackResponse.get();
    assertThat(callback).isNotNull();
    assertThat(callback.statusCode()).as("1차 콜백 응답: %s", callback.body()).isEqualTo(200);
    assertThat(analysisRequestRepository.findByRequestId(requestId))
        .hasValueSatisfying(
            request -> assertThat(request.getStatus()).isEqualTo(AnalysisStatus.SWOT_PROCESSING));
  }

  /** 분석 요청을 받으면 본문의 콜백 URL로 1차 콜백을 동기로 보내고, 그 응답을 받은 뒤에 200을 반환한다 */
  private class SwotCallbackBeforeResponseDispatcher extends Dispatcher {

    @Override
    public MockResponse dispatch(RecordedRequest request) {
      try {
        JsonNode body = OBJECT_MAPPER.readTree(request.getBody().readUtf8());
        String callbackBody =
            OBJECT_MAPPER.writeValueAsString(
                OBJECT_MAPPER
                    .createObjectNode()
                    .put("isSuccess", true)
                    .put("code", "COMMON200")
                    .put("message", "SWOT 분석 시작")
                    .put("request_id", body.get("requestId").asText())
                    .put("status", "SWOT_PROCESSING")
                    .putNull("result"));
        URI callbackUri = URI.create(body.get("swotCallbackUrl").asText());
        HttpRequest.Builder callback =
            HttpRequest.newBuilder(callbackUri)
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(callbackBody));
        InternalApiRequests.signedJsonHeaders(callbackUri.getPath(), callbackBody)
            .forEach((name, values) -> callback.header(name, values.get(0)));
        firstCallbackResponse.set(
            HTTP_CLIENT.send(callback.build(), HttpResponse.BodyHandlers.ofString()));
      } catch (IOException e) {
        throw new IllegalStateException(e);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException(e);
      }
      return new MockResponse().setResponseCode(200);
    }
  }

  private static int freePort() {
    try (ServerSocket socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
