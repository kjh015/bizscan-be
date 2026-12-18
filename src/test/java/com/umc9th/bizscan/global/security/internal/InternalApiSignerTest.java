package com.umc9th.bizscan.global.security.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 서명 규격을 고정 입력과 기대값(테스트 벡터)으로 확인한다. AI 서버의 {@code tests/test_signing.py}에 같은 벡터가 있어, 두 서버가 같은 입력에
 * 같은 서명을 만드는지 함께 확인한다. 기대값은 구현과 별개로 계산해 적었다.
 */
class InternalApiSignerTest {

  private static final String SECRET = "bizscan-signing-test-vector-secret-0001";
  private static final long TIMESTAMP = 1765180800L;
  private static final String NONCE = "c9f0f895fb98ab9159f51fd0297e236d";

  private static final String CALLBACK_PATH = "/api/analysis/callback/swots";
  private static final String CALLBACK_BODY =
      "{\"request_id\":\"550e8400-e29b-41d4-a716-446655440000\",\"status\":\"SWOT_PROCESSING\"}";
  private static final String CALLBACK_SIGNATURE =
      "v1=2e0e2ef2130581816346d9c93d47e43ce0113e7263b7b3db75be147cd5a1efba";

  private static final String SUMMARY_PATH = "/api/swot/summary";
  private static final String SUMMARY_QUERY =
      "keyword=%EC%84%B1%EC%88%98%EB%8F%99+%EC%B9%B4%ED%8E%98&category=%EC%B9%B4%ED%8E%98"
          + "&address=%EC%84%9C%EC%9A%B8%20%EC%84%B1%EB%8F%99%EA%B5%AC&storeName=";
  private static final String SUMMARY_CANONICAL_QUERY =
      "address=%EC%84%9C%EC%9A%B8%20%EC%84%B1%EB%8F%99%EA%B5%AC&category=%EC%B9%B4%ED%8E%98"
          + "&keyword=%EC%84%B1%EC%88%98%EB%8F%99%20%EC%B9%B4%ED%8E%98&storeName=";
  private static final String SUMMARY_SIGNATURE =
      "v1=f1d4638945147d2b2ff32ac45915d820c2c6bcca25870ccbbef8e3d2ad082b4d";

  private InternalApiSigner signer;

  @BeforeEach
  void setUp() {
    InternalApiProperties properties = new InternalApiProperties();
    properties.setSecret(SECRET);
    signer = new InternalApiSigner(properties);
  }

  @Test
  @DisplayName("query 없는 POST 콜백은 테스트 벡터와 같은 서명을 만든다")
  void signMatchesCallbackTestVector() {
    // when
    String signature =
        signer.sign(TIMESTAMP, NONCE, "POST", CALLBACK_PATH, null, utf8(CALLBACK_BODY));

    // then
    assertThat(signature).isEqualTo(CALLBACK_SIGNATURE);
  }

  @Test
  @DisplayName("한글 query가 있는 GET 요청은 테스트 벡터와 같은 서명을 만든다")
  void signMatchesSummaryTestVector() {
    // when
    String signature =
        signer.sign(TIMESTAMP, NONCE, "GET", SUMMARY_PATH, SUMMARY_QUERY, new byte[0]);

    // then
    assertThat(signature).isEqualTo(SUMMARY_SIGNATURE);
  }

  @Test
  @DisplayName("query는 이름순으로 정렬하고 공백을 %20으로 다시 인코딩한다")
  void canonicalQuerySortsAndReencodes() {
    // when
    String canonical = InternalApiSigner.canonicalQuery(SUMMARY_QUERY);

    // then
    assertThat(canonical).isEqualTo(SUMMARY_CANONICAL_QUERY);
  }

  @Test
  @DisplayName("공백을 +로 보내든 %20으로 보내든 같은 서명이 된다")
  void signIsSameForPlusAndPercentEncodedSpace() {
    // when
    String plus = signer.sign(TIMESTAMP, NONCE, "GET", SUMMARY_PATH, "q=a+b", new byte[0]);
    String percent = signer.sign(TIMESTAMP, NONCE, "GET", SUMMARY_PATH, "q=a%20b", new byte[0]);

    // then
    assertThat(plus).isEqualTo(percent);
  }

  @Test
  @DisplayName("퍼센트 인코딩이 깨진 query는 IllegalArgumentException을 던진다")
  void signFailsWhenQueryEncodingIsBroken() {
    // when & then
    assertThatThrownBy(
            () -> signer.sign(TIMESTAMP, NONCE, "GET", SUMMARY_PATH, "q=%zz", new byte[0]))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("같은 입력의 서명이면 matches가 true를, 한 글자라도 다르면 false를 반환한다")
  void matchesComparesWholeSignature() {
    // given
    String wrong = CALLBACK_SIGNATURE.substring(0, CALLBACK_SIGNATURE.length() - 1) + "1";

    // when
    boolean right =
        signer.matches(
            CALLBACK_SIGNATURE, TIMESTAMP, NONCE, "POST", CALLBACK_PATH, null, utf8(CALLBACK_BODY));
    boolean tampered =
        signer.matches(wrong, TIMESTAMP, NONCE, "POST", CALLBACK_PATH, null, utf8(CALLBACK_BODY));

    // then
    assertThat(right).isTrue();
    assertThat(tampered).isFalse();
  }

  @Test
  @DisplayName("nonce만 달라도 서명이 달라진다")
  void signDiffersWhenNonceDiffers() {
    // when
    String original =
        signer.sign(TIMESTAMP, NONCE, "POST", CALLBACK_PATH, null, utf8(CALLBACK_BODY));
    String other =
        signer.sign(
            TIMESTAMP,
            "00000000000000000000000000000000",
            "POST",
            CALLBACK_PATH,
            null,
            utf8(CALLBACK_BODY));

    // then
    assertThat(other).isNotEqualTo(original);
  }

  @Test
  @DisplayName("새로 만든 nonce는 규격(소문자 16진수 32자)에 맞고 매번 다르다")
  void newNonceIsValidAndUnique() {
    // when
    String first = InternalApiSigner.newNonce();
    String second = InternalApiSigner.newNonce();

    // then
    assertThat(InternalApiSigner.isValidNonce(first)).isTrue();
    assertThat(InternalApiSigner.isValidNonce(second)).isTrue();
    assertThat(first).isNotEqualTo(second);
  }

  @ParameterizedTest(name = "nonce \"{0}\"는 규격에 맞지 않는다")
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "c9f0f895fb98ab9159f51fd0297e236",
        "c9f0f895fb98ab9159f51fd0297e236d0",
        "C9F0F895FB98AB9159F51FD0297E236D",
        "c9f0f895fb98ab9159f51fd0297e236g",
        "internal:sig:aaaaaaaaaaaaaaaaaa"
      })
  void isValidNonceRejectsMalformedValues(String nonce) {
    // when & then
    assertThat(InternalApiSigner.isValidNonce(nonce)).isFalse();
  }

  private static byte[] utf8(String value) {
    return value.getBytes(StandardCharsets.UTF_8);
  }
}
