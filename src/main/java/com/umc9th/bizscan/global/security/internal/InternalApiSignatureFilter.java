package com.umc9th.bizscan.global.security.internal;

import com.umc9th.bizscan.global.apiPayload.code.ErrorCode;
import com.umc9th.bizscan.global.security.exception.CustomErrorSend;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * AI 서버만 호출하는 API(분석 콜백, 요약 데이터)에 서명한 요청만 통과시킨다.
 *
 * <p>헤더가 있는지, 서명 시각이 허용 범위 안인지, nonce 형식이 맞는지, 본문이 상한 안인지, 서명이 맞는지, 처음 받은 nonce인지 순서로 확인한다. 서명이 맞는
 * 요청의 nonce만 Redis에 기억하므로 위조 요청으로는 Redis를 채울 수 없다. 본문이 상한을 넘으면 413, 나머지 사유는 401을 반환하고, 로그에는 거부 사유와
 * URI만 남긴다(서명값·nonce·본문은 남기지 않는다).
 *
 * <p>모두 통과하면 {@link #ROLE} 역할로 인증 정보를 넣는다. 권한 규칙이 이 경로에 이 역할을 요구하므로, 이 필터의 경로 목록과 권한 규칙 중 한쪽이 어긋나도
 * 요청은 열리지 않고 거부된다.
 *
 * <p>서명을 확인하려면 본문을 먼저 다 읽어야 하므로, 본문 크기는 서명보다 먼저 검사한다. 그러지 않으면 키가 없는 쪽도 큰 본문으로 메모리를 채울 수 있다.
 *
 * <p>빈으로 등록하면 서블릿 필터로도 한 번 더 걸리므로 {@code SecurityConfig}가 직접 만들어 보안 필터 체인에만 넣는다.
 */
@Slf4j
public class InternalApiSignatureFilter extends OncePerRequestFilter {

  /** 서명을 통과한 요청이 받는 역할이다. 권한 규칙은 {@code hasRole}에 이 값을 사용한다 */
  public static final String ROLE = "INTERNAL_API";

  private static final String PRINCIPAL = "ai-server";
  private static final List<GrantedAuthority> AUTHORITIES =
      List.of(new SimpleGrantedAuthority("ROLE_" + ROLE));

  /** AI 서버만 호출하는 경로다. 서명 검사와 권한 규칙이 같은 목록을 사용한다 */
  public static final RequestMatcher PROTECTED =
      new OrRequestMatcher(
          new AntPathRequestMatcher("/api/analysis/callback/**"),
          new AntPathRequestMatcher("/api/swot/summary"));

  private final InternalApiSigner signer;
  private final InternalApiNonceRepository nonceRepository;
  private final InternalApiProperties properties;
  private final Clock clock;

  public InternalApiSignatureFilter(
      InternalApiSigner signer,
      InternalApiNonceRepository nonceRepository,
      InternalApiProperties properties,
      Clock clock) {
    this.signer = signer;
    this.nonceRepository = nonceRepository;
    this.properties = properties;
    this.clock = clock;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !PROTECTED.matches(request);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    // 1. 서명 헤더 3개가 모두 있는지 확인
    String timestampHeader = request.getHeader(InternalApiSigner.TIMESTAMP_HEADER);
    String nonce = request.getHeader(InternalApiSigner.NONCE_HEADER);
    String signature = request.getHeader(InternalApiSigner.SIGNATURE_HEADER);
    if (!StringUtils.hasText(timestampHeader)
        || !StringUtils.hasText(nonce)
        || !StringUtils.hasText(signature)) {
      reject(request, response, ErrorCode.INTERNAL_SIGNATURE_MISSING);
      return;
    }

    // 2. 서명 시각이 지금과 허용 범위 안인지 확인
    long timestamp;
    try {
      timestamp = Long.parseLong(timestampHeader.trim());
    } catch (NumberFormatException e) {
      reject(request, response, ErrorCode.INTERNAL_SIGNATURE_INVALID);
      return;
    }
    long skew = Math.abs(clock.instant().getEpochSecond() - timestamp);
    if (skew > properties.getAllowedClockSkew().toSeconds()) {
      reject(request, response, ErrorCode.INTERNAL_SIGNATURE_EXPIRED);
      return;
    }

    // 3. nonce 형식을 확인
    if (!InternalApiSigner.isValidNonce(nonce)) {
      reject(request, response, ErrorCode.INTERNAL_SIGNATURE_INVALID);
      return;
    }

    // 4. 본문이 상한 안인지 확인하며 읽는다. 상한은 기동할 때 int 범위 안인지 확인
    int maxBodyBytes = (int) properties.getMaxBodySize().toBytes();
    if (request.getContentLengthLong() > maxBodyBytes) {
      reject(request, response, ErrorCode.INTERNAL_BODY_TOO_LARGE);
      return;
    }
    CachedBodyHttpServletRequest cached;
    try {
      cached = new CachedBodyHttpServletRequest(request, maxBodyBytes);
    } catch (CachedBodyHttpServletRequest.BodyTooLargeException e) {
      // 길이를 알리지 않는 chunked 요청은 읽는 도중에야 상한을 넘었는지 알 수 있다
      reject(request, response, ErrorCode.INTERNAL_BODY_TOO_LARGE);
      return;
    }
    // 5. 서명이 맞는지 확인
    if (!signatureMatches(cached, signature, timestamp, nonce)) {
      reject(request, response, ErrorCode.INTERNAL_SIGNATURE_INVALID);
      return;
    }
    // 6. 처음 받은 nonce인지 확인하고 기록
    if (!nonceRepository.saveIfAbsent(nonce, properties.getReplayTtl())) {
      reject(request, response, ErrorCode.INTERNAL_SIGNATURE_REPLAYED);
      return;
    }
    // 7. 내부 API 역할로 인증. 세션을 사용하지 않으므로 요청이 끝나면 보안 필터 체인이 이 인증 정보를 지운다
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL, null, AUTHORITIES));
    SecurityContextHolder.setContext(context);
    // 8. 원래 요청의 본문을 이미 읽었으므로 래퍼를 전달한다
    filterChain.doFilter(cached, response);
  }

  private boolean signatureMatches(
      CachedBodyHttpServletRequest request, String signature, long timestamp, String nonce) {
    try {
      return signer.matches(
          signature,
          timestamp,
          nonce,
          request.getMethod(),
          request.getRequestURI(),
          request.getQueryString(),
          request.getBody());
    } catch (IllegalArgumentException e) {
      // query의 퍼센트 인코딩이 깨져 있으면 서명할 수 없는 요청이므로 서명 불일치로 처리한다
      return false;
    }
  }

  private void reject(HttpServletRequest request, HttpServletResponse response, ErrorCode code)
      throws IOException {
    log.warn("서버 간 요청을 거부한다: reason={}, uri={}", code.name(), request.getRequestURI());
    CustomErrorSend.handleException(response, code, null);
  }
}
