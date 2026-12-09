package com.umc9th.bizscan.global.security.internal;

import java.io.ByteArrayOutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Spring과 AI 서버 사이의 요청 서명을 만들고 확인한다. AI 서버({@code bizscan-ai}의 {@code app/utils/signing.py})와 같은
 * 규격이다.
 *
 * <pre>
 * X-Bizscan-Timestamp: &lt;epoch seconds&gt;
 * X-Bizscan-Nonce: &lt;16바이트 난수, 소문자 16진수 32자&gt;
 * X-Bizscan-Signature: v1=&lt;hex(HMAC-SHA256(secret, canonical))&gt;
 *
 * canonical = timestamp \n nonce \n METHOD \n path \n 정렬한 query \n hex(SHA-256(본문 바이트))
 * </pre>
 *
 * <p>nonce는 요청마다 새로 만든다. 받는 쪽은 처리한 nonce를 기억해 같은 nonce가 다시 오면 재전송으로 거부한다. 서명에 nonce가 들어가므로 가로챈 요청의
 * nonce만 바꿔 다시 보낼 수 없고, 같은 초에 같은 본문을 보낸 정당한 두 요청은 nonce가 달라 둘 다 받는다.
 *
 * <p>메서드와 경로를 서명에 넣어 한 엔드포인트의 서명을 다른 엔드포인트에 재사용하지 못하게 한다. 경로와 query는 전송된 그대로(인코딩된 채) 받는다. query는
 * 이름·값을 디코딩한 뒤 RFC 3986 규칙으로 다시 인코딩해 정렬하므로, 두 서버의 HTTP 라이브러리가 공백을 {@code +}나 {@code %20} 중 무엇으로 보내든
 * 같은 문자열이 된다.
 */
@Component
public class InternalApiSigner {

  public static final String TIMESTAMP_HEADER = "X-Bizscan-Timestamp";
  public static final String NONCE_HEADER = "X-Bizscan-Nonce";
  public static final String SIGNATURE_HEADER = "X-Bizscan-Signature";

  private static final Pattern NONCE_PATTERN = Pattern.compile("[0-9a-f]{32}");
  private static final int NONCE_BYTES = 16;
  private static final SecureRandom RANDOM = new SecureRandom();

  private static final String VERSION_PREFIX = "v1=";
  private static final String ALGORITHM = "HmacSHA256";
  private static final HexFormat HEX = HexFormat.of();

  private final SecretKeySpec key;

  public InternalApiSigner(InternalApiProperties properties) {
    this.key =
        new SecretKeySpec(properties.getSecret().getBytes(StandardCharsets.UTF_8), ALGORITHM);
  }

  /** 새 nonce를 만든다(16바이트 난수, 소문자 16진수 32자) */
  public static String newNonce() {
    byte[] bytes = new byte[NONCE_BYTES];
    RANDOM.nextBytes(bytes);
    return HEX.formatHex(bytes);
  }

  /** 규격에 맞는 nonce면 true를 반환한다. 길이를 제한해 재전송 기록 키가 커지지 않게 한다 */
  public static boolean isValidNonce(String nonce) {
    return nonce != null && NONCE_PATTERN.matcher(nonce).matches();
  }

  /**
   * @param rawQuery 인코딩된 query 문자열({@code ?} 뒤). 없으면 null
   * @throws IllegalArgumentException query의 퍼센트 인코딩이 깨져 있으면
   */
  public String sign(
      long timestamp, String nonce, String method, String rawPath, String rawQuery, byte[] body) {
    return VERSION_PREFIX
        + HEX.formatHex(hmac(canonical(timestamp, nonce, method, rawPath, rawQuery, body)));
  }

  /**
   * 서명이 맞으면 true를 반환한다. 걸린 시간으로 서명값을 짐작하지 못하게 끝까지 비교한다.
   *
   * @throws IllegalArgumentException query의 퍼센트 인코딩이 깨져 있으면
   */
  public boolean matches(
      String signature,
      long timestamp,
      String nonce,
      String method,
      String rawPath,
      String rawQuery,
      byte[] body) {
    byte[] expected =
        sign(timestamp, nonce, method, rawPath, rawQuery, body).getBytes(StandardCharsets.UTF_8);
    return MessageDigest.isEqual(expected, signature.getBytes(StandardCharsets.UTF_8));
  }

  static String canonical(
      long timestamp, String nonce, String method, String rawPath, String rawQuery, byte[] body) {
    return String.join(
        "\n",
        Long.toString(timestamp),
        nonce,
        method.toUpperCase(),
        rawPath,
        canonicalQuery(rawQuery),
        HEX.formatHex(sha256(body)));
  }

  /**
   * @throws IllegalArgumentException 퍼센트 인코딩이 깨져 있으면
   */
  static String canonicalQuery(String rawQuery) {
    if (rawQuery == null || rawQuery.isEmpty()) {
      return "";
    }
    List<Map.Entry<String, String>> pairs = new ArrayList<>();
    for (String part : rawQuery.split("&")) {
      if (part.isEmpty()) {
        continue;
      }
      int eq = part.indexOf('=');
      String name = eq < 0 ? part : part.substring(0, eq);
      String value = eq < 0 ? "" : part.substring(eq + 1);
      pairs.add(Map.entry(reencode(name), reencode(value)));
    }
    return pairs.stream()
        .sorted(
            Map.Entry.<String, String>comparingByKey().thenComparing(Map.Entry.comparingByValue()))
        .map(pair -> pair.getKey() + "=" + pair.getValue())
        .collect(Collectors.joining("&"));
  }

  private static String reencode(String encoded) {
    byte[] bytes =
        URLDecoder.decode(encoded, StandardCharsets.UTF_8).getBytes(StandardCharsets.UTF_8);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (byte b : bytes) {
      if (isUnreserved(b)) {
        out.write(b);
      } else {
        out.writeBytes(
            ("%" + HEX.withUpperCase().toHexDigits(b)).getBytes(StandardCharsets.US_ASCII));
      }
    }
    return out.toString(StandardCharsets.US_ASCII);
  }

  private static boolean isUnreserved(byte b) {
    return (b >= 'A' && b <= 'Z')
        || (b >= 'a' && b <= 'z')
        || (b >= '0' && b <= '9')
        || b == '-'
        || b == '.'
        || b == '_'
        || b == '~';
  }

  private byte[] hmac(String data) {
    try {
      // Mac은 스레드 간에 공유할 수 없으므로 요청마다 만든다
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(key);
      return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] sha256(byte[] bytes) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(bytes);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }
}
