package com.umc9th.bizscan.domain.aiAnalysis.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.umc9th.bizscan.domain.aiAnalysis.enums.AnalysisStatus;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

class AnalysisPollingPropertiesTest {

  private static final String PREFIX = "analysis.polling.interval-ms.";

  @Test
  @DisplayName("상태 이름을 키로 지정한 간격을 상태별로 반환한다")
  void intervalOfReturnsBoundIntervalPerStatus() {
    // given
    AnalysisPollingProperties properties =
        bind(
            Map.of(
                PREFIX + "REQUEST", "1000",
                PREFIX + "SWOT_PROCESSING", "2000",
                PREFIX + "ACTION_PLAN_PROCESSING", "3000",
                PREFIX + "ACTION_DETAIL_PROCESSING", "4000"));

    // when & then
    assertThat(
            List.of(
                properties.intervalOf(AnalysisStatus.REQUEST),
                properties.intervalOf(AnalysisStatus.SWOT_PROCESSING),
                properties.intervalOf(AnalysisStatus.ACTION_PLAN_PROCESSING),
                properties.intervalOf(AnalysisStatus.ACTION_DETAIL_PROCESSING)))
        .containsExactly(1000, 2000, 3000, 4000);
  }

  @ParameterizedTest(name = "{0}이면 폴링을 멈추도록 0을 반환한다")
  @EnumSource(
      value = AnalysisStatus.class,
      names = {"COMPLETED", "FAILED"})
  void intervalOfReturnsZeroWhenTerminal(AnalysisStatus status) {
    // given
    AnalysisPollingProperties properties = valid();

    // when & then
    assertThat(properties.intervalOf(status)).isZero();
  }

  @Test
  @DisplayName("진행 상태 하나의 간격이 없으면 기동하지 않는다")
  void afterPropertiesSetFailsWhenInProgressStatusIsMissing() {
    // given
    AnalysisPollingProperties properties = valid();
    properties.getIntervalMs().remove(AnalysisStatus.ACTION_DETAIL_PROCESSING);

    // when & then
    assertThatThrownBy(properties::afterPropertiesSet)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ACTION_DETAIL_PROCESSING");
  }

  @ParameterizedTest(name = "간격이 {0}ms면 기동하지 않는다")
  @ValueSource(ints = {0, -1})
  void afterPropertiesSetFailsWhenIntervalIsNotPositive(int interval) {
    // given
    AnalysisPollingProperties properties = valid();
    properties.getIntervalMs().put(AnalysisStatus.SWOT_PROCESSING, interval);

    // when & then
    assertThatThrownBy(properties::afterPropertiesSet).isInstanceOf(IllegalStateException.class);
  }

  @Test
  @DisplayName("종료 상태의 간격을 지정하면 기동하지 않는다")
  void afterPropertiesSetFailsWhenTerminalStatusIsConfigured() {
    // given
    AnalysisPollingProperties properties = valid();
    properties.getIntervalMs().put(AnalysisStatus.COMPLETED, 1000);

    // when & then
    assertThatThrownBy(properties::afterPropertiesSet)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("COMPLETED");
  }

  @Test
  @DisplayName("application.yml의 기본 간격은 진행 상태별로 1400·3100·5000·1100ms다")
  void applicationYmlDefinesDefaultIntervals() throws IOException {
    // given
    List<PropertySource<?>> sources =
        new YamlPropertySourceLoader()
            .load("application", new ClassPathResource("application.yml"));
    AnalysisPollingProperties properties =
        new Binder(ConfigurationPropertySources.from(sources))
            .bindOrCreate("analysis.polling", Bindable.of(AnalysisPollingProperties.class));

    // when
    properties.afterPropertiesSet();

    // then
    assertThat(properties.getIntervalMs())
        .containsExactlyInAnyOrderEntriesOf(
            Map.of(
                AnalysisStatus.REQUEST, 1400,
                AnalysisStatus.SWOT_PROCESSING, 3100,
                AnalysisStatus.ACTION_PLAN_PROCESSING, 5000,
                AnalysisStatus.ACTION_DETAIL_PROCESSING, 1100));
  }

  private AnalysisPollingProperties valid() {
    AnalysisPollingProperties properties =
        bind(
            Map.of(
                PREFIX + "REQUEST", "2000",
                PREFIX + "SWOT_PROCESSING", "5000",
                PREFIX + "ACTION_PLAN_PROCESSING", "8000",
                PREFIX + "ACTION_DETAIL_PROCESSING", "1500"));
    properties.afterPropertiesSet();
    return properties;
  }

  private AnalysisPollingProperties bind(Map<String, String> values) {
    return new Binder(new MapConfigurationPropertySource(values))
        .bindOrCreate("analysis.polling", Bindable.of(AnalysisPollingProperties.class));
  }
}
