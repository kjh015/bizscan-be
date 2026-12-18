package com.umc9th.bizscan.global.security.internal;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

/** 백엔드 서버와 AI 서버가 서로 보내는 요청에 서명할 때 사용하는 설정이다. */
@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "internal-api")
public class InternalApiProperties implements InitializingBean {

  static final int MIN_SECRET_BYTES = 32;

  /** 본문은 바이트 배열 하나에 담으므로 배열이 담을 수 있는 크기보다 크게 둘 수 없다 */
  static final long MAX_BODY_SIZE_LIMIT = Integer.MAX_VALUE - 8L;

  /** 두 서버가 같은 값을 사용한다. 짧으면 추측할 수 있으므로 32바이트보다 짧으면 기동하지 않는다 */
  private String secret;

  /** 서명 시각이 지금과 이만큼 넘게 차이 나면 거부한다 */
  private Duration allowedClockSkew = Duration.ofSeconds(300);

  /** 처리한 nonce를 이 시간 동안 기억해 같은 요청이 다시 오면 거부한다. 허용 시각 범위(앞뒤 합)를 포함하도록 설정한다 */
  private Duration replayTtl = Duration.ofSeconds(600);

  /**
   * 서명을 확인하려면 본문을 먼저 다 읽어야 하므로, 키가 없는 요청도 본문을 메모리에 올리게 된다. 이보다 큰 본문은 읽지 않고 거부한다. 콜백 본문은 가장 큰 것도 수
   * KB라 넉넉하게 설정한다
   */
  private DataSize maxBodySize = DataSize.ofMegabytes(1);

  @Override
  public void afterPropertiesSet() {
    if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
      throw new IllegalStateException(
          "internal-api.secret(INTERNAL_API_SECRET)은 " + MIN_SECRET_BYTES + "바이트 이상이어야 한다");
    }
    if (maxBodySize == null
        || maxBodySize.toBytes() <= 0
        || maxBodySize.toBytes() > MAX_BODY_SIZE_LIMIT) {
      throw new IllegalStateException(
          "internal-api.max-body-size는 0보다 크고 " + MAX_BODY_SIZE_LIMIT + "바이트 이하여야 한다");
    }
  }
}
