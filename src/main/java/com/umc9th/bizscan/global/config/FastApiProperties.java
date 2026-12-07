package com.umc9th.bizscan.global.config;

import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "ai.fastapi")
public class FastApiProperties {

  private String baseUrl;
  private String analysisPath;
  private String diagnosisPath;

  /** AI 서버에 연결할 때 이 시간까지 기다린다 */
  private Duration connectTimeout = Duration.ofSeconds(2);

  /** 분석 요청의 응답을 이 시간까지 기다린다. AI 서버는 작업을 백그라운드로 넘기고 바로 응답하므로 짧게 둔다 */
  private Duration readTimeout = Duration.ofSeconds(5);

  /**
   * 벡터 API의 응답을 이 시간까지 기다린다. 요청마다 OpenAI 임베딩을 동기로 만든 뒤 Qdrant를 조회·저장하므로 분석 요청보다 길게 둔다
   */
  private Duration vectorReadTimeout = Duration.ofSeconds(10);
}
