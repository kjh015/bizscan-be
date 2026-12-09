package com.umc9th.bizscan.testsupport;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.lifecycle.Startables;

/**
 * MySQL·Redis 컨테이너를 실행하는 통합 테스트의 공통 설정.
 *
 * <p>컨테이너는 JVM당 한 번만 실행하고 모든 하위 테스트가 공유한다(같은 설정이면 Spring 컨텍스트도 캐시된다). 웹 서버가 필요한 테스트는 하위 클래스에
 * {@code @SpringBootTest(webEnvironment = RANDOM_PORT)}를 다시 지정한다.
 *
 * <p>MySQL은 커밋 전 행이 다른 트랜잭션에 보이지 않는 동작(REPEATABLE READ)을 그대로 재현해야 하므로 H2로 바꾸지 않는다. {@code
 * RedisConfig}가 {@code spring.data.redis.host/port}로 연결 팩토리를 직접 만들어 {@code @ServiceConnection}의 연결
 * 정보를 사용하지 않으므로, Redis 주소는 {@code @DynamicPropertySource}로 넣는다.
 */
@Tag("integration")
@SpringBootTest
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {

  @ServiceConnection static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0");

  static final GenericContainer<?> REDIS =
      new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

  static {
    Startables.deepStart(MYSQL, REDIS).join();
  }

  @DynamicPropertySource
  static void containerProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.data.redis.host", REDIS::getHost);
    registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
  }
}
