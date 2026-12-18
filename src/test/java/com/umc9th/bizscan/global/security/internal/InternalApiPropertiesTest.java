package com.umc9th.bizscan.global.security.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.util.unit.DataSize;

class InternalApiPropertiesTest {

  @ParameterizedTest(name = "키가 \"{0}\"이면 기동하지 않는다")
  @NullAndEmptySource
  @ValueSource(strings = {"0123456789abcdef0123456789abcde"})
  void afterPropertiesSetFailsWhenSecretIsShorterThan32Bytes(String secret) {
    // given
    InternalApiProperties properties = new InternalApiProperties();
    properties.setSecret(secret);

    // when & then
    assertThatThrownBy(properties::afterPropertiesSet).isInstanceOf(IllegalStateException.class);
  }

  @ParameterizedTest(name = "키가 \"{0}\"이면 기동한다")
  @ValueSource(strings = {"0123456789abcdef0123456789abcdef"})
  void afterPropertiesSetPassesWhenSecretIs32BytesOrLonger(String secret) {
    // given
    InternalApiProperties properties = new InternalApiProperties();
    properties.setSecret(secret);

    // when & then
    assertThatCode(properties::afterPropertiesSet).doesNotThrowAnyException();
  }

  @ParameterizedTest(name = "본문 상한이 {0}바이트면 기동하지 않는다")
  @ValueSource(longs = {0L, -1L, Integer.MAX_VALUE})
  void afterPropertiesSetFailsWhenMaxBodySizeIsOutOfRange(long bytes) {
    // given
    InternalApiProperties properties = new InternalApiProperties();
    properties.setSecret("0123456789abcdef0123456789abcdef");
    properties.setMaxBodySize(DataSize.ofBytes(bytes));

    // when & then
    assertThatThrownBy(properties::afterPropertiesSet).isInstanceOf(IllegalStateException.class);
  }

  @Test
  @DisplayName("본문 상한을 정하지 않으면 1MB를 사용한다")
  void maxBodySizeDefaultsToOneMegabyte() {
    assertThat(new InternalApiProperties().getMaxBodySize()).isEqualTo(DataSize.ofMegabytes(1));
  }
}
