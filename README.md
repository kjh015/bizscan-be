# 🔎 BizScan
**공공데이터 + AI로 완성하는 소상공인 맞춤형 비즈니스 컨설팅 웹 서비스, 비즈스캔**
<br><br>
  
2025.12.28 ~ 2026.02.20
<br><br>

[![Project Link](https://img.shields.io/badge/🌐%20Project%20Site-bizscan-000000?style=for-the-badge&logo=vercel&logoColor=white)](https://bizscan-web.vercel.app/)
<br><br>


### 💡 프로젝트 요약
**서비스 개요**
> BizScan은 공공 상권 데이터를 AI가 분석하여  
소상공인에게 **즉시 실행 가능한 전략(Action Plan)** 을 제공하는  
실행 중심 비즈니스 컨설팅 웹 서비스입니다.

> 기존 상권 분석 서비스가 “데이터 시각화”에 그쳤다면, BizScan은 **데이터 → 인사이트 → 실행 전략**까지 연결합니다.

**문제 정의**  
> 상권 데이터는 많지만,
소상공인이 실제로 무엇을 해야 하는지에 대한 구체적인 전략은 부족합니다.

**BizScan의 Solution**
> **데이터 → 인사이트 → 실행 전략(Action Plan)**  

> BizScan은 분석에서 그치지 않고
실행까지 이어지는 **AI 상권 컨설턴트**를 목표로 합니다.

<br><br>

### 🚀 Service Goals

#### [1] AI 상권 스캐너
> 공공데이터와 지역 정보를 자동 수집 및 분석하여 가게 현황을 한눈에 제공

#### [2] 실행형 AI 리포트 
> SWOT 기반 분석 + 구체적인 실행 전략 제시

#### [3] 소상공인의 성장 루트 설계
> 실행 → 기록 → 성과 확인 → 재분석  
지속 가능한 비즈니스 개선 구조

<br><br>

## Backend Overview
> BizScan Backend는 Spring Boot 기반 백엔드 서버와 FastAPI 기반 AI 서버로 구성됩니다.

### Backend Core Features
```
🔐 JWT 기반 인증
🏪 매장 정보 CRUD
📊 상권 데이터 수집 및 저장 (RDB + VectorDB)
🤖 AI SWOT 리포트 및 실행 전략 생성
📈 실행 관리 및 성과 추적
🚀 Docker 기반 CI/CD 자동 배포
```

### Infrastructure & DevOps
```
• CI/CD 파이프라인 최적화 (GitHub Actions + Self-hosted Runner)
• Prometheus + Grafana 기반 모니터링 시스템 구축
• Redis 캐시 도입 (JWT Refresh Token 관리 및 조회 성능 개선)
• Nginx 기반 HTTPS 도메인 연결 및 SSL 적용
• Docker 기반 컨테이너 환경 구성
```
<br><br>

<img width="1920" height="1080" alt="0  표지" src="https://github.com/user-attachments/assets/a285b1d7-a65a-425a-be45-60b8edf34767" />

<details>
<summary><b>📋 기획</b> — 문제 정의 · 서비스 · 경쟁사 · 포지셔닝 · 페르소나 · 여정지도</summary>
  <img width="1920" height="1080" alt="1 문제" src="https://github.com/user-attachments/assets/f1351653-80ab-417e-9dbd-23a8bf084a22" />
  <img width="1920" height="1080" alt="2 서비스" src="https://github.com/user-attachments/assets/4c3dd3ed-6bbf-404e-9629-836617e9516a" />
  <img width="1920" height="1080" alt="3 경쟁사리서치" src="https://github.com/user-attachments/assets/b0a976b4-9600-42ab-9f84-31501929e26c" />
  <img width="1920" height="1080" alt="4 포지셔닝맵" src="https://github.com/user-attachments/assets/a95f5495-93dd-4480-b887-3b5f193e57ea" />
  <img width="1920" height="1080" alt="5 페르소나" src="https://github.com/user-attachments/assets/ccea2733-437c-42ba-93b2-99477e7d0fb9" />
  <img width="1920" height="1080" alt="6 사용자여정지도" src="https://github.com/user-attachments/assets/c058aab7-02ce-4074-910c-4d1235b93d59" />
</details>

<details>
<summary><b>🧭 요구사항</b> — User Story · Menu Tree</summary>
  <img width="1920" height="1080" alt="7 user story" src="https://github.com/user-attachments/assets/3992837d-f86d-4e19-9b7a-e49c3b4256a4" />
  <img width="1920" height="1080" alt="8 user story" src="https://github.com/user-attachments/assets/fc3d38c1-2adb-44a3-b364-f4152ce17479" />
  <img width="1920" height="1080" alt="9 menu tree" src="https://github.com/user-attachments/assets/2d03d929-abc2-4d6e-aefe-a62655602475" />
</details>

<details>
<summary><b>🎨 디자인 · 화면</b> — 디자인 시스템 · 화면 설명</summary>
  <img width="1920" height="1080" alt="10 디자인시스템" src="https://github.com/user-attachments/assets/08391171-4b67-4c46-94ef-c25872725457" />
  <img width="1920" height="1080" alt="11 디자인시스템" src="https://github.com/user-attachments/assets/61ba6b29-c0c0-487b-9744-d1f2260e8b9c" />
  <img width="1920" height="1080" alt="12 화면설명" src="https://github.com/user-attachments/assets/f47c5261-32f4-4e69-a7a4-6b41eb0e7775" />
  <img width="1920" height="1080" alt="13 화면설명" src="https://github.com/user-attachments/assets/2866fd13-0871-478a-bac3-4dbcbdccf06f" />
  <img width="1920" height="1080" alt="14 화면설명" src="https://github.com/user-attachments/assets/98f6afbf-cfd7-403e-b86d-0a4206d1f320" />
  <img width="1920" height="1080" alt="15 화면설명" src="https://github.com/user-attachments/assets/84e7a9d4-3114-4bbb-a5a2-ba159c4e1281" />
  <img width="1920" height="1080" alt="16 화면설명" src="https://github.com/user-attachments/assets/d601c0ce-0f46-4bbd-bf58-193a945021e7" />
</details>

<br>

## System Architecture
<img width="1010" height="795" alt="최최종 인프라 구성도" src="https://github.com/user-attachments/assets/d5293add-87a4-4950-a5b5-e439243ca97d" />
<br><br>

## ERD
<img width="1000" alt="image" src="https://github.com/user-attachments/assets/dfc8b9bc-5618-41fa-866d-395519d2cfe2" />
<br><br>

## 🛠️ After Project: 비동기 분석 흐름 개선
> 팀 프로젝트 종료 후, 직접 구현한 분석 흐름을 다시 점검하며 정합성·보안·응답성 문제를 발견하고 개선했습니다.

AI 분석 요청부터 단계별 콜백, 상태 폴링으로 이어지는 비동기 처리 흐름을 개선 대상으로 삼았습니다.

정합성·보안 문제는 Testcontainers(MySQL 8 · Redis 7) 기반 재현 테스트를 먼저 작성하고 수정 전 코드에서 테스트가 실패하는 것을 확인한 뒤 개선했습니다. 개선 효과는 k6 부하 테스트와 Prometheus 지표로 검증했습니다.

### 분석 흐름

<img width="1000" alt="분석 요청 흐름" src="docs/images/분석요청흐름_설계의도.png" />

- **분석 요청(①·②)**: 백엔드 서버가 분석 요청을 저장하고 AI 서버에 분석을 요청합니다.
- **단계별 콜백(③~⑤)**: AI 서버는 분석을 4단계로 진행하며 각 단계가 완료될 때마다 백엔드 서버에 콜백을 전송합니다. 응답을 받지 못하면 최대 3회까지 시도합니다. 분석이 끝날 때까지 HTTP 연결을 유지하지 않도록 접수 응답과 결과 전달을 분리했습니다.
- **상태 폴링(⑥)**: 프론트엔드는 분석 상태 API를 주기적으로 호출합니다. 백엔드 서버는 현재 상태에 따라 다음 폴링까지의 대기 시간(`pollingTime`)을 응답에 포함합니다.

AI 서버의 단계별 작업과 콜백에 따른 분석 상태 변화는 다음과 같습니다.

<img width="800" alt="단계별 콜백 흐름" src="docs/images/단계별콜백흐름.png" />

---

### 1. 트랜잭션과 외부 API 호출 분리

> **설계 문서**: [트랜잭션 내부의 외부 API 호출 분리](docs/design/01-외부호출분리.md)

**문제**

AI 서버가 분석 요청을 받자마자 콜백을 전송하면 백엔드 서버에서 분석 요청을 조회하지 못해 404가 발생했습니다. 분석은 5분의 타임아웃이 발생할 때까지 진행되지 않았습니다.

또한 AI 서버가 응답하지 않으면 분석과 무관한 API까지 최대 30초 동안 대기하다 실패했습니다.

**원인**

- AI 서버 호출이 `@Transactional` 내부에서 실행되고 있었습니다. 분석 요청 데이터가 커밋되기 전에 콜백이 도착하면 다른 트랜잭션에서는 해당 데이터를 조회할 수 없었습니다.
- 외부 API 호출에 타임아웃이 설정되어 있지 않아 AI 서버의 응답을 기다리는 동안 DB 커넥션이 점유됐습니다. 동시 요청이 커넥션 풀 크기를 초과하면 콜백 처리에 필요한 커넥션까지 고갈됐습니다.
- OSIV가 활성화되어 있어 트랜잭션이 종료된 후에도 HTTP 요청이 끝날 때까지 DB 커넥션이 반환되지 않았습니다.
- `RestTemplateBuilder`가 의존성에 포함된 Apache HttpClient 5를 선택하면서 호스트당 동시 연결 수가 5개로 제한되어 있었습니다.

**해결**

- 분석 요청 저장과 AI 서버 호출을 분리했습니다(`AiAnalysisFacade`). 분석 요청을 먼저 저장하고 트랜잭션을 커밋한 뒤, 트랜잭션 외부에서 AI 서버를 호출하도록 변경했습니다.
- AI 서버 호출에 연결 타임아웃 2초, 읽기 타임아웃 5초를 설정했습니다. 호출 실패 시에는 별도 트랜잭션에서 분석 요청을 실패 상태로 변경합니다.
- OSIV를 비활성화하고 HTTP 클라이언트를 JDK 구현으로 고정했습니다.

---

### 2. 콜백 멱등성 보장

> **설계 문서**: [콜백 멱등성과 상태 전이 규칙](docs/design/02-콜백멱등성.md)

**문제**

동일한 콜백이 중복으로 도착하면 SWOT 및 전략 결과가 여러 번 저장됐습니다. 또한 뒤늦게 도착한 콜백이 이미 실패로 종료된 분석을 완료 상태로 변경하기도 했습니다.

**원인**

- 콜백 처리 과정에서 현재 분석 상태를 확인하지 않고 결과를 저장했습니다.
- 동일한 분석에 대한 동시 콜백을 제어하지 않았습니다.
- 결과 테이블에 중복 저장을 방지하는 유니크 제약이 없었습니다.

**해결**

- 분석 요청 행에 비관적 락(`SELECT ... FOR UPDATE`)을 적용해 동일 분석에 대한 콜백 처리를 직렬화했습니다.
- 분석 요청 엔티티에 상태 전이 메서드(`AnalysisRequest.advanceTo`)를 추가하고 모든 콜백의 상태 변경이 해당 메서드를 거치도록 했습니다. 결과는 상태가 실제로 바뀔 때만 저장합니다. 이미 종료된 분석은 상태를 변경하지 않고, 진행 중인 분석은 현재보다 뒤 단계로만 전이합니다(단계 건너뛰기는 허용).
- 이미 처리했거나 종료된 분석의 콜백은 무시하되 HTTP 200을 반환해 AI 서버의 불필요한 재시도를 방지했습니다.
- 결과 테이블 3개에 유니크 제약을 추가해 DB 수준에서도 중복 저장을 방지했습니다.

---

### 3. 서버 간 요청 서명 및 재전송 방지

> **설계 문서**: [서버 간 요청 서명과 재전송 차단](docs/design/03-서버간요청서명.md)

**문제**

콜백 API와 요약 API에 인증이 적용되어 있지 않아 외부에서 임의로 분석 결과를 변경하거나 분석을 실패 상태로 전환할 수 있었습니다.

**해결**

백엔드 서버와 AI 서버 사이의 요청에 HMAC-SHA256 기반 서명을 적용했습니다. 요청을 수신한 서버는 서명과 재전송 여부를 검증하고 검증에 성공한 요청만 처리합니다.

서명 규격은 백엔드 서버와 AI 서버에서 동일하게 구현하고 `bizscan-ai` README에도 명시했습니다.

#### 서명 적용 범위

| 요청 방향 | 서명 주체 | 서명 검증 대상 API |
| --- | --- | --- |
| AI 서버 → 백엔드 서버 | 콜백 전송·요약 조회 요청, Mock AI(Secret 설정 시) | `/api/analysis/callback/**`, `GET /api/swot/summary` |
| 백엔드 서버 → AI 서버 | AI 분석·벡터 API 호출 클라이언트(공통 인터셉터에서 서명) | `POST /api/analysis`, `/api/vector/**`(`/health` 제외) |

#### 서명 규격

```text
X-Bizscan-Timestamp: <epoch seconds>
X-Bizscan-Nonce: <16바이트 난수, 소문자 16진수 32자>
X-Bizscan-Signature: v1=<hex(HMAC-SHA256(secret, canonical))>

canonical = "<timestamp>\n<nonce>\n<METHOD>\n<path>\n<정렬한 query>\n<hex(SHA-256(본문 바이트))>"
```

각 구성 요소는 다음과 같이 정규화합니다.

- **Path**: Query String을 제외한 원본 경로를 URL 인코딩 변경 없이 사용합니다. HTTP 메서드와 경로를 서명에 포함해 다른 API에 기존 서명을 재사용할 수 없도록 했습니다.
- **Query String**: 이름과 값을 디코딩(`+`는 공백)한 뒤 UTF-8 기준 RFC 3986 규칙으로 다시 인코딩합니다. 영문 대소문자, 숫자, `-`, `.`, `_`, `~`만 유지하고 나머지는 대문자 `%XX`로 인코딩합니다. 이후 `(이름, 값)` 순으로 정렬해 `이름=값` 형태로 연결합니다. Query String이 없으면 빈 문자열을 사용합니다.
- **Body**: 실제 전송되는 본문 바이트의 SHA-256 해시를 사용합니다. 본문이 없는 경우 빈 바이트 배열의 해시를 사용합니다.
- **Nonce**: 요청마다 새로운 난수를 생성합니다. 재시도 요청에서도 Nonce를 새로 발급하며, 서명에 포함해 요청의 재전송 여부를 식별합니다.

백엔드 서버의 `InternalApiSignerTest`와 AI 서버의 `tests/test_signing.py`에 동일한 테스트 벡터를 적용해 두 구현의 서명 결과가 일치하는지 검증했습니다.

#### 서명 검증 절차

요청을 수신한 서버는 다음 순서로 검증합니다.

1. 서명 관련 필수 헤더가 모두 존재하는지 확인합니다.
2. Timestamp가 현재 시각 기준 ±300초 이내인지 확인합니다.
3. Nonce가 소문자 16진수 32자 형식인지 확인합니다.
4. 수신한 서명과 직접 계산한 서명을 상수 시간 비교(Constant-time Comparison)로 검증합니다.
5. Nonce를 기록하면서 이미 처리한 Nonce인지 판정합니다. 백엔드 서버는 Redis `SET NX`로 조회와 기록을 원자적으로 수행합니다.

모든 검증을 통과해야 요청을 처리하며, 하나라도 실패하면 HTTP 401을 반환합니다.

Nonce는 600초 동안 보관합니다.

- 백엔드 서버: Redis `SET NX EX 600`을 사용하며, 키 형식은 `internal:nonce:<nonce>`입니다.
- AI 서버: 프로세스 메모리에 저장합니다.

#### 백엔드 서버의 추가 보안 처리

**1. 요청 본문 크기 제한**

서명 검증 과정에서 요청 본문을 읽어야 하므로 검증 전에 본문 크기를 제한했습니다.

상한은 `internal-api.max-body-size`로 설정하며 기본값은 1MB입니다. 다음 경우에는 HTTP 413을 반환합니다.

- `Content-Length`가 설정된 상한을 초과하는 경우
- 본문 크기를 미리 알 수 없지만 실제로 읽은 크기가 상한을 초과하는 경우

**2. 역할 기반 접근 제어**

서명 검증에 성공한 요청에 `ROLE_INTERNAL_API` 권한을 부여하고 콜백 및 요약 API에도 해당 권한을 요구하도록 Spring Security 규칙을 추가했습니다.

서명 검증과 역할 검증에 동일한 보호 경로 목록(`InternalApiSignatureFilter.PROTECTED`)을 사용하도록 구성해, 두 검증 대상 경로가 불일치하여 인증이 누락되는 문제를 방지했습니다.

#### 에러 코드

| 에러 코드 | 발생 조건 |
| --- | --- |
| `INTERNAL401_1` | 필수 헤더 누락 |
| `INTERNAL401_2` | Timestamp 허용 범위 초과 |
| `INTERNAL401_3` | 서명 불일치(Timestamp·Nonce 형식 오류, 잘못된 Query String 인코딩 포함) |
| `INTERNAL401_4` | 재전송 요청(이미 처리한 Nonce) |
| `INTERNAL413_1` | 요청 본문 크기 상한 초과 |

로그에는 오류 사유와 요청 URI만 기록하도록 했습니다. AI 서버도 동일한 에러 코드를 사용합니다.

#### 로컬 실행 설정

- 백엔드 서버와 AI 서버에 동일한 `INTERNAL_API_SECRET` 환경 변수를 설정합니다. Secret은 32바이트 이상의 임의 문자열을 사용합니다.
- 환경 변수가 없거나 32바이트 미만이면 백엔드 서버가 기동되지 않도록 했습니다.
- 실제 Secret 값은 저장소에 커밋하지 않습니다. 통합 테스트에서는 `application-test.yml`에 정의된 테스트 전용 Secret을 사용합니다.
- Mock AI 서버 및 k6 부하 테스트 설정은 `load-test/README.md`의 「서버 간 요청 서명」 항목에 정리했습니다.

---

### 4. 폴링 간격 재산정

> **설계 문서**: [실측 기반 폴링 간격 재산정](docs/design/04-폴링간격재산정.md)

**문제**

기존에는 상태별 폴링 간격이 `2000 · 5000 · 8000 · 1500ms`로 코드에 고정되어 있었고 각 간격을 결정한 근거가 없었습니다.

실제 AI 서버로 분석 15건을 실행해 완료 감지 지연을 측정한 결과 p95가 3.4초였습니다. 완료 감지 지연은 분석이 완료된 시점부터 프론트엔드가 완료 상태를 확인하기까지 걸린 시간입니다.

**원인**

단계별 처리 시간을 측정하지 않고 폴링 간격을 설정한 것이 원인이었습니다.

실측 결과 3단계의 소요 시간이 p50 64.8초로 전체 분석 시간의 약 75%를 차지했고, 마지막 단계는 4.3초였습니다.

기존 3단계 폴링 간격은 8초로 마지막 단계의 소요 시간보다 길었습니다. 이 때문에 마지막 단계가 한 번의 폴링 대기 시간 안에 완료되면 프론트엔드가 다음 폴링까지 완료 사실을 확인하지 못해 감지 지연이 커졌습니다.

**해결**

- 상태 변경 시각을 기록하는 `analysis_status_history` 테이블을 추가해 단계별 소요 시간을 측정했습니다.
- 폴링 API가 완료 상태를 응답할 때 완료 시각과 현재 시각의 차이를 계산해 Micrometer 히스토그램(`analysis.completion.detect.delay`)으로 기록했습니다. 처음에는 감지 시각을 DB에 저장했지만 커밋 때문에 첫 완료 폴링 응답이 약 10ms 느려져 메트릭으로 변경했습니다.
- 폴링 간격을 `analysis.polling.interval-ms.<STATUS>` 설정으로 분리하고 단계별 소요 시간 p50의 1/4을 기준으로 1~5초 범위에서 재산정했습니다.

최종 폴링 간격은 다음과 같습니다.

**1400 · 3100 · 5000 · 1100ms**

5초 상한은 3단계 간격을 마지막 단계의 소요 시간(약 4.3초)에 가깝게 맞추려고 적용했습니다. 상한이 없으면 3단계 간격이 약 16초(p50 64.8초의 1/4)가 되어, 한 번 대기하는 사이에 마지막 단계가 통째로 지나가는 경우가 더 많아집니다.

#### 폴링 전략 비교

VU 20, 10분 동안 Mock AI에 실제 측정한 단계별 지연 시간을 적용해 테스트했습니다. 전략별 분석 건수는 135~139건입니다.

| 전략 | 분석당 폴링 | 상태 API 요청 수 | 완료 감지 지연 p50 / p95 |
| :--- | ---: | ---: | ---: |
| 고정 1초 | 87.0회 | 12,099 | 0.56 / 1.28초 |
| 고정 2초 | 44.8회 | 6,179 | 0.97 / 1.97초 |
| 기존 간격 | 16.3회 | 2,218 | 1.08 / 3.42초 |
| **재산정 간격** | **25.0회** | **3,379** | **0.59 / 1.33초** |

재산정한 폴링 전략은 고정 1초 전략보다 상태 API 요청을 약 72% 줄이면서도 완료 감지 지연 p95를 비슷한 수준으로 유지했습니다.

기존 전략과 비교하면 상태 API 요청은 약 52% 증가했지만 완료 감지 지연 p95는 약 61% 감소했습니다.

실제 단계별 소요 시간을 기준으로 간격을 조정해 기존 간격보다 상태 API 요청을 일부 늘리는 대신 완료 감지 지연을 고정 1초 전략 수준으로 줄였습니다.

---

### 📊 개선 결과

각 개선 사항은 재현 테스트와 부하 테스트로 개선 전후를 비교했습니다.

| 개선 항목 | 측정 지표 | 개선 전 | 개선 후 |
| :--- | :--- | ---: | ---: |
| 트랜잭션과 외부 호출 분리 | 즉시 콜백 시 분석 완료 실패율 (100건) | 100% | 0% |
| 트랜잭션과 외부 호출 분리 | AI 서버 무응답 시 무관한 API 실패율 | 80.6% | 0% |
| 트랜잭션과 외부 호출 분리 | AI 서버 무응답 시 커넥션 대기 요청 수 최대 (Hikari pending) | 140 | 0 |
| 콜백 멱등성 | 동일 콜백 N개 동시 수신 시 분석당 저장 수 (N = 2·10·50) | N배 | 1배 |
| 콜백 멱등성 | 종료 후 늦게 도착한 콜백의 상태 변경 | 10/10 | 0/10 |
| 서버 간 요청 서명 | 위조·변조·재전송 요청 9종 거부 | 0/9 | 9/9 |
| 폴링 간격 재산정 | 완료 감지 지연 p95 (폴링 전략 비교 기준) | 3.42초 | 1.33초 |

#### 기존 성능에 미친 영향

기존 정상 처리 성능에 회귀가 발생하지 않았는지도 함께 확인했습니다.

- 정상 흐름에서 분석 100건을 실행하고 개선 전후를 번갈아 3쌍 측정했습니다.
- 트랜잭션 분리 전후로 분석 완료 시간 p95는 4.19초에서 4.21초로, 콜백 처리 시간 p50은 25.8ms에서 26.9ms로 측정됐습니다. 멱등성 처리(락·유니크 제약) 전후로는 분석 완료 시간 p95가 4.22초에서 4.20초로, 콜백 처리 시간 p50이 27.8ms에서 26.5ms로 측정됐습니다. 모두 측정 잡음 범위로 판단했습니다.
- 서명 검증 비용은 백엔드 서버에서 콜백당 약 0.45ms(Redis 왕복 1회), AI 서버에서 요청당 약 0.05ms였습니다.
- 측정 과정에서 AI 서버의 Nonce 기록 비용이 누적 기록 수에 비례해 증가하는 문제를 발견하고 수정했습니다. 6만 건이 쌓인 상태에서 기록 1회 비용을 4.8ms에서 0.3µs로 줄였습니다.

#### 측정 환경

| 항목 | 환경 |
| --- | --- |
| CPU | Intel Core Ultra 5 125H |
| 메모리 | 32GB |
| OS | Windows 11 |
| 백엔드 | Spring Boot 3.4.1 · Java 21 |
| DB | MySQL 8.0 (Docker) |
| Cache | Redis 7 (Docker) |
| 부하 테스트 | k6 1.3.0 |
| AI 서버 | Mock AI (FastAPI) |

AI 서버는 Mock AI로 대체해 부하 테스트를 진행했으며, 단계별 소요 시간은 실제 AI 서버를 통해 측정한 값을 적용했습니다.

<br><br>


## Contributors

> 공공 상권 데이터를 기반으로 AI 분석 시스템을 설계하고,  
> 실행 가능한 비즈니스 전략을 제공하는 BizScan 팀입니다.



| PM | Design |
|:---:|:---:|
| [최근영](https://github.com/rmsdud7763) | [이연수](https://github.com/이연수) |
| <img src="https://avatars.githubusercontent.com/rmsdud7763" width="150" /> | <img src="https://github.githubassets.com/images/spinners/transparent.gif" width="150" /> |



| FE Developer | FE Developer | FE Developer |
|:---:|:---:|:---:|
| [김도형](https://github.com/dohyung001) | [박하은](https://github.com/prkhaeun) | [백수민](https://github.com/suminn01) |
| <img src="https://avatars.githubusercontent.com/dohyung001" width="150" /> | <img src="https://avatars.githubusercontent.com/prkhaeun" width="150" /> | <img src="https://avatars.githubusercontent.com/suminn01" width="150" /> |



| BE Developer | BE Developer | BE Developer | BE Developer | BE Developer |
|:---:|:---:|:---:|:---:|:---:|
| [김종혁](https://github.com/kjh015) | [신채린](https://github.com/shinchaerin79) | [김가빈](https://github.com/gcongK) | [편선아](https://github.com/Seona12) | [윤수정](https://github.com/Yoonssu) |
| <img src="https://avatars.githubusercontent.com/kjh015" width="150" /> | <img src="https://avatars.githubusercontent.com/shinchaerin79" width="150" /> | <img src="https://avatars.githubusercontent.com/gcongK" width="150" /> | <img src="https://avatars.githubusercontent.com/Seona12" width="150" /> | <img src="https://avatars.githubusercontent.com/Yoonssu" width="150" /> |

<br><br>


## Stacks  

### Design (UI/UX)
![Figma](https://img.shields.io/badge/Figma-F24E1E?style=for-the-badge&logo=figma&logoColor=white)
![Styled Components](https://img.shields.io/badge/Styled%20Components-DB7093?style=for-the-badge&logo=styled-components&logoColor=white)
![Adobe Photoshop](https://img.shields.io/badge/adobe%20photoshop-%2331A8FF.svg?style=for-the-badge&logo=adobe%20photoshop&logoColor=white)

### Frontend
![JavaScript](https://img.shields.io/badge/JavaScript-F7DF1E?style=for-the-badge&logo=javascript&logoColor=black)
![React](https://img.shields.io/badge/React-61DAFB?style=for-the-badge&logo=react&logoColor=black)
![Vite](https://img.shields.io/badge/Vite-4B32C3?style=for-the-badge&logo=vite&logoColor=white)
![axios](https://img.shields.io/badge/axios-007ACC?style=for-the-badge&logo=axios&logoColor=white)
![Vercel](https://img.shields.io/badge/Vercel-000000?style=for-the-badge&logo=vercel&logoColor=white)

### Backend
- #### Core Application (API Server)
  ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-6DB33F?style=for-the-badge&logo=spring-boot&logoColor=white)
  ![Spring Security](https://img.shields.io/badge/Spring%20Security-4A5B6D?style=for-the-badge&logo=spring-security&logoColor=white)
  ![Spring Data JPA](https://img.shields.io/badge/Spring%20Data%20JPA-5D8AA8?style=for-the-badge&logo=spring-data&logoColor=white)
  ![JWT](https://img.shields.io/badge/JWT-000000?style=for-the-badge&logo=json-web-tokens&logoColor=white)

- #### AI Server
  ![Python](https://img.shields.io/badge/Python-3776AB?style=for-the-badge&logo=python&logoColor=white)
  ![FastAPI](https://img.shields.io/badge/FastAPI-009688?style=for-the-badge&logo=fastapi&logoColor=white)
  ![Uvicorn](https://img.shields.io/badge/Uvicorn-000000?style=for-the-badge)
  ![LangChain](https://img.shields.io/badge/LangChain-000000?style=for-the-badge)
  ![Qdrant](https://img.shields.io/badge/Qdrant-FF4F8B?style=for-the-badge)

- #### Database & Cache
  ![MySQL](https://img.shields.io/badge/mysql-4479A1?style=for-the-badge&logo=mysql&logoColor=white)
  ![Redis](https://img.shields.io/badge/redis-FF4438?style=for-the-badge&logo=redis&logoColor=white)

- #### Infra & Deployment
  ![Docker](https://img.shields.io/badge/docker-%230db7ed.svg?style=for-the-badge&logo=docker&logoColor=white)
  ![Docker Compose](https://img.shields.io/badge/Docker%20Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white)
  ![Nginx](https://img.shields.io/badge/nginx-%23009639.svg?style=for-the-badge&logo=nginx&logoColor=white)
  ![AWS](https://img.shields.io/badge/AWS-%23FF9900.svg?style=for-the-badge&logo=amazon-aws&logoColor=white)
  ![GitHub Actions](https://img.shields.io/badge/GitHub%20Actions-2088FF?style=for-the-badge&logo=github-actions&logoColor=white)

- #### Monitoring
  ![Prometheus](https://img.shields.io/badge/Prometheus-E6522C?style=for-the-badge&logo=prometheus&logoColor=white)
  ![Grafana](https://img.shields.io/badge/Grafana-F46800?style=for-the-badge&logo=grafana&logoColor=white)
  ![Dozzle](https://img.shields.io/badge/Dozzle-000000?style=for-the-badge)

- #### API Documentation
  ![Swagger](https://img.shields.io/badge/Swagger-85EA2D?style=for-the-badge&logo=swagger&logoColor=black)


### Communication
![Notion](https://img.shields.io/badge/Notion-000000?style=for-the-badge&logo=notion&logoColor=white)
![Discord](https://img.shields.io/badge/Discord-5865F2?style=for-the-badge&logo=discord&logoColor=white)

<br><br>
## 협업 규칙

### 1) Git 브랜치 전략
- `main` : 배포용(항상 안정 상태 유지)
- `develop` : 개발 통합 브랜치
- `feature/#이슈번호-기능명` : 기능 개발
- `fix/#이슈번호-버그명` : 버그 수정
- `refactor/#이슈번호-내용` : 리팩토링
- `deploy/#이슈번호-내용` : 배포
<br>

### 2) 프로젝트 구조 결정
- **도메인형 구조**로 구성  
  - 도메인 별로 `controller / service / repository / dto / entity / exception / mapper` 등을 묶어서 관리
  - 공통(전역) 영역은 `global` 또는 `common` 패키지로 분리
<br>

### 3) 코드 컨벤션
- 네이밍: 클래스 `PascalCase`, 변수/메서드 `camelCase`, 상수 `UPPER_SNAKE_CASE`
- 커밋 메시지: `:emoji: Type: 내용` 형식 사용  
- 공통 응답 포맷 유지 (BaseResponse / ErrorCode 규칙 통일)
- Controller는 요청/응답 처리 중심, 비즈니스 로직은 Service에 위치

#### 🎯 Git Commit Convention
```
  🎉 Start: Start New Project [:tada]  
  ✨ Feat: 새로운 기능을 추가 [:sparkles]  
  🐛 Fix: 버그 수정 [:bug]  
  🎨 Design: CSS 등 사용자 UI 디자인 변경 [:art]  
  ♻️ Refactor: 코드 리팩토링 [:recycle]  
  🔧 Settings: Changing configuration files [:wrench]  
  🗃️ Comment: 필요한 주석 추가 및 변경 [:card_file_box]  
  ➕ Dependency/Plugin: Add a dependency/plugin [:heavy_plus_sign]  
  📝 Docs: 문서 수정 [:memo]  
  🔀 Merge: Merge branches [:twisted_rightwards_arrows:]  
  🚀 Deploy: Deploying stuff [:rocket]  
  🚚 Rename: 파일 혹은 폴더명을 수정하거나 옮기는 작업만인 경우 [:truck]  
  🔥 Remove: 파일을 삭제하는 작업만 수행한 경우 [:fire]  
  ⏪️ Revert: 전 버전으로 롤백 [:rewind]
```

<br>

### 4) PR 규칙
- PR은 **작게**(기능 단위) 올리기
- PR 템플릿 사용:
  - 관련 이슈 연결: `Close #이슈번호`
  - 변경 내용 요약 작성
  - 테스트/검증 내용 작성(가능하면 스크린샷/로그 포함)
- 최소 **1명 이상 리뷰 승인 후 머지**
- 머지는 원칙적으로 `Squash and merge` (커밋 히스토리 정리)

<br><br>


