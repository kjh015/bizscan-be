package com.umc9th.bizscan.global.security.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc9th.bizscan.testsupport.IntegrationTestSupport;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

/**
 * AI 서버만 호출하는 경로의 권한 규칙이 서명 필터와 별개로 접근을 차단하는지 확인한다.
 *
 * <p>서명 필터는 거부할 때 요청을 끝내므로, 실제 요청으로는 권한 규칙까지 가는 경우를 만들 수 없다. 그래서 보안 필터 체인의 권한 판정기를 가져와 인증 정보별로 직접
 * 판정을 요청한다. 서명 필터의 경로 목록에서 어떤 경로가 빠지더라도 권한 규칙이 거부해야 한다.
 */
class InternalApiAuthorizationIntegrationTest extends IntegrationTestSupport {

  @Autowired private SecurityFilterChain securityFilterChain;

  @ParameterizedTest(name = "{0}: 인증 정보가 없으면 거부한다")
  @ValueSource(
      strings = {
        "/api/analysis/callback/swots",
        "/api/analysis/callback/fail",
        "/api/swot/summary"
      })
  void anonymousIsDenied(String path) {
    // given
    Authentication anonymous =
        new AnonymousAuthenticationToken(
            "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

    // when & then
    assertThat(decide(anonymous, path)).isFalse();
  }

  @ParameterizedTest(name = "{0}: 회원 JWT로 인증한 사용자도 거부한다")
  @ValueSource(
      strings = {
        "/api/analysis/callback/swots",
        "/api/analysis/callback/fail",
        "/api/swot/summary"
      })
  void memberIsDenied(String path) {
    // given
    Authentication member =
        UsernamePasswordAuthenticationToken.authenticated(
            "member", null, List.of(new SimpleGrantedAuthority("ROLE_MEMBER")));

    // when & then
    assertThat(decide(member, path)).isFalse();
  }

  @ParameterizedTest(name = "{0}: 서명을 통과해 INTERNAL_API 역할을 받은 요청은 허용한다")
  @ValueSource(
      strings = {
        "/api/analysis/callback/swots",
        "/api/analysis/callback/fail",
        "/api/swot/summary"
      })
  void internalApiRoleIsGranted(String path) {
    // given
    Authentication internal =
        UsernamePasswordAuthenticationToken.authenticated(
            "ai-server",
            null,
            List.of(new SimpleGrantedAuthority("ROLE_" + InternalApiSignatureFilter.ROLE)));

    // when & then
    assertThat(decide(internal, path)).isTrue();
  }

  /** 보안 필터 체인의 권한 판정기에 이 인증 정보로 이 경로를 허용하는지 묻는다. */
  private boolean decide(Authentication authentication, String path) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
    request.setServletPath(path);
    AuthorizationResult result = authorizationManager().authorize(() -> authentication, request);
    return result != null && result.isGranted();
  }

  @SuppressWarnings("unchecked")
  private AuthorizationManager<HttpServletRequest> authorizationManager() {
    return securityFilterChain.getFilters().stream()
        .filter(AuthorizationFilter.class::isInstance)
        .map(AuthorizationFilter.class::cast)
        .findFirst()
        .map(f -> (AuthorizationManager<HttpServletRequest>) f.getAuthorizationManager())
        .orElseThrow();
  }
}
