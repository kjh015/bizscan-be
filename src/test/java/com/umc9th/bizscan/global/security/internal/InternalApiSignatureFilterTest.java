package com.umc9th.bizscan.global.security.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.umc9th.bizscan.global.apiPayload.code.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 서명 검증 필터가 거부 사유별로 401·413과 에러 코드를 반환하고, 통과한 요청의 본문을 컨트롤러가 그대로 읽을 수 있는지 확인한다.
 *
 * <p>요청과 서명은 {@link InternalApiSignerTest}의 콜백 테스트 벡터를 사용한다.
 */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class InternalApiSignatureFilterTest {

  private static final String SECRET = "bizscan-signing-test-vector-secret-0001";
  private static final String OTHER_SECRET = "bizscan-signing-test-vector-secret-9999";
  private static final long TIMESTAMP = 1765180800L;
  private static final String NONCE = "c9f0f895fb98ab9159f51fd0297e236d";
  private static final String PATH = "/api/analysis/callback/swots";
  private static final String BODY =
      "{\"request_id\":\"550e8400-e29b-41d4-a716-446655440000\",\"status\":\"SWOT_PROCESSING\"}";
  private static final String SIGNATURE =
      "v1=2e0e2ef2130581816346d9c93d47e43ce0113e7263b7b3db75be147cd5a1efba";
  private static final long WITHIN_SKEW_SECONDS = 300;
  private static final long OUT_OF_SKEW_SECONDS = 301;
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
  private static final int MAX_BODY_BYTES = 1024 * 1024;
  // 설정 기본값(internal-api.replay-ttl)이다. 필터가 이 값을 그대로 저장소에 전달하는지도 함께 확인한다
  private static final Duration REPLAY_TTL = Duration.ofSeconds(600);

  @Mock private InternalApiNonceRepository nonceRepository;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  @DisplayName("서명을 통과한 요청은 INTERNAL_API 역할로 인증된 채 다음 단계로 간다")
  void signedRequestIsAuthenticatedWithInternalRole() throws Exception {
    // given
    given(nonceRepository.saveIfAbsent(NONCE, REPLAY_TTL)).willReturn(true);
    AtomicReference<Authentication> seen = new AtomicReference<>();
    FilterChain chain =
        (req, res) -> seen.set(SecurityContextHolder.getContext().getAuthentication());

    // when
    filter(SECRET, TIMESTAMP)
        .run(request(PATH, BODY, Long.toString(TIMESTAMP), NONCE, SIGNATURE), chain);

    // then
    assertThat(seen.get()).isNotNull();
    assertThat(seen.get().isAuthenticated()).isTrue();
    assertThat(seen.get().getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactly("ROLE_" + InternalApiSignatureFilter.ROLE);
  }

  @Test
  @DisplayName("거부한 요청은 인증 정보를 남기지 않는다")
  void rejectedRequestIsNotAuthenticated() throws Exception {
    // when
    filter(OTHER_SECRET, TIMESTAMP)
        .run(
            request(PATH, BODY, Long.toString(TIMESTAMP), NONCE, SIGNATURE), new MockFilterChain());

    // then
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  @DisplayName("서명이 맞고 처음 받은 요청이면 통과시키고 컨트롤러가 본문을 그대로 읽는다")
  void signedRequestPassesWithBody() throws Exception {
    // given
    given(nonceRepository.saveIfAbsent(NONCE, REPLAY_TTL)).willReturn(true);
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP + WITHIN_SKEW_SECONDS)
            .run(request(PATH, BODY, Long.toString(TIMESTAMP), NONCE, SIGNATURE), chain);

    // then
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(chain.getRequest()).isNotNull();
    assertThat(
            new String(chain.getRequest().getInputStream().readAllBytes(), StandardCharsets.UTF_8))
        .isEqualTo(BODY);
  }

  @Test
  @DisplayName("서명 헤더가 없으면 INTERNAL_SIGNATURE_MISSING으로 거부한다")
  void requestWithoutHeadersIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP).run(request(PATH, BODY, null, null, null), chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_MISSING);
  }

  @Test
  @DisplayName("nonce 헤더만 없어도 INTERNAL_SIGNATURE_MISSING으로 거부한다")
  void requestWithoutNonceIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP)
            .run(request(PATH, BODY, Long.toString(TIMESTAMP), null, SIGNATURE), chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_MISSING);
  }

  @Test
  @DisplayName("nonce 형식이 규격과 다르면 INTERNAL_SIGNATURE_INVALID로 거부한다")
  void requestWithMalformedNonceIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP)
            .run(request(PATH, BODY, Long.toString(TIMESTAMP), "not-a-nonce", SIGNATURE), chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_INVALID);
  }

  @Test
  @DisplayName("가로챈 요청의 nonce만 바꿔 보내면 서명이 맞지 않아 INTERNAL_SIGNATURE_INVALID로 거부한다")
  void requestWithSwappedNonceIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP)
            .run(
                request(
                    PATH,
                    BODY,
                    Long.toString(TIMESTAMP),
                    "00000000000000000000000000000000",
                    SIGNATURE),
                chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_INVALID);
  }

  @Test
  @DisplayName("서명 시각이 300초보다 오래됐으면 INTERNAL_SIGNATURE_EXPIRED로 거부한다")
  void requestSignedTooLongAgoIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP + OUT_OF_SKEW_SECONDS)
            .run(request(PATH, BODY, Long.toString(TIMESTAMP), NONCE, SIGNATURE), chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_EXPIRED);
  }

  @Test
  @DisplayName("서명 시각이 300초보다 미래면 INTERNAL_SIGNATURE_EXPIRED로 거부한다")
  void requestSignedInFarFutureIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP - OUT_OF_SKEW_SECONDS)
            .run(request(PATH, BODY, Long.toString(TIMESTAMP), NONCE, SIGNATURE), chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_EXPIRED);
  }

  @Test
  @DisplayName("서명 시각이 숫자가 아니면 INTERNAL_SIGNATURE_INVALID로 거부한다")
  void requestWithNonNumericTimestampIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP).run(request(PATH, BODY, "yesterday", NONCE, SIGNATURE), chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_INVALID);
  }

  @Test
  @DisplayName("본문을 1바이트 바꾸면 INTERNAL_SIGNATURE_INVALID로 거부한다")
  void tamperedBodyIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();
    String tampered = BODY.replace("SWOT_PROCESSING", "SWOT_PROCESSINH");

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP)
            .run(request(PATH, tampered, Long.toString(TIMESTAMP), NONCE, SIGNATURE), chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_INVALID);
  }

  @Test
  @DisplayName("다른 경로로 보내면 같은 서명이어도 INTERNAL_SIGNATURE_INVALID로 거부한다")
  void signatureForAnotherPathIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP)
            .run(
                request(
                    "/api/analysis/callback/fail",
                    BODY,
                    Long.toString(TIMESTAMP),
                    NONCE,
                    SIGNATURE),
                chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_INVALID);
  }

  @Test
  @DisplayName("다른 키를 사용하는 서버면 INTERNAL_SIGNATURE_INVALID로 거부한다")
  void requestSignedWithAnotherSecretIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(OTHER_SECRET, TIMESTAMP)
            .run(request(PATH, BODY, Long.toString(TIMESTAMP), NONCE, SIGNATURE), chain);

    // then
    assertRejected(response, chain, ErrorCode.INTERNAL_SIGNATURE_INVALID);
  }

  @Test
  @DisplayName("이미 처리한 nonce면 INTERNAL_SIGNATURE_REPLAYED로 거부한다")
  void replayedRequestIsRejected() throws Exception {
    // given
    given(nonceRepository.saveIfAbsent(NONCE, REPLAY_TTL)).willReturn(false);
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP)
            .run(request(PATH, BODY, Long.toString(TIMESTAMP), NONCE, SIGNATURE), chain);

    // then
    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(codeOf(response)).isEqualTo(ErrorCode.INTERNAL_SIGNATURE_REPLAYED.getCode());
    assertThat(chain.getRequest()).isNull();
  }

  @Test
  @DisplayName("본문이 허용 크기를 넘으면 서명이 맞아도 INTERNAL_BODY_TOO_LARGE로 거부한다")
  void bodyLargerThanLimitIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();
    String body = paddedBody(MAX_BODY_BYTES + 1);

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP)
            .run(request(PATH, body, Long.toString(TIMESTAMP), NONCE, sign(body)), chain);

    // then
    assertRejected(response, chain, 413, ErrorCode.INTERNAL_BODY_TOO_LARGE);
  }

  @Test
  @DisplayName("본문이 허용 크기와 같으면 통과시키고 컨트롤러가 본문을 그대로 읽는다")
  void bodyAtLimitPasses() throws Exception {
    // given
    given(nonceRepository.saveIfAbsent(NONCE, REPLAY_TTL)).willReturn(true);
    MockFilterChain chain = new MockFilterChain();
    String body = paddedBody(MAX_BODY_BYTES);

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP)
            .run(request(PATH, body, Long.toString(TIMESTAMP), NONCE, sign(body)), chain);

    // then
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(chain.getRequest().getInputStream().readAllBytes()).hasSize(MAX_BODY_BYTES);
  }

  @Test
  @DisplayName("Content-Length가 허용 크기를 넘으면 본문을 읽지 않고 INTERNAL_BODY_TOO_LARGE로 거부한다")
  void declaredLengthLargerThanLimitIsRejectedWithoutReading() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();
    MockHttpServletRequest request =
        fill(
            new LengthOverridingRequest(PATH, MAX_BODY_BYTES + 1L, false),
            BODY,
            Long.toString(TIMESTAMP),
            NONCE,
            SIGNATURE);

    // when
    MockHttpServletResponse response = filter(SECRET, TIMESTAMP).run(request, chain);

    // then
    assertRejected(response, chain, 413, ErrorCode.INTERNAL_BODY_TOO_LARGE);
  }

  @Test
  @DisplayName("길이를 알리지 않고 보낸 본문(chunked)도 읽다가 허용 크기를 넘으면 INTERNAL_BODY_TOO_LARGE로 거부한다")
  void undeclaredBodyLargerThanLimitIsRejected() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();
    String body = paddedBody(MAX_BODY_BYTES + 1);
    MockHttpServletRequest request =
        fill(
            new LengthOverridingRequest(PATH, -1L, true),
            body,
            Long.toString(TIMESTAMP),
            NONCE,
            sign(body));

    // when
    MockHttpServletResponse response = filter(SECRET, TIMESTAMP).run(request, chain);

    // then
    assertRejected(response, chain, 413, ErrorCode.INTERNAL_BODY_TOO_LARGE);
  }

  @Test
  @DisplayName("서명 검증 대상이 아닌 경로는 헤더가 없어도 그대로 통과시킨다")
  void unprotectedPathPassesWithoutHeaders() throws Exception {
    // given
    MockFilterChain chain = new MockFilterChain();

    // when
    MockHttpServletResponse response =
        filter(SECRET, TIMESTAMP).run(request("/api/members/me", "", null, null, null), chain);

    // then
    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(chain.getRequest()).isNotNull();
    verify(nonceRepository, never()).saveIfAbsent(anyString(), any());
  }

  @Test
  @DisplayName("거부하면 사유와 URI만 로그에 남기고 서명값·nonce는 남기지 않는다")
  void rejectionLogHasReasonButNoSignature(CapturedOutput output) throws Exception {
    // when
    filter(OTHER_SECRET, TIMESTAMP)
        .run(
            request(PATH, BODY, Long.toString(TIMESTAMP), NONCE, SIGNATURE), new MockFilterChain());

    // then
    assertThat(output.getOut())
        .contains("reason=INTERNAL_SIGNATURE_INVALID", "uri=" + PATH)
        .doesNotContain(SIGNATURE.substring(3))
        .doesNotContain(NONCE)
        .doesNotContain(BODY);
  }

  private void assertRejected(
      MockHttpServletResponse response, MockFilterChain chain, ErrorCode errorCode)
      throws Exception {
    assertRejected(response, chain, 401, errorCode);
  }

  private void assertRejected(
      MockHttpServletResponse response, MockFilterChain chain, int status, ErrorCode errorCode)
      throws Exception {
    assertThat(response.getStatus()).isEqualTo(status);
    assertThat(codeOf(response)).isEqualTo(errorCode.getCode());
    assertThat(chain.getRequest()).isNull();
    verify(nonceRepository, never()).saveIfAbsent(anyString(), any());
  }

  private FilterRunner filter(String secret, long nowEpochSeconds) {
    InternalApiProperties properties = new InternalApiProperties();
    properties.setSecret(secret);
    Clock clock = Clock.fixed(Instant.ofEpochSecond(nowEpochSeconds), ZoneOffset.UTC);
    InternalApiSignatureFilter filter =
        new InternalApiSignatureFilter(
            new InternalApiSigner(properties), nonceRepository, properties, clock);
    return (request, chain) -> {
      MockHttpServletResponse response = new MockHttpServletResponse();
      filter.doFilter(request, response, chain);
      return response;
    };
  }

  private static MockHttpServletRequest request(
      String path, String body, String timestamp, String nonce, String signature) {
    return fill(new MockHttpServletRequest("POST", path), body, timestamp, nonce, signature);
  }

  private static MockHttpServletRequest fill(
      MockHttpServletRequest request,
      String body,
      String timestamp,
      String nonce,
      String signature) {
    // 실제 서버처럼 DispatcherServlet이 "/"에 매핑되면 서블릿 경로가 요청 경로와 같다
    request.setServletPath(request.getRequestURI());
    request.setContentType("application/json");
    request.setContent(body.getBytes(StandardCharsets.UTF_8));
    if (timestamp != null) {
      request.addHeader(InternalApiSigner.TIMESTAMP_HEADER, timestamp);
    }
    if (nonce != null) {
      request.addHeader(InternalApiSigner.NONCE_HEADER, nonce);
    }
    if (signature != null) {
      request.addHeader(InternalApiSigner.SIGNATURE_HEADER, signature);
    }
    return request;
  }

  /** 콜백 테스트 벡터 본문 뒤에 공백을 붙여 정확히 {@code size}바이트인 JSON 본문을 만든다. */
  private static String paddedBody(int size) {
    return BODY + " ".repeat(size - BODY.getBytes(StandardCharsets.UTF_8).length);
  }

  private static String sign(String body) {
    InternalApiProperties properties = new InternalApiProperties();
    properties.setSecret(SECRET);
    return new InternalApiSigner(properties)
        .sign(TIMESTAMP, NONCE, "POST", PATH, null, body.getBytes(StandardCharsets.UTF_8));
  }

  private static String codeOf(MockHttpServletResponse response) throws Exception {
    return OBJECT_MAPPER.readTree(response.getContentAsString()).path("code").asText();
  }

  /** 요청이 알리는 본문 길이를 정한다. 길이를 알리지 않는 chunked 요청은 -1을 사용한다. 읽으면 안 되는 경우에는 본문을 읽는 순간 테스트를 실패시킨다. */
  private static class LengthOverridingRequest extends MockHttpServletRequest {

    private final long declaredLength;
    private final boolean readable;

    LengthOverridingRequest(String path, long declaredLength, boolean readable) {
      super("POST", path);
      this.declaredLength = declaredLength;
      this.readable = readable;
    }

    @Override
    public int getContentLength() {
      return declaredLength > Integer.MAX_VALUE ? -1 : (int) declaredLength;
    }

    @Override
    public long getContentLengthLong() {
      return declaredLength;
    }

    @Override
    public ServletInputStream getInputStream() {
      if (!readable) {
        throw new AssertionError("허용 크기를 넘는다고 알린 본문은 읽지 않아야 한다");
      }
      return super.getInputStream();
    }
  }

  @FunctionalInterface
  private interface FilterRunner {
    MockHttpServletResponse run(MockHttpServletRequest request, FilterChain chain) throws Exception;
  }
}
