package com.umc9th.bizscan.global.config;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * AI 서버(FastAPI)를 부르는 RestTemplate. 기본값으로 두면 응답을 끝없이 기다리므로 연결·읽기 타임아웃을 항상 건다.
 *
 * <p>HTTP 구현은 JDK {@code HttpURLConnection}으로 고정한다. 지정하지 않으면 RestTemplateBuilder가 클래스패스의 Apache
 * HttpClient 5(WebDriverManager가 끌어온다)를 고를 수 있다. 그러면 호스트당 동시 연결이 5개뿐이라 6번째 요청부터 줄을 서고, 줄을
 * 서는 동안에는 읽기 타임아웃이 걸리지 않는다.
 */
@Configuration
public class RestTemplateConfig {

  @Bean
  public RestTemplate aiAnalysisRestTemplate(
      RestTemplateBuilder builder, FastApiProperties properties) {
    return builder
        .requestFactory(SimpleClientHttpRequestFactory.class)
        .connectTimeout(properties.getConnectTimeout())
        .readTimeout(properties.getReadTimeout())
        .build();
  }

  @Bean
  public RestTemplate aiVectorRestTemplate(
      RestTemplateBuilder builder, FastApiProperties properties) {
    return builder
        .requestFactory(SimpleClientHttpRequestFactory.class)
        .connectTimeout(properties.getConnectTimeout())
        .readTimeout(properties.getVectorReadTimeout())
        .build();
  }
}
