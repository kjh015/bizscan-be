package com.umc9th.bizscan.global.security.internal;

import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

/**
 * 처리한 서버 간 요청의 nonce를 Redis에 저장한다. 서버가 여러 대여도 Redis를 공유하므로 같은 nonce는 한 번만 저장된다.
 *
 * <p>확인과 저장을 {@code SET NX} 한 번으로 처리한다. 존재 여부를 먼저 조회한 뒤 저장하면, 같은 nonce로 동시에 온 두 요청이 모두 통과할 수 있다.
 */
@Repository
public class InternalApiNonceRepository {

  private static final String KEY_PREFIX = "internal:nonce:";

  private final StringRedisTemplate redisTemplate;

  public InternalApiNonceRepository(StringRedisTemplate redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  /** nonce가 없으면 {@code ttl} 동안 저장하고 true를, 이미 있으면 false를 반환한다 */
  public boolean saveIfAbsent(String nonce, Duration ttl) {
    Boolean saved = redisTemplate.opsForValue().setIfAbsent(KEY_PREFIX + nonce, "1", ttl);
    return Boolean.TRUE.equals(saved);
  }
}
