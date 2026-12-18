package com.umc9th.bizscan.domain.aiAnalysis.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

/**
 * Mock AI 서버(load-test/mock-ai)의 콜백 픽스처가 백엔드 서버 콜백 DTO로 빠짐없이 읽히는지 확인한다(소비자 쪽 계약 테스트).
 *
 * <p>Spring Boot 기본 설정과 같은 {@code ObjectMapper}로 읽는다(이 프로젝트에는 Jackson 설정이 따로 없다). 기본 설정은 모르는 필드를
 * 무시하므로, 필드 이름이 틀리면 그 필드가 null로 남는다. 그래서 읽은 DTO 전체에 null 필드가 없는지 재귀로 확인한다.
 */
class MockAiCallbackContractTest {

  private static final Path FIXTURES = Path.of("load-test", "mock-ai", "fixtures");

  private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();

  @Test
  @DisplayName("1차 콜백은 결과 없이 SWOT_PROCESSING 상태로 읽힌다")
  void swotStartCallbackHasStatusWithoutResult() throws IOException {
    // when
    var callback = read("callback-1-swot-start.json", SwotCallbackReqDTO.SwotCallbackDTO.class);

    // then
    assertThat(callback.status()).isEqualTo("SWOT_PROCESSING");
    assertThat(callback.result()).isNull();
    assertThat(callback).usingRecursiveAssertion().ignoringFields("result").hasNoNullFields();
  }

  @Test
  @DisplayName("2차 콜백은 캐치프레이즈와 SWOT 4개 항목이 모두 채워진 채로 읽힌다")
  void swotResultCallbackHasAllFields() throws IOException {
    // when
    var callback = read("callback-2-swot-result.json", SwotCallbackReqDTO.SwotCallbackDTO.class);

    // then
    assertThat(callback.status()).isEqualTo("ACTION_PLAN_PROCESSING");
    assertThat(callback).usingRecursiveAssertion().hasNoNullFields();
  }

  @Test
  @DisplayName("3차 콜백은 실행 전략 목록의 모든 필드가 채워진 채로 읽힌다")
  void actionPlanCallbackHasAllFields() throws IOException {
    // when
    var callback =
        read("callback-3-action-plans.json", ActionPlanCallbackReqDTO.FinalSelectCallbackDTO.class);

    // then
    assertThat(callback.status()).isEqualTo("ACTION_DETAIL_PROCESSING");
    assertThat(callback.result().finalSelect().selections()).isNotEmpty();
    assertThat(callback).usingRecursiveAssertion().hasNoNullFields();
  }

  @Test
  @DisplayName("4차 콜백의 실행 전략 id는 3차에서 보낸 실행 전략 id와 같고 실행 전략마다 3단계가 있다")
  void actionDetailPlanIdsMatchSelectedPlanIds() throws IOException {
    // given
    // 백엔드 서버는 4차의 id로 3차에서 저장한 ActionPlan(aiRefId)을 찾는다. 다르면 ACTION_PLAN_NOT_FOUND로 실패한다
    var selected =
        read("callback-3-action-plans.json", ActionPlanCallbackReqDTO.FinalSelectCallbackDTO.class);
    var selectedIds =
        selected.result().finalSelect().selections().stream()
            .map(ActionPlanCallbackReqDTO.FinalSelect::id)
            .toList();

    // when
    var callback =
        read(
            "callback-4-action-details.json",
            ActionPlanCallbackReqDTO.ActionDetailCallbackDTO.class);

    // then
    assertThat(callback.status()).isEqualTo("COMPLETED");
    assertThat(callback.result().actionPlan().plans())
        .extracting(ActionPlanCallbackReqDTO.ActionPlan::id)
        .containsExactlyInAnyOrderElementsOf(selectedIds);
    assertThat(callback.result().actionPlan().plans())
        .allSatisfy(plan -> assertThat(plan.actionDetail()).hasSize(3));
    assertThat(callback).usingRecursiveAssertion().hasNoNullFields();
  }

  @Test
  @DisplayName("실패 콜백은 isSuccess가 false인 FAILED 상태로 읽힌다")
  void failCallbackHasFailedStatus() throws IOException {
    // when
    var callback = read("callback-fail.json", FailCallbackReqDTO.class);

    // then
    assertThat(callback.isSuccess()).isFalse();
    assertThat(callback.status()).isEqualTo("FAILED");
    assertThat(callback).usingRecursiveAssertion().hasNoNullFields();
  }

  private <T> T read(String file, Class<T> type) throws IOException {
    return objectMapper.readValue(FIXTURES.resolve(file).toFile(), type);
  }
}
