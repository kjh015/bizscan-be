package com.umc9th.bizscan.domain.aiAnalysis.config;

import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 진행 상태별 다음 폴링까지의 간격(ms)을 설정한다.
 * 설정 파일에서 값을 읽으므로 코드를 변경하지 않고 간격 값만 바꿔 가며 동작을 비교할 수 있다.
 *
 * <p>완료 감지 지연은 마지막 단계({@link AnalysisStatus#ACTION_DETAIL_PROCESSING})의 폴링 간격에 가장 큰 영향을 받는다.
 * 앞 단계의 폴링 간격이 마지막 단계의 체류 시간보다 길면 마지막 단계를 한 번도 조회하지 못한 채 지나칠 수 있으며 이렇게 생긴 지연도 완료 감지 지연에 더해진다.
 * 반면 앞 단계의 폴링 간격이 마지막 단계의 체류 시간보다 짧으면 그 간격은 진행 상태 메시지가 갱신되는 시점에만 영향을 준다.
 */
@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "analysis.polling")
public class AnalysisPollingProperties implements InitializingBean {

  /** 진행 상태마다 간격을 지정한다. 종료 상태는 폴링을 멈추므로 지정하지 않는다 */
  private Map<AnalysisStatus, Integer> intervalMs = new EnumMap<>(AnalysisStatus.class);

  /** 진행 중인 상태는 그 상태의 간격을, 종료 상태는 0을 반환한다 */
  public int intervalOf(AnalysisStatus status) {
    return status.isTerminal() ? 0 : intervalMs.get(status);
  }

  @Override
  public void afterPropertiesSet() {
    List<AnalysisStatus> inProgress =
        Arrays.stream(AnalysisStatus.values()).filter(status -> !status.isTerminal()).toList();
    for (AnalysisStatus status : inProgress) {
      Integer interval = intervalMs.get(status);
      if (interval == null || interval <= 0) {
        throw new IllegalStateException("analysis.polling.interval-ms." + status + "는 0보다 커야 한다");
      }
    }
    for (AnalysisStatus status : intervalMs.keySet()) {
      if (status.isTerminal()) {
        throw new IllegalStateException(
            "analysis.polling.interval-ms." + status + "는 종료 상태라 지정할 수 없다");
      }
    }
  }
}
