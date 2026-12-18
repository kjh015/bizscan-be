package com.umc9th.bizscan.testsupport.fixture;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

/**
 * AI 서버가 보내는 콜백 본문 픽스처. Mock AI 서버의 계약 파일({@code load-test/mock-ai/fixtures})을 읽어 {@code
 * request_id}만 바꾼 JSON 문자열을 반환한다.
 *
 * <p>계약 파일의 3차 콜백은 실행 전략 {@value #ACTION_PLAN_COUNT}개(실행 전략마다 태그 3개), 4차 콜백은 실행 전략마다 3단계로 상세 실행 전략
 * {@value #ACTION_DETAIL_COUNT}개를 담는다.
 */
public final class CallbackFixture {

  public static final int SWOT_COUNT = 4;
  public static final int ACTION_PLAN_COUNT = 3;
  public static final int ACTION_PLAN_TAG_COUNT = 9;
  public static final int ACTION_DETAIL_COUNT = 9;

  private static final Path FIXTURES = Path.of("load-test", "mock-ai", "fixtures");
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private CallbackFixture() {}

  /** 1차 콜백 (SWOT_PROCESSING, 결과 없음) */
  public static String swotStart(String requestId) {
    return body("callback-1-swot-start.json", requestId);
  }

  /** 2차 콜백 (ACTION_PLAN_PROCESSING, 캐치프레이즈와 SWOT 4개) */
  public static String swotResult(String requestId) {
    return body("callback-2-swot-result.json", requestId);
  }

  /** 3차 콜백 (실행 전략 선정) */
  public static String actionPlans(String requestId) {
    return body("callback-3-action-plans.json", requestId);
  }

  /** 4차 콜백 (상세 실행 전략) */
  public static String actionDetails(String requestId) {
    return body("callback-4-action-details.json", requestId);
  }

  /** 실패 콜백 */
  public static String fail(String requestId) {
    return body("callback-fail.json", requestId);
  }

  private static String body(String file, String requestId) {
    try {
      ObjectNode body = (ObjectNode) OBJECT_MAPPER.readTree(FIXTURES.resolve(file).toFile());
      body.put("request_id", requestId);
      return OBJECT_MAPPER.writeValueAsString(body);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
