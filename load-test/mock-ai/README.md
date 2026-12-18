# mock-ai (Mock AI 서버)

실제 AI 서버(`bizscan-ai`)를 대신하는 경량 FastAPI 애플리케이션이다. **OpenAI API를 호출하지 않는다.**

백엔드 서버에서 `POST /api/analysis` 요청을 보내면, 단계별 지연 후 실제 AI 서버와 동일한 형식의 콜백을 1~4차에 걸쳐 백엔드 서버로 전송한다.

> **실제 AI 서버와 포트(8000)를 공유하므로 두 서버를 동시에 실행할 수 없다.**

## 동작 흐름

```text
백엔드 서버 POST /api/analysis ─▶ mock-ai 즉시 200 응답
                                    ├─ (지연 1) 1차 swots
                                    │            status=SWOT_PROCESSING
                                    ├─ (지연 2) 2차 swots
                                    │            status=ACTION_PLAN_PROCESSING
                                    │            (SWOT · 캐치프레이즈)
                                    ├─ (지연 3) 3차 action-plans
                                    │            status=ACTION_DETAIL_PROCESSING
                                    │            (실행 전략 3개, id 1~3)
                                    └─ (지연 4) 4차 action-details
                                                 status=COMPLETED
                                                 (실행 전략별 3단계)
```

- **콜백 URL**: 백엔드 서버가 요청 본문에 포함해 전달한 URL(`swotCallbackUrl` 등)을 그대로 사용한다.
- **콜백 재시도**: 실제 서버의 `send_callback` 동작을 모방한다. 최대 3회 시도하며, 네트워크 오류와 5xx 응답에 대해서만 재시도한다. 재시도 간 대기 시간은 2초씩이다. 4xx 응답은 재시도하지 않는다.
- **최종 실패 처리**: 콜백 전송이 최종 실패하면 fail 콜백을 한 번 전송하고 처리를 중단한다.
- **콜백 데이터**: `fixtures/*.json` 파일을 사용하며, 요청마다 `request_id`만 변경한다. 백엔드 서버 DTO와의 호환 여부는 백엔드 서버 단위 테스트인 `MockAiCallbackContractTest`에서 검증한다.
- **실행 전략 ID 일치**: 4차 콜백의 `id`는 3차 콜백에서 전달한 `id`와 같아야 한다. 해당 값은 백엔드 서버의 `ActionPlan.aiRefId`에 매핑된다.
- **로그**: `requestId`, 단계, 응답 코드만 기록하며 콜백 본문과 서명값은 로그에 남기지 않는다.
- **서명**: 백엔드 서버는 콜백을 서명한 요청만 받는다. `SIGN_SECRET`에 백엔드 서버와 같은 키를 넣어야 콜백이 401로 거부되지 않는다. 서명 규격은 `load-test/README.md`의 「서버 간 요청 서명」에 있다. 백엔드 서버가 보내는 분석 요청의 서명은 확인하지 않는다(실제 AI 서버는 확인한다).

## 환경 변수

| 이름 | 기본값 | 설명                                                                                                                                                                                                                                               |
| --- | --- |--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `MOCK_MODE` | `normal` | 실행 모드                                                                                                                                                                                                                                            |
| `STAGE_DELAYS_MS` | `5500,12300,64800,4300` | 각 단계 사이의 지연 시간(ms). 순서대로 요청 수신 → 1차, 1차 → 2차, 2차 → 3차, 3차 → 4차에 적용한다. 기본값은 실제 AI 서버로 분석 15건을 한 건씩 실행해 측정한 단계별 p50이다(합계 약 87초).                                                                                                                   |
| `JITTER_PCT` | `20` | 각 단계 지연 시간에 적용할 무작위 변동 폭(±%).                                                                                                                                                                                                                    |
| `DUPLICATE_COUNT` | `2` | `duplicate` 모드에서 동일한 콜백을 동시에 전송할 횟수                                                                                                                                                                                                              |
| `LATE_DELAY_MS` | `330000` | `late` 모드에서 3차 콜백 이후 4차 콜백을 전송하기까지의 지연 시간(ms). 기본값은 백엔드 서버의 분석 시간 초과 기준(요청 생성 후 5분)을 초과하는 5분 30초다. 이 값에도 `JITTER_PCT`가 적용되므로, 4차 콜백이 확실히 타임아웃 뒤에 도착하게 하려면 `JITTER_PCT=0`으로 실행한다. 테스트 시에는 더 짧게 설정할 수 있다                                               |
| `CALLBACK_TIMEOUT_S` | `60` | 콜백 HTTP 요청 타임아웃(초). 실제 서버와 동일하다.                                                                                                                                                                                                                 |
| `SIGN_SECRET` | 없음 | 백엔드 서버의 `INTERNAL_API_SECRET`과 같은 값. 있으면 콜백마다 서명 헤더(`X-Bizscan-Timestamp`, `X-Bizscan-Nonce`, `X-Bizscan-Signature`)를 붙인다. 시도마다, `duplicate` 모드의 복제마다 새 nonce로 서명하므로 같은 초에 같은 본문을 보내도 재전송으로 거부되지 않는다. **백엔드 서버는 서명 없는 콜백을 401로 거부하므로 지금은 꼭 넣는다** |

## 실행 모드

| 모드 | 동작 | 테스트 목적 |
| --- | --- | --- |
| `normal` | 즉시 200 응답을 반환하고, 백그라운드에서 단계별 지연 후 1~4차 콜백을 전송한다. | 정상적인 분석 흐름 |
| `instant` | 1차 콜백을 먼저 전송하고 백엔드 서버의 콜백 응답을 기다린 뒤 200 응답을 반환한다. 2~4차 콜백은 응답 이후 전송한다. 1차 콜백이 실패하면(4xx 거절, 또는 재시도 후 최종 실패) fail 콜백을 전송한다. | 분석 요청 트랜잭션이 커밋되기 전에 콜백이 도착하는 상황 |
| `hang` | 요청을 수신한 뒤 응답하지 않는다. | AI 서버가 응답하지 않는 상황 |
| `sync` | 1~4차 콜백을 모두 전송한 뒤에야 HTTP 응답을 반환한다. | AI 서버가 동기 방식으로 처리하는 상황 |
| `duplicate` | 각 콜백을 `DUPLICATE_COUNT`에 지정된 횟수만큼 동시에 전송한다. | 동일한 콜백이 중복 도착하는 상황 |
| `late` | 1~3차 콜백을 전송한 뒤 `LATE_DELAY_MS`만큼 대기하고 4차 콜백을 전송한다. | 분석 시간 초과 이후 콜백이 도착하는 상황 |

현재 설정은 `GET http://localhost:8000/health` 요청으로 확인할 수 있다.

모드를 변경하려면 환경 변수를 설정한 뒤 서버를 재실행해야 한다.

## 실행 방법

### 로컬 실행 (uv, 권장)

백엔드 서버를 IntelliJ에서 로컬로 실행할 때 사용한다. Mock AI 서버는 백엔드 서버가 요청 본문에 포함해 전달한 콜백 URL을 그대로 사용한다. 기본 콜백 주소가 `http://localhost:8080`이므로 별도의 주소 설정 없이 로컬 백엔드 서버와 연동할 수 있다.

```powershell
cd load-test\mock-ai
uv run uvicorn main:app --port 8000
```

**환경 변수 설정**

PowerShell에서 실행 모드와 단계별 지연 시간을 변경할 수 있다.

```powershell
$env:SIGN_SECRET='<백엔드 서버의 INTERNAL_API_SECRET과 같은 값>'
$env:MOCK_MODE='instant'
$env:STAGE_DELAYS_MS='500,1000,1000,1000'

uv run uvicorn main:app --port 8000
```

환경 변수는 현재 터미널 세션에 유지된다. 기본값으로 되돌리려면 다음 명령어를 실행한다.

```powershell
Remove-Item Env:MOCK_MODE, Env:STAGE_DELAYS_MS
```

### Docker 실행

**이미지 빌드**

```powershell
docker build -t bizscan-mock-ai load-test/mock-ai
```

**컨테이너 실행**

```powershell
docker run --rm -p 8000:8000 -e MOCK_MODE=normal -e SIGN_SECRET bizscan-mock-ai
```

**콜백 주소 설정**

Docker 컨테이너 내부에서 `localhost`는 호스트가 아닌 컨테이너 자신을 가리킨다.

따라서 컨테이너에서 로컬 백엔드 서버로 콜백을 전송하려면 백엔드 서버 실행 시 환경 변수 `AI_CALLBACK_BASE_URL`을 `http://host.docker.internal:8080`으로 설정해야 한다. IntelliJ에서는 실행 구성의 환경 변수에 넣는다. PowerShell에서 실행한다면 다음과 같이 설정한다.

```powershell
$env:AI_CALLBACK_BASE_URL='http://host.docker.internal:8080'
```

이 설정은 백엔드 서버의 `ai.callback.base-url` 값을 덮어쓴다.
