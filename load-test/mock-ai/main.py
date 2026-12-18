"""Mock AI 서버 (bizscan-ai 대역).

실제 AI 서버(bizscan-ai) 대신 백엔드 서버의 ai.fastapi.base-url(로컬 http://localhost:8000)에서 실행한다.
OpenAI를 부르지 않고, 단계별 지연 뒤 실제와 같은 형식의 콜백 1~4차를 백엔드 서버로 보낸다.

콜백 전송은 실제 서버의 send_callback(app/utils/http_utils.py)을 흉내 낸다.
  - 최대 3번 시도, 네트워크 오류·5xx만 재시도(2초씩 대기), 4xx는 재시도하지 않는다
  - SIGN_SECRET이 있으면 시도마다 새 시각·nonce로 서명 헤더를 추가한다(실제 서버의 app/utils/signing.py와 같은 규격)
  - 콜백이 최종 실패하면 fail 콜백을 한 번 보내고 흐름을 멈춘다

모드는 환경 변수 MOCK_MODE로 선택한다. README.md 참고.
"""

import asyncio
import copy
import hashlib
import hmac
import json
import logging
import os
import random
import secrets
import sys
import time
from contextlib import asynccontextmanager
from pathlib import Path

import httpx
from fastapi import BackgroundTasks, FastAPI, Request
from fastapi.responses import JSONResponse

MODES = ("normal", "instant", "hang", "sync", "duplicate", "late")


def _int_env(name: str, default: int) -> int:
    value = os.getenv(name, "").strip()
    return int(value) if value else default


def _delays_env(name: str, default: str) -> list[int]:
    values = [int(v) for v in os.getenv(name, default).split(",") if v.strip()]
    if len(values) != 4:
        raise ValueError(f"{name}는 지연 4개(ms)를 쉼표로 이어 준다: {values}")
    return values


MOCK_MODE = os.getenv("MOCK_MODE", "normal").strip().lower()
if MOCK_MODE not in MODES:
    raise ValueError(f"MOCK_MODE는 {', '.join(MODES)} 중 하나다: {MOCK_MODE}")

# 콜백마다 이만큼(ms) 기다렸다 보낸다: 요청 수신 → 1차, 1차 → 2차, 2차 → 3차, 3차 → 4차
# 기본값은 실제 AI 서버로 분석 15건을 차례로 실행해 측정한 단계별 p50이다
STAGE_DELAYS_MS = _delays_env("STAGE_DELAYS_MS", "5500,12300,64800,4300")
JITTER_PCT = _int_env("JITTER_PCT", 20)
DUPLICATE_COUNT = _int_env("DUPLICATE_COUNT", 2)
# late 모드에서 3차 → 4차 사이에 기다리는 시간이다. 백엔드 서버의 분석 시간 초과 기준(생성 후 5분)을 넘기도록 기본값을 5분 30초로 설정한다
LATE_DELAY_MS = _int_env("LATE_DELAY_MS", 330_000)
CALLBACK_TIMEOUT_S = _int_env("CALLBACK_TIMEOUT_S", 60)
# 백엔드 서버의 internal-api.secret과 같은 값이다. 없으면 서명하지 않는다(서명을 검증하는 백엔드 서버는 401로 거부한다)
SIGN_SECRET = os.getenv("SIGN_SECRET", "").encode("utf-8")

FIXTURES_DIR = Path(__file__).parent / "fixtures"

# Windows에서 로그를 파일로 리다이렉트하면 콘솔 코드 페이지(cp949)로 기록돼 한글이 깨진다. UTF-8로 고정한다
sys.stderr.reconfigure(encoding="utf-8")
logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
log = logging.getLogger("mock-ai")
# httpx의 요청 로그는 아래 callback 로그와 겹치므로 끈다
logging.getLogger("httpx").setLevel(logging.WARNING)


def _load(name: str) -> dict:
    return json.loads((FIXTURES_DIR / name).read_text(encoding="utf-8"))


FIXTURES = {
    "swot_start": _load("callback-1-swot-start.json"),
    "swot_result": _load("callback-2-swot-result.json"),
    "action_plans": _load("callback-3-action-plans.json"),
    "action_details": _load("callback-4-action-details.json"),
    "fail": _load("callback-fail.json"),
}

# 단계마다 (픽스처, 콜백 URL 필드)를 정의한다. 순서가 1~4차다
STAGES = (
    ("swot_start", "swotCallbackUrl"),
    ("swot_result", "swotCallbackUrl"),
    ("action_plans", "actionPlanCallbackUrl"),
    ("action_details", "actionDetailCallbackUrl"),
)
REQUIRED_FIELDS = (
    "requestId",
    "swotCallbackUrl",
    "actionPlanCallbackUrl",
    "actionDetailCallbackUrl",
    "failCallbackUrl",
)

client: httpx.AsyncClient | None = None


@asynccontextmanager
async def lifespan(_: FastAPI):
    global client
    client = httpx.AsyncClient(timeout=CALLBACK_TIMEOUT_S)
    log.info(
        "mock-ai 시작: mode=%s delays=%s jitter=%d%% duplicate=%d late=%dms signed=%s",
        MOCK_MODE,
        STAGE_DELAYS_MS,
        JITTER_PCT,
        DUPLICATE_COUNT,
        LATE_DELAY_MS,
        bool(SIGN_SECRET),
    )
    yield
    await client.aclose()


app = FastAPI(title="bizscan mock-ai", lifespan=lifespan)


class CallbackRejected(Exception):
    """백엔드 서버가 4xx로 거절한 콜백. 실제 서버처럼 재시도하지 않는다"""


class CallbackServerError(Exception):
    """백엔드 서버가 5xx로 응답한 콜백. 재시도한다"""


def _signed_headers(url: str, body: bytes) -> dict:
    """POST 요청의 서명 헤더를 지금 시각과 새 nonce로 만든다. 콜백 URL에는 query가 없으므로 정렬한 query 자리는 빈 문자열이다"""
    timestamp = int(time.time())
    nonce = secrets.token_hex(16)
    path = httpx.URL(url).raw_path.decode("ascii").partition("?")[0]
    canonical = "\n".join([str(timestamp), nonce, "POST", path, "", hashlib.sha256(body).hexdigest()])
    signature = hmac.new(SIGN_SECRET, canonical.encode("utf-8"), hashlib.sha256).hexdigest()
    return {
        "X-Bizscan-Timestamp": str(timestamp),
        "X-Bizscan-Nonce": nonce,
        "X-Bizscan-Signature": "v1=" + signature,
    }


def _body(fixture: str, request_id: str) -> dict:
    body = copy.deepcopy(FIXTURES[fixture])
    body["request_id"] = request_id
    return body


async def _post_with_retry(url: str, body: dict, label: str) -> None:
    """send_callback 흉내: 3번 시도, 네트워크 오류·5xx만 재시도"""
    rid = body["request_id"]
    content = json.dumps(body, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    for attempt in range(1, 4):
        headers = {"Content-Type": "application/json"}
        if SIGN_SECRET:
            # 시도마다, 복제마다 새 nonce로 서명하므로 같은 초에 같은 본문을 보내도 재전송으로 거부되지 않는다
            headers |= _signed_headers(url, content)
        try:
            res = await client.post(url, content=content, headers=headers)
            log.info("callback %s rid=%s attempt=%d -> %d", label, rid, attempt, res.status_code)
            if res.status_code >= 500:
                raise CallbackServerError(res.status_code)
            if res.status_code >= 400:
                raise CallbackRejected(res.status_code)
            return
        except (httpx.RequestError, CallbackServerError) as e:
            if attempt == 3:
                log.warning("callback %s rid=%s 최종 실패: %r", label, rid, e)
                raise
            # 실제 서버의 wait_exponential(multiplier=1, min=2, max=6)과 같은 계산. 3번 시도라 2초, 2초가 된다
            await asyncio.sleep(max(2, min(2 ** (attempt - 1), 6)))


async def _send_stage(stage: int, payload: dict) -> None:
    fixture, url_field = STAGES[stage - 1]
    body = _body(fixture, payload["requestId"])
    label = f"stage{stage}({fixture})"
    if MOCK_MODE == "duplicate":
        # 같은 콜백을 동시에 여러 번 보낸다. 하나라도 실패하면 실패로 처리한다
        results = await asyncio.gather(
            *(_post_with_retry(payload[url_field], body, label) for _ in range(DUPLICATE_COUNT)),
            return_exceptions=True,
        )
        errors = [r for r in results if isinstance(r, Exception)]
        if errors:
            raise errors[0]
    else:
        await _post_with_retry(payload[url_field], body, label)


async def _send_fail(payload: dict) -> None:
    try:
        await _post_with_retry(payload["failCallbackUrl"], _body("fail", payload["requestId"]), "fail")
    except Exception:  # noqa: BLE001 - fail 콜백 실패는 기록만 한다
        log.exception("fail 콜백 전송 실패 rid=%s", payload["requestId"])


def _delay_s(stage: int) -> float:
    base = STAGE_DELAYS_MS[stage - 1]
    if MOCK_MODE == "late" and stage == 4:
        base = LATE_DELAY_MS
    jitter = random.uniform(-JITTER_PCT, JITTER_PCT) / 100 if JITTER_PCT > 0 else 0
    return max(0.0, base * (1 + jitter)) / 1000


async def _run_stages(payload: dict, start: int = 1, first_delay: bool = True) -> None:
    """start차부터 4차까지 단계 사이에 지연을 넣어 보낸다. 실패하면 fail 콜백을 보내고 멈춘다"""
    try:
        for stage in range(start, 5):
            if stage != start or first_delay:
                await asyncio.sleep(_delay_s(stage))
            await _send_stage(stage, payload)
        log.info("분석 흐름 완료 rid=%s", payload["requestId"])
    except Exception as e:  # noqa: BLE001
        log.warning("분석 흐름 중단 rid=%s: %r", payload["requestId"], e)
        await _send_fail(payload)


def _accepted() -> dict:
    # 실제 서버의 CommonResponse(result=None)와 같은 모양으로 응답한다
    return {
        "isSuccess": True,
        "code": "COMMON200_1",
        "message": "요청이 성공적으로 처리되었습니다.",
        "result": None,
    }


@app.post("/api/analysis")
async def analysis(request: Request, background_tasks: BackgroundTasks):
    payload = await request.json()
    missing = [f for f in REQUIRED_FIELDS if not payload.get(f)]
    if missing:
        return JSONResponse(status_code=422, content={"detail": f"필수 필드 없음: {missing}"})
    rid = payload["requestId"]
    log.info("분석 요청 수신 rid=%s mode=%s", rid, MOCK_MODE)

    if MOCK_MODE == "hang":
        # 연결을 받고 응답하지 않는다 (AI 서버 무응답)
        await asyncio.Event().wait()

    if MOCK_MODE == "instant":
        # 응답하기 전에 1차 콜백을 보내고 결과를 기다린다. 백엔드 서버가 분석 요청을 커밋하기 전에 콜백이 도착하는 상황을 만든다. 나머지는 응답 뒤에 보낸다
        try:
            await _send_stage(1, payload)
        except Exception as e:  # noqa: BLE001
            log.warning("1차 콜백 실패 rid=%s: %r", rid, e)
            background_tasks.add_task(_send_fail, payload)
            return _accepted()
        background_tasks.add_task(_run_stages, payload, 2)
        return _accepted()

    if MOCK_MODE == "sync":
        # 1~4차를 모두 보낸 뒤에야 응답한다 (동기 설계를 흉내 낸다)
        await _run_stages(payload)
        return _accepted()

    # normal, duplicate, late: 즉시 응답하고 백그라운드에서 보낸다 (실제 서버의 BackgroundTasks와 같다)
    background_tasks.add_task(_run_stages, payload)
    return _accepted()


@app.get("/health")
async def health():
    return {
        "status": "ok",
        "mode": MOCK_MODE,
        "stageDelaysMs": STAGE_DELAYS_MS,
        "jitterPct": JITTER_PCT,
        "duplicateCount": DUPLICATE_COUNT,
        "lateDelayMs": LATE_DELAY_MS,
        "signed": bool(SIGN_SECRET),
    }
