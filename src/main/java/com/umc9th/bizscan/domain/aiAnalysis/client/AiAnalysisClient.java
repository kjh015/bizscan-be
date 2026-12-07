package com.umc9th.bizscan.domain.aiAnalysis.client;

import com.umc9th.bizscan.domain.aiAnalysis.dto.request.FastApiAnalysisRequest;
import com.umc9th.bizscan.global.config.FastApiProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/** AI 서버(FastAPI)에 분석을 요청한다. AI 서버는 작업을 백그라운드로 넘기고 바로 응답하며, 결과는 콜백으로 온다. */
@Component
public class AiAnalysisClient {

  private final RestTemplate restTemplate;
  private final FastApiProperties fastApiProperties;

  public AiAnalysisClient(
      @Qualifier("aiAnalysisRestTemplate") RestTemplate restTemplate,
      FastApiProperties fastApiProperties) {
    this.restTemplate = restTemplate;
    this.fastApiProperties = fastApiProperties;
  }

  /**
   * @throws RestClientException 연결하지 못하거나, 시간 안에 응답이 없거나, 4xx·5xx로 응답하면
   */
  public void requestAnalysis(FastApiAnalysisRequest request) {
    restTemplate.postForObject(
        fastApiProperties.getBaseUrl() + fastApiProperties.getAnalysisPath(), request, Void.class);
  }
}
