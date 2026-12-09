# load-test

분석 요청부터 콜백 4단계, 폴링까지 이어지는 전체 흐름의 **신뢰성과 폴링 효율을 로컬 환경에서 측정하기 위한 도구 모음**이다.

실제 OpenAI API를 호출하지 않으며, Mock AI 서버(`mock-ai/`)를 사용해 분석 흐름을 재현한다.

## 구성

```text
load-test/
  infra/       로컬 인프라 구성 (MySQL·Redis·Prometheus·Grafana)
               배포용 docker/와 별도로 관리
  mock-ai/     Mock AI 서버 (FastAPI). 자세한 내용은 mock-ai/README.md 참고
  lib/         공통 모듈
    config.js    환경 변수 및 로컬 주소 검증
    auth.js      로그인
    api.js       API 호출
    analysis.js  분석 요청부터 폴링까지의 전체 흐름
  seed/        시드 데이터 관리
    seed-members.js  회원가입 API를 통한 계정 생성
    seed-stores.sql  매장 데이터 INSERT
    reset-analyses.sql  시드 매장의 분석 삭제 (측정을 다시 돌리기 전)
    check-callbacks.sql 시드 매장 분석의 저장 건수를 기대값과 비교
  sql/         측정 결과 계산
    stage-durations.sql 상태 이력으로 단계별 소요 시간 계산
  scenarios/   부하 테스트 시나리오
    smoke.js             기본 동작 확인
    callback-race.js     커밋 전 콜백 (Mock AI instant)
    ai-hang.js           AI 서버 무응답 (Mock AI hang)
    analysis-latency.js  분석 요청 응답 시간 (Mock AI normal / sync)
    callback-duplicate.js 같은 콜백 동시 중복 (Mock AI duplicate)
    callback-late.js     폴링 시간 초과 뒤 늦은 4차 콜백 (Mock AI late)
    callback-overhead.js 콜백 처리 전후 성능 비교 (Mock AI normal / duplicate)
    read-apis.js         로그인이 필요한 조회 API 응답 시간 (코드 전후 비교)
    real-sample.js       실제 AI 서버로 분석을 차례로 실행 (OpenAI 비용 발생)
    analysis-polling.js  폴링 전략별 상태 조회 요청 수와 완료 감지 지연 비교 (Mock AI normal, 실측 지연)
  results/     측정 결과 저장 (Git 커밋 제외)
    raw/          k6 요약 JSON 저장
  run.ps1      k6 실행 도우미 (Docker 명령 실행)
../lt.cmd      저장소 루트의 단축 실행 파일 (run.ps1 호출)
```

## 테스트 시나리오

| 시나리오 | 내용 | 검증 항목 |
| --- | --- | --- |
| `smoke.js` | 시드 계정 1개로 로그인 → 분석 요청(`retry: true`) → `pollingTime` 간격으로 종료 상태까지 폴링 | 분석이 `COMPLETED` 상태에 도달하는지, HTTP 요청 실패가 발생하지 않는지 |
| `callback-race.js` | AI 서버가 응답하기 전에 1차 콜백을 보낼 때 분석 `ANALYSIS_COUNT`건(기본 100)을 `VUS`개(기본 20)로 나눠 돌린다. 1초 간격으로 폴링하고 `ANALYSIS_TIMEOUT_MS`(기본 20000) 안에 끝나지 않으면 멈춘 것으로 본다 | `analysis_completed`가 `ANALYSIS_COUNT`인지. 실패는 `analysis_failed`·`analysis_timed_out`·`analysis_rejected`로 나뉜다 |
| `ai-hang.js` | AI 서버가 응답하지 않을 때 분석 요청(초당 `ANALYSIS_RATE`, 기본 1)과 내 정보 조회(`GET /api/members/me`, 초당 `OTHER_RATE`, 기본 5)를 `DURATION_S`초(기본 60) 동안 함께 보낸다 | 분석 요청이 타임아웃 안에 끝나는지, 무관한 API(`member_me`)의 에러율·p95가 그대로인지. 커넥션 풀은 아래 Prometheus 쿼리로 본다 |
| `analysis-latency.js` | 분석 `ANALYSIS_COUNT`건(기본 10)을 동시에 요청하고 완료까지 폴링한다. Mock AI 모드만 바꿔(`normal` / `sync`) 두 번 돌린다 | 분석 요청 API(`analysis_request`)의 p50·p95 |
| `callback-duplicate.js` | AI 서버가 콜백마다 같은 본문을 `DUPLICATE_COUNT`번 동시에 보낼 때 분석 `ANALYSIS_COUNT`건(기본 50)을 `VUS`개(기본 10)로 나눠 돌린다. 1초 간격으로 폴링한다 | `analysis_completed`가 `ANALYSIS_COUNT`인지. 저장 건수는 끝난 뒤 `lt check-callbacks`로 본다 |
| `callback-late.js` | 분석 `ANALYSIS_COUNT`건(기본 10)을 동시에 요청하고 폴링 시간 초과(5분)로 끝나기를 기다린 뒤, 4차 콜백이 온 다음인 `CHECK_AT_MS`(기본 360000, 요청 기준)에 다시 조회한다 | `status_changed_after_end`가 0인지(끝난 분석의 상태가 바뀌지 않는다). 세부 계획 저장 여부는 `lt check-callbacks`로 본다 |
| `callback-overhead.js` | 분석 `ANALYSIS_COUNT`건(기본 100)을 `VUS`개(기본 20)로 나눠 요청하고 1초 간격으로 폴링하는 동안, 내 정보 조회(`GET /api/members/me`)를 초당 `OTHER_RATE`건(기본 5)씩 `DURATION_S`초(기본 40) 보낸다. 같은 조건으로 코드 전·후를 번갈아 돌려 비교한다 | 분석 e2e, 폴링(`analysis_status`)·`member_me`의 p95가 코드 전·후로 비슷한지. 콜백 처리 시간은 Spring의 `http_server_requests_seconds`로 본다(아래 참고) |
| `signature-attacks.js` | 분석 1건을 요청해 받은 requestId로 1차 콜백을 경우마다 다르게 만들어 보낸다: 헤더 없음, nonce 없음, 301초 전 서명, 서명 뒤 본문 1바이트 변조, 다른 경로(`/fail`)의 서명 재사용, 다른 키로 서명, 가로챈 요청의 nonce만 바꿈, 정상, 정상 요청 재전송. 이어서 서명 없이 요약 API(`GET /api/swot/summary`)를 부른다 | 정상만 200이고 나머지는 401과 사유별 에러 코드(`INTERNAL401_1`~`4`)인지. 결과를 표로 출력한다. `.env`에 `INTERNAL_API_SECRET`이 필요하다 |
| `real-sample.js` | 실제 AI 서버로 분석 `ANALYSIS_COUNT`건(기본 15)을 1 VU로 한 건씩 차례로 요청하고, 응답의 `pollingTime` 간격으로 끝날 때까지 폴링한다. 분석 사이에 `PAUSE_S`초(기본 10) 기다린다. 아래 「실제 AI 서버 실측」 참고 | `analysis_completed`가 `ANALYSIS_COUNT`인지. 끝난 뒤 `lt stage-durations`·`lt detect-delay -Range 40m`으로 단계별 소요 시간과 완료 감지 지연을 확인한다 |
| `analysis-polling.js` | VU `VUS`개(기본 20)가 각자 매장 하나를 맡아 분석 요청 → 종료까지 폴링 → 같은 매장으로 다시 분석(`retry: true`)을 반복한다. VU마다 분석 1건으로 워밍업한 뒤(`WARMUP_MAX`, 기본 `150s`) `DURATION`(기본 `10m`) 동안 측정하고, 끝날 때 진행 중인 분석은 `GRACEFUL_STOP`(기본 `3m`) 안에서 끝까지 폴링한다. 측정 단계의 첫 분석은 VU마다 `STAGGER_S`초(기본 90) 안에서 고르게 늦춰 시작한다. `POLL_MODE=adaptive`(기본)면 응답의 `pollingTime`만큼, `fixed`면 `FIXED_MS`(기본 1000)마다 조회한다. 아래 「폴링 전략 비교」 참고 | 측정 단계(`scenario:main`)의 `polls_per_analysis`, `analysis_e2e_ms`, 상태 조회 요청 수(`http_reqs{name:analysis_status}`). 실패·시간 초과·거절이 0인지. 끝날 때 측정 단계 구간으로 `lt polling-stats`·`lt detect-delay` 명령을 출력한다 |
| `read-apis.js` | 시드 매장 `STORE_COUNT`개(기본 20)를 돌아가며 반복을 초당 `RATE`번(기본 10)씩 `DURATION_S`초(기본 60) 시작한다. 반복마다 내 정보·내 매장·매장 상세·캐치프레이즈·SWOT 목록과 진단·실행 전략 목록과 상세·실행 노트 목록과 상세를 차례로 조회한다. 조회만 하므로 같은 데이터로 코드 전·후를 번갈아 돌려 비교한다. 매장마다 분석이 `COMPLETED`여야 한다(예: `lt callback-overhead`를 한 번 돌린 뒤) | 조회 API별 p50·p95가 코드 전·후로 비슷한지, `http_req_failed`가 0인지. 실행은 `lt scenarios/read-apis.js` |

## 준비

### 1. 환경 변수 파일 생성

```powershell
copy load-test\infra\.env.example load-test\infra\.env
copy load-test\.env.example load-test\.env
```

각 파일에 필요한 값을 설정한다.

- `infra/.env`
    - `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` 설정
    - 기본 포트(3306·6379·9090·3000)가 이미 사용 중이라면 해당 `*_PORT` 변경
- `.env`
    - `SEED_PASSWORD` 설정 (영문과 숫자를 조합한 6~15자)
    - Prometheus 포트를 변경했다면 `K6_PROMETHEUS_RW_SERVER_URL`도 함께 변경
    - `BASE_URL`은 `localhost`, `127.0.0.1`, `host.docker.internal`만 허용한다. k6가 Docker 컨테이너 내부에서 실행되므로 기본값인 `host.docker.internal`을 그대로 사용한다

### 2. 로컬 인프라 실행

```powershell
docker compose -f load-test/infra/docker-compose.yml up -d
```

| 서비스 | 주소 (기본 포트) | 설명 |
| --- | --- | --- |
| MySQL 8.0 | `localhost:3306` | 데이터베이스. `mysql-data` 볼륨 사용. 테이블은 Spring의 `ddl-auto: update`로 생성 |
| Redis 7 | `localhost:6379` | 로그인 리프레시 토큰 저장 |
| Prometheus | http://localhost:9090 | Spring 지표를 5초 간격으로 수집하고, k6 원격 쓰기 데이터 수신 |
| Grafana | http://localhost:3000 | 로그인 없이 Admin 권한으로 접속. Prometheus 데이터 소스 자동 등록 |

Spring을 실행한 뒤(3단계) Prometheus에서 **Status → Targets**로 이동해 `bizscan-local`의 상태가 `UP`인지 확인한다. Spring을 띄우기 전에는 `DOWN`으로 표시된다.

Prometheus는 `host.docker.internal:8080/actuator/prometheus`에서 Spring 지표를 수집하며, k6의 원격 쓰기를 위해 `--web.enable-remote-write-receiver` 옵션으로 실행된다.

### 3. Spring 애플리케이션 실행

IntelliJ의 Run Configuration에서 Active profiles를 `local`로 설정하고, 다음 환경 변수를 추가한다.

| 환경 변수 | 값 | 비고 |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/bizscan?serverTimezone=Asia/Seoul&characterEncoding=UTF-8` | 포트와 DB 이름은 `infra/.env` 설정에 맞춤 |
| `DB_USER` / `DB_PW` | `infra/.env`의 `MYSQL_USER` / `MYSQL_PASSWORD` |  |
| `JWT_SECRET` | Base64 문자열 (디코딩 결과 32바이트 이상) | 예: PowerShell `[Convert]::ToBase64String((1..48 \| % { Get-Random -Max 256 }) -as [byte[]])` |
| `NAVER_AD_API_KEY`, `NAVER_AD_SECRET_KEY`, `NAVER_AD_CUSTOMER_ID` | 임의의 값 (`dummy`) | 측정 흐름에서는 호출하지 않음 |
| `KAKAO_API_KEY` | 임의의 값 (`dummy`) | 매장 생성 API에서만 사용. 시드 매장은 SQL로 생성하므로 호출하지 않음 |
| `SPRING_DATA_REDIS_PORT` | Redis 포트를 변경한 경우 해당 포트 | `application-local.yml`은 기본적으로 6379 사용 |
| `INTERNAL_API_SECRET` | 32바이트 이상의 임의 문자열 | AI 서버와 주고받는 요청의 서명 키. 없으면 기동하지 않는다. Mock AI의 `SIGN_SECRET`, `load-test/.env`의 `INTERNAL_API_SECRET`에 같은 값을 넣는다. 예: PowerShell `-join ((1..48) \| % { '{0:x2}' -f (Get-Random -Max 256) })` |

**측정 흐름에서 외부 API 및 벡터 DB는 호출하지 않는다.**

- 회원가입·로그인부터 분석 요청, 콜백, 폴링까지의 흐름에서는 Naver 및 Kakao API를 호출하지 않는다. 따라서 관련 API 키는 애플리케이션 기동을 위한 임의의 값만 설정하면 된다.
- Spring은 분석 과정에서 Qdrant나 벡터 API(`AiVectorClient`)를 호출하지 않는다. 벡터 API는 `AiVectorController`에서만 사용한다.
- 따라서 Mock AI 서버를 이용한 측정에는 Qdrant를 실행할 필요가 없다.

### 4. Mock AI 서버 실행

```powershell
cd load-test\mock-ai
$env:SIGN_SECRET='<Spring의 INTERNAL_API_SECRET과 같은 값>'
uv run uvicorn main:app --port 8000
```

Spring은 서명 없는 콜백을 401로 거부하므로 `SIGN_SECRET`을 꼭 넣는다. 서명 규격은 아래 「서버 간 요청 서명」에 있다.

서버 실행 모드와 응답 지연 설정은 `mock-ai/README.md`를 참고한다.

> **주의:** Mock AI 서버와 실제 AI 서버는 동일한 포트를 사용하므로, 반드시 하나만 실행해야 한다.

### 5. 시드 데이터 생성

분석은 매장당 하나의 결과를 생성한다. `retry=true`로 요청하면 기존 분석 결과를 삭제하고 다시 분석한다.

따라서 N건의 동시 분석을 측정하려면 계정과 매장도 각각 N개씩 준비해야 한다. 계정 수는 `ACCOUNT_COUNT`로 설정한다.

```powershell
.\lt seed-members
.\lt seed-stores
```

- `seed-members`: 회원가입 API를 통해 `loadtest0001@bizscan.test`부터 시드 계정을 생성한다. 이미 존재하는 계정은 건너뛴다.
- `seed-stores`: 매장이 없는 시드 회원을 대상으로 매장 데이터를 INSERT한다. SQL은 infra MySQL 컨테이너에서 실행되며, 여러 번 실행해도 된다.

시드 데이터를 생성하는 방식은 다음과 같다.

- **회원:** 회원가입 API를 사용한다. 비밀번호 BCrypt 해시는 Spring에서 생성하므로 평문 비밀번호는 `.env`의 `SEED_PASSWORD`에만 보관한다.
- **매장:** 매장 생성 API는 Kakao 지오코딩을 호출하므로 SQL을 통해 직접 생성한다. 관련 SQL은 `seed/seed-stores.sql`에 있다.

## 실행

저장소 루트에서 `lt.cmd`를 통해 실행한다.

- PowerShell: `.\lt`
- cmd: `lt`

k6는 Docker 이미지 `grafana/k6:1.3.0`을 사용해 컨테이너 환경에서 실행한다.

### 명령어

| 명령 | 설명 |
| --- | --- |
| `lt smoke` | 분석 1건이 `COMPLETED` 상태에 도달하는지 확인 |
| `lt seed-members` | 시드 회원 계정 생성 |
| `lt seed-stores` | 시드 회원의 매장 데이터 생성 |
| `lt reset-analyses` | 시드 매장의 분석을 모두 지운다. 멈춘 분석(`REQUEST` 등)이 남아 있으면 다시 요청해도 `ANALYSIS_ALREADY_IN_PROGRESS`로 거절되므로 측정마다 먼저 실행한다 |
| `lt callback-race` | 커밋 전 콜백. Mock AI를 `MOCK_MODE=instant`, `STAGE_DELAYS_MS=500,1000,1000,1000`으로 띄운다 |
| `lt ai-hang` | AI 서버 무응답. Mock AI를 `MOCK_MODE=hang`으로 띄운다. 시드 매장이 `ANALYSIS_RATE × DURATION_S`개 필요하다 |
| `lt callback-duplicate` | 같은 콜백 동시 중복. Mock AI를 `MOCK_MODE=duplicate`, `STAGE_DELAYS_MS=500,1000,1000,1000`으로 띄우고 `DUPLICATE_COUNT`로 겹치는 수를 정한다 |
| `lt callback-late` | 늦은 4차 콜백. Mock AI를 `MOCK_MODE=late`, `JITTER_PCT=0`, `STAGE_DELAYS_MS=500,1000,1000,1000`으로 띄운다. 약 6분 걸린다 |
| `lt callback-overhead` | 콜백 처리 전후 성능 비교. Mock AI를 `MOCK_MODE=normal`(또는 `duplicate`, `DUPLICATE_COUNT=2`·`3`), `STAGE_DELAYS_MS=500,1000,1000,1000`으로 띄운다. 콜백 p50·p95를 Prometheus로 보려면 Spring을 `--management.metrics.distribution.percentiles-histogram.http.server.requests=true`로 띄운다. 기계 상태가 바뀌는 영향을 줄이려고 전·후를 번갈아(전→후→전→후) 돌리고, 측정마다 먼저 `lt reset-analyses`를 실행한다 |
| `lt check-callbacks` | 시드 매장의 분석마다 SWOT·전략·세부 계획 수를 세어 상태별 분석 수와 기대값(4·3·9)과 다른 분석 수를 출력한다 |
| `lt signature-attacks` | 서명 없는·위조·변조·재전송 요청이 거부되는지 확인하고 경우별 응답 코드표를 출력한다. Mock AI는 아무 모드나 `SIGN_SECRET`을 넣어 띄운다 |
| `lt stage-durations` | 시드 매장 분석의 상태 이력(`analysis_status_history`)으로 상태 전이마다 건수·평균·p50·p90·최대(ms)를 출력한다. COMPLETED까지 간 분석의 전체 소요 시간과 가장 최근 분석 1건의 이력도 함께 출력한다 |
| `lt detect-delay` | 완료 감지 지연(분석이 COMPLETED가 된 시각부터 폴링 API가 COMPLETED를 응답한 시각까지)을 Prometheus에서 조회해 건수·평균·p50·p95·최대(ms)를 출력한다. Spring이 메트릭 `analysis_completion_detect_delay_seconds`로 기록한다. `-Range`(기본 `1h`)로 지금부터 거슬러 올라갈 구간을 정하므로 측정 직후에 측정 시간보다 조금 길게 지정한다. p50·p95는 히스토그램 구간(0.1·0.25·0.5·0.75·1·1.5·2·3·4·5·6·8·10·15·20·30·60초) 안에서 보간한 값이다. COMPLETED를 응답할 때마다 기록하므로 완료 뒤에 같은 분석을 다시 조회하면 건수가 늘어난다 |
| `lt polling-stats` | 상태 조회 API(`/api/analysis/{requestId}/status`)의 요청 수·초당 요청 수·2xx가 아닌 응답 수·p50·p95(ms)와 HikariCP active·pending 최대를 Prometheus에서 조회한다. `-Range`·`-At`은 `detect-delay`와 같다. p50·p95는 Spring을 `percentiles-histogram`을 켜고 실행해야 나온다 |
| `lt analysis-polling` | 폴링 전략 비교. 아래 「폴링 전략 비교」 참고 |
| `lt real-sample` | 실제 AI 서버로 분석을 차례로 실행한다. **OpenAI를 호출하므로 비용이 든다.** 아래 「실제 AI 서버 실측」 참고 |
| `lt analysis-latency` | 분석 요청 응답 시간. Mock AI를 `normal`과 `sync`로 각각 띄워 두 번 돌린다. `sync`는 분석이 끝나야 응답하므로 Spring을 `AI_FASTAPI_READ_TIMEOUT=120s`로 띄운다 |

### 실행 옵션

| 옵션 | 설명 |
| --- | --- |
| `-Vars KEY=VALUE,...` | 시나리오에 전달할 환경 변수 설정. 예: `lt smoke -Vars ANALYSIS_TIMEOUT_MS=60000` |
| `-Tag 이름` | 테스트 ID를 직접 지정. 기본값은 `<명령>-<월일>-<시분>` |
| `-NoPrometheus` | Prometheus로 결과를 보내지 않음. 기본적으로 Prometheus가 켜져 있을 때만 자동으로 보낸다 |
| `-NoSummary` | 요약 JSON을 `results/raw/`에 저장하지 않음 |
| `-Range 구간` | `detect-delay`·`polling-stats`에서 조회할 구간. 예: `40m`, `915s` (기본 `1h`) |
| `-At 유닉스초` | `detect-delay`·`polling-stats`에서 구간의 끝 시각. 주지 않으면 지금. `analysis-polling`이 끝날 때 출력하는 값을 그대로 사용한다 |
| 그 외 | k6 옵션을 그대로 전달 |

### 종료 코드

| 코드 | 의미 |
| --- | --- |
| `0` | 모든 기준 통과 |
| `99` | Threshold 초과 |
| 그 외 | 실행 오류 |

### Docker로 직접 실행

`lt` 명령어를 사용하지 않고 k6를 직접 실행할 수도 있다.

저장소 루트에서 PowerShell로 실행한다.

```powershell
docker run --rm -i --env-file load-test/.env -v "${PWD}/load-test:/load-test" -w /load-test grafana/k6:1.3.0 run scenarios/smoke.js
```

## 환경 변수

| 이름 | 기본값 | 설명 |
| --- | --- | --- |
| `BASE_URL` | 필수 | Spring 애플리케이션 주소. 로컬 주소만 허용 |
| `SEED_PASSWORD` | 필수 | 시드 계정 비밀번호 |
| `ACCOUNT_PREFIX` | `loadtest` | 시드 계정 이메일 접두사 |
| `ACCOUNT_COUNT` | `20` | 생성할 시드 계정 수 |
| `ANALYSIS_TIMEOUT_MS` | `360000` | 분석 1건의 최대 대기 시간 (Spring 폴링 타임아웃 5분 + 여유 시간). `callback-race`는 기본 `20000` |
| `ANALYSIS_COUNT`, `VUS` | 시나리오마다 다름 | `callback-race`, `analysis-latency`의 분석 건수와 동시 실행 수. 시드 계정·매장이 `ANALYSIS_COUNT`개 필요하다 |
| `ANALYSIS_RATE`, `OTHER_RATE`, `DURATION_S` | `1`, `5`, `60` | `ai-hang`의 초당 분석 요청 수, 초당 내 정보 조회 수, 지속 시간(초) |
| `INTERNAL_API_SECRET` | 없음 | `signature-attacks`가 정상·재전송 요청을 서명할 때 쓴다. Spring과 같은 값 |
| `POLL_MODE`, `FIXED_MS`, `STRATEGY` | `adaptive`, `1000`, 자동 | `analysis-polling`의 폴링 방식, 고정 간격(ms), 결과에 남길 전략 이름 |
| `DURATION`, `WARMUP_MAX`, `GRACEFUL_STOP`, `STAGGER_S` | `10m`, `150s`, `3m`, `90` | `analysis-polling`의 측정 시간, 워밍업 최대 시간, 측정이 끝난 뒤 진행 중인 분석을 기다리는 시간, 첫 분석을 늦추는 범위(초) |
| `REQUEST_TIMEOUT` | `ai-hang` `60s`, `analysis-latency` `180s` | 분석 요청 HTTP 타임아웃(k6) |

기본 설정에서는 다음 계정을 사용한다.

```text
loadtest0001@bizscan.test
~
loadtest0020@bizscan.test
```

## 사용자 정의 지표

`lib/analysis.js`에서 다음 지표를 수집한다.

| 지표 | 설명 |
| --- | --- |
| `polls_per_analysis` | 분석 1건당 상태 조회 횟수 |
| `analysis_e2e_ms` | 분석 요청부터 종료 상태를 확인할 때까지 걸린 시간 |
| `analysis_completed` | 정상 완료된 분석 건수 |
| `analysis_failed` | 실패한 분석 건수 |
| `analysis_timed_out` | 제한 시간 내에 종료 상태를 확인하지 못한 분석 건수 |
| `analysis_rejected` | 분석 요청 자체가 실패한 건수 |

HTTP 요청에는 다음과 같은 이름의 태그를 부여한다.

- `login`
- `register`
- `my_store`
- `member_me`
- `analysis_request`
- `analysis_status`

## 커넥션 풀·스레드 지표 (ai-hang)

Tomcat 스레드 지표를 수집하려면 Spring 실행 시 `SERVER_TOMCAT_MBEANREGISTRY_ENABLED=true` 환경 변수를 설정해야 한다.

측정 시작 및 종료 시각을 기준으로 Prometheus의 Graph 또는 /api/v1/query에서 다음 지표를 확인한다. 쿼리의 [2m]은 실제 측정 시간에 맞게 조정한다.

| 지표 | 쿼리 |
| --- | --- |
| 사용 중인 DB 커넥션 최대 | `max(max_over_time(hikaricp_connections_active[2m]))` |
| 커넥션을 기다리는 요청 최대 | `max(max_over_time(hikaricp_connections_pending[2m]))` |
| 바쁜 Tomcat 스레드 최대 | `max(max_over_time(tomcat_threads_busy_threads[2m]))` |

## 폴링 전략 비교

같은 부하(VU 수, 측정 시간, Mock AI 지연)에서 폴링 간격 전략만 바꿔 상태 조회 요청 수와 완료 감지 지연을 비교한다. 전략끼리 겹쳐 실행하지 않는다.

| 전략 | Spring 기동 인수 | `lt analysis-polling -Vars` |
| --- | --- | --- |
| 고정 1초 | (아무 간격) | `POLL_MODE=fixed,FIXED_MS=1000` |
| 고정 2초 | (아무 간격) | `POLL_MODE=fixed,FIXED_MS=2000` |
| 적응형(이전 간격) | `--analysis.polling.interval-ms.REQUEST=2000 --analysis.polling.interval-ms.SWOT_PROCESSING=5000 --analysis.polling.interval-ms.ACTION_PLAN_PROCESSING=8000 --analysis.polling.interval-ms.ACTION_DETAIL_PROCESSING=1500` | `STRATEGY=adaptive-prev` |
| 적응형(재산정, `application.yml` 기본값) | 없음 | `STRATEGY=adaptive-new` |

1. Mock AI 서버를 `MOCK_MODE=normal`, 기본 지연(실측 p50 `5500,12300,64800,4300`, 지터 20%)으로 실행한다
2. Spring을 `--management.metrics.distribution.percentiles-histogram.http.server.requests=true`와 위 기동 인수로 실행한다. 전략마다 새로 실행한다
3. `lt reset-analyses`로 이전 분석을 지운다
4. `lt analysis-polling -Vars ...`로 실행한다. 워밍업 2분 30초 + 측정 10분 + 남은 분석 약 2분이 걸린다
5. 끝날 때 출력되는 `lt polling-stats -Range ... -At ...`과 `lt detect-delay -Range ... -At ...`을 실행해 측정 단계 구간의 서버 값을 저장한다. 같은 구간이라 나중에 실행해도 값이 같다
6. 분석당 폴링 수와 e2e는 k6 요약의 `polls_per_analysis{scenario:main}`, `analysis_e2e_ms{scenario:main}`에서, 상태 조회 요청 수는 `http_reqs{scenario:main,name:analysis_status}`에서 확인한다. k6 값과 서버 값(`status_count`)은 모두 측정 단계 시작부터 남은 분석이 끝날 때까지를 센다. 두 값이 같은지 확인한다

## 서버 간 요청 서명

Spring과 AI 서버(`bizscan-ai`)는 서로 보내는 요청에 HMAC 서명을 붙이고, 받는 쪽은 서명한 요청만 처리한다. 규격은 저장소 루트 `README.md`의 「서버 간 요청 서명」에 있다(`bizscan-ai` README에도 같은 내용이 있다).

키는 환경 변수 `INTERNAL_API_SECRET`(32바이트 이상, 두 서버가 같은 값)으로만 넣는다. 저장소에 실제 값을 넣지 않는다.

- Spring: IntelliJ 실행 구성의 환경 변수, 또는 `java -jar`이면 셸 환경 변수 `INTERNAL_API_SECRET`. `application.yml`이 `internal-api.secret`으로 읽는다
- AI 서버: `bizscan-ai/.env`에 `INTERNAL_API_SECRET`과 `ALLOWED_CALLBACK_ORIGINS=http://localhost:8080`(콜백을 보내도 되는 Spring 주소, 쉼표로 여러 개)
- Mock AI: `SIGN_SECRET`
- k6 `signature-attacks`: `load-test/.env`의 `INTERNAL_API_SECRET`

## 공공데이터 (실제 AI 서버 측정 시에만 필요)

실제 AI 서버는 분석 과정에서 상권·인구 관련 공공데이터를 조회한다. 따라서 실제 AI 서버로 측정할 때만 데이터가 필요하며, Mock AI 서버를 사용하는 경우에는 별도 설정이 필요 없다.

실제 AI 서버 측정 시에는 `src/main/resources/data/bizscan_dump.sql`을 infra MySQL에 적용한다. 덤프 파일에는 테이블 생성 구문과 데이터가 모두 포함되어 있다.

> **주의:** 덤프를 적용하면 Spring에서 생성한 `tb_store_crawling_data` 테이블도 삭제한 후 다시 생성된다. 기존 데이터가 삭제되므로 적용 전 주의해야 한다.

Windows PowerShell 5.1은 외부 명령에 문자열을 ASCII로 넘겨 한글이 깨지므로, 먼저 다음 설정을 실행한다.

```powershell
$OutputEncoding = New-Object System.Text.UTF8Encoding $false
```

이후 저장소 루트에서 다음 명령으로 덤프를 적용한다.

```powershell
Get-Content -Raw -Encoding UTF8 src/main/resources/data/bizscan_dump.sql | docker compose -f load-test/infra/docker-compose.yml exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" --default-character-set=utf8mb4 "$MYSQL_DATABASE"'
```

## 실제 AI 서버 실측

Mock AI 서버의 단계별 지연(`STAGE_DELAYS_MS`)을 실제 값으로 맞추려면 실제 AI 서버로 분석을 몇 건 실행해 상태 이력을 남긴다. 분석이 겹치면 AI 서버가 다른 분석을 처리하느라 늦어진 시간이 섞이므로 한 건씩 차례로 실행한다.

**비용:** 분석 1건에 채팅 모델 호출이 약 8회(SWOT 1, 캐치프레이즈 1, 후보 전략 1, 평가 1, 최종 선택 1, 세부 계획 = 선택된 전략 수, 보통 3) 발생한다. Qdrant가 켜져 있으면 SWOT 4항목의 임베딩 호출 4회가 더해진다. 15건이면 채팅 약 120회, 임베딩 최대 60회다.

1. 위 「공공데이터」대로 덤프를 적용한다
2. Mock AI 서버를 끄고 실제 AI 서버(`bizscan-ai`)를 8000 포트로 실행한다. `bizscan-ai/.env`에 OpenAI 키, `INTERNAL_API_SECRET`(Spring과 같은 값), `ALLOWED_CALLBACK_ORIGINS=http://localhost:8080`을 넣는다
3. Spring을 실행하고 시드 계정·매장이 `ANALYSIS_COUNT`개 이상인지 확인한다(`lt seed-members -Vars ACCOUNT_COUNT=15`, `lt seed-stores`)
4. `lt reset-analyses`로 이전 분석과 상태 이력을 지운다
5. `lt smoke`로 1건이 COMPLETED가 되는지 먼저 확인한다
6. `lt real-sample -Vars ANALYSIS_COUNT=15`로 실행한다. 분석 1건에 약 1~2분, 15건에 약 30분 걸린다
7. `lt stage-durations`와 `lt detect-delay -Range 40m`의 출력을 그대로 저장한다. 다음 측정에서 `lt reset-analyses`를 실행하면 이력도 함께 지워진다
8. 단계별 p50으로 Mock AI 서버의 `STAGE_DELAYS_MS`(요청 → 1차, 1차 → 2차, 2차 → 3차, 3차 → 4차)를, 단계별 편차로 `JITTER_PCT`를 정한다
