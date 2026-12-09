package com.umc9th.bizscan.testsupport;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * 통합 테스트에서 AI 서버처럼 서명한 요청 헤더를 만든다.
 *
 * <p>운영 코드의 서명기를 사용하지 않고 규격대로 따로 계산한다. 두 구현이 같은 실수를 하면 테스트가 잡지 못하기 때문이다. 쿼리가 없는 요청(콜백)만 지원한다.
 */
public final class InternalApiRequests {

  /** {@code application-test.yml}의 {@code internal-api.secret}과 같은 값이다 */
  public static final String TEST_SECRET = "test-only-internal-api-secret-for-bizscan-integration";

  public static final String TIMESTAMP_HEADER = "X-Bizscan-Timestamp";
  public static final String NONCE_HEADER = "X-Bizscan-Nonce";
  public static final String SIGNATURE_HEADER = "X-Bizscan-Signature";

  private static final SecureRandom RANDOM = new SecureRandom();

  private InternalApiRequests() {}

  /** 지금 시각과 새 nonce로 서명한 JSON POST 헤더를 반환한다. AI 서버처럼 요청마다 nonce가 다르다 */
  public static HttpHeaders signedJsonHeaders(String path, String body) {
    return signedJsonHeaders(path, body, Instant.now().getEpochSecond(), TEST_SECRET);
  }

  public static HttpHeaders signedJsonHeaders(
      String path, String body, long timestamp, String secret) {
    return signedJsonHeaders(path, body, timestamp, newNonce(), secret);
  }

  public static HttpHeaders signedJsonHeaders(
      String path, String body, long timestamp, String nonce, String secret) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.set(TIMESTAMP_HEADER, Long.toString(timestamp));
    headers.set(NONCE_HEADER, nonce);
    headers.set(SIGNATURE_HEADER, signature("POST", path, body, timestamp, nonce, secret));
    return headers;
  }

  /** 16바이트 난수를 소문자 16진수 32자로 만든다 */
  public static String newNonce() {
    byte[] bytes = new byte[16];
    RANDOM.nextBytes(bytes);
    return HexFormat.of().formatHex(bytes);
  }

  public static String signature(
      String method, String path, String body, long timestamp, String nonce, String secret) {
    String canonical =
        timestamp
            + "\n"
            + nonce
            + "\n"
            + method
            + "\n"
            + path
            + "\n"
            + "\n"
            + HexFormat.of().formatHex(sha256(body.getBytes(StandardCharsets.UTF_8)));
    return "v1=" + HexFormat.of().formatHex(hmacSha256(secret, canonical));
  }

  private static byte[] sha256(byte[] bytes) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(bytes);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] hmacSha256(String secret, String data) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException | InvalidKeyException e) {
      throw new IllegalStateException(e);
    }
  }
}
