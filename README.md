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
> BizScan Backend는 Spring Boot 기반 API 서버와 FastAPI 기반 AI 서버로 구성됩니다.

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
<img width="1920" height="1080" alt="1 문제" src="https://github.com/user-attachments/assets/f1351653-80ab-417e-9dbd-23a8bf084a22" />
<img width="1920" height="1080" alt="2 서비스" src="https://github.com/user-attachments/assets/4c3dd3ed-6bbf-404e-9629-836617e9516a" />
<img width="1920" height="1080" alt="3 경쟁사리서치" src="https://github.com/user-attachments/assets/b0a976b4-9600-42ab-9f84-31501929e26c" />
<img width="1920" height="1080" alt="4 포지셔닝맵" src="https://github.com/user-attachments/assets/a95f5495-93dd-4480-b887-3b5f193e57ea" />
<img width="1920" height="1080" alt="5 페르소나" src="https://github.com/user-attachments/assets/ccea2733-437c-42ba-93b2-99477e7d0fb9" />
<img width="1920" height="1080" alt="6 사용자여정지도" src="https://github.com/user-attachments/assets/c058aab7-02ce-4074-910c-4d1235b93d59" />
<img width="1920" height="1080" alt="7 user story" src="https://github.com/user-attachments/assets/3992837d-f86d-4e19-9b7a-e49c3b4256a4" />
<img width="1920" height="1080" alt="8 user story" src="https://github.com/user-attachments/assets/fc3d38c1-2adb-44a3-b364-f4152ce17479" />
<img width="1920" height="1080" alt="9 menu tree" src="https://github.com/user-attachments/assets/2d03d929-abc2-4d6e-aefe-a62655602475" />
<img width="1920" height="1080" alt="10 디자인시스템" src="https://github.com/user-attachments/assets/08391171-4b67-4c46-94ef-c25872725457" />
<img width="1920" height="1080" alt="11 디자인시스템" src="https://github.com/user-attachments/assets/61ba6b29-c0c0-487b-9744-d1f2260e8b9c" />
<img width="1920" height="1080" alt="12 화면설명" src="https://github.com/user-attachments/assets/f47c5261-32f4-4e69-a7a4-6b41eb0e7775" />
<img width="1920" height="1080" alt="13 화면설명" src="https://github.com/user-attachments/assets/2866fd13-0871-478a-bac3-4dbcbdccf06f" />
<img width="1920" height="1080" alt="14 화면설명" src="https://github.com/user-attachments/assets/98f6afbf-cfd7-403e-b86d-0a4206d1f320" />
<img width="1920" height="1080" alt="15 화면설명" src="https://github.com/user-attachments/assets/84e7a9d4-3114-4bbb-a5a2-ba159c4e1281" />
<img width="1920" height="1080" alt="16 화면설명" src="https://github.com/user-attachments/assets/d601c0ce-0f46-4bbd-bf58-193a945021e7" />

<br>

## System Architecture
<img width="1010" height="795" alt="최최종 인프라 구성도" src="https://github.com/user-attachments/assets/d5293add-87a4-4950-a5b5-e439243ca97d" />
<br><br>

## ERD
<img width="1000" alt="image" src="https://github.com/user-attachments/assets/dfc8b9bc-5618-41fa-866d-395519d2cfe2" />
<br><br>


### Contributors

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
## 서버 간 요청 서명

Spring 서버와 AI 서버는 서로 주고받는 요청에 HMAC 서명을 적용한다. 요청을 수신한 서버는 서명을 검증한 뒤 검증에 성공한 요청만 처리한다. `bizscan-be`와 `bizscan-ai` 두 저장소의 README에는 같은 서명 규격을 명시한다.

| 요청 방향 | 서명 주체 | 서명 검증 대상 API |
| --- | --- | --- |
| AI 서버 → Spring | `send_callback`, `get_summary_data`(요청 시도마다 새로 서명), Mock AI(`SIGN_SECRET` 설정 시) | `/api/analysis/callback/**`, `GET /api/swot/summary` |
| Spring → AI 서버 | `aiAnalysisRestTemplate`, `aiVectorRestTemplate`(`InternalApiSigningInterceptor`) | `POST /api/analysis`, `/api/vector/**`(헬스 체크(`/health`) 제외) |

### 서명 규격

모든 서명 요청에는 다음 세 가지 HTTP 헤더를 포함한다.

```text
X-Bizscan-Timestamp: <epoch seconds>
X-Bizscan-Nonce: <16바이트 난수, 소문자 16진수 32자>
X-Bizscan-Signature: v1=<hex(HMAC-SHA256(secret, canonical))>
```

서명에 사용하는 Canonical String은 다음 형식으로 구성한다.

```text
canonical = "<timestamp>\n<nonce>\n<METHOD>\n<path>\n<정렬한 query>\n<hex(SHA-256(본문 바이트))>"
```

각 구성 요소의 규칙은 다음과 같다.

- **Path**: Query String을 제외한 경로를 사용하며 URL 인코딩을 변경하지 않고 원본 경로를 그대로 사용한다. HTTP 메서드와 경로가 서명에 포함되므로 다른 API에 기존 서명을 재사용할 수 없다.
- **Query String**: Query Parameter를 `&` 기준으로 분리한 뒤 각 Query Parameter의 이름과 값을 디코딩한다. 이때 `+`는 공백으로 처리한다. 디코딩한 이름과 값은 UTF-8 바이트 기준 RFC 3986 규칙대로 다시 인코딩한다. 영문 대소문자, 숫자, `-`, `.`, `_`, `~`만 그대로 유지하고 나머지는 대문자 `%XX` 형식으로 인코딩한다. 이후 `(이름, 값)` 순으로 정렬하고 `이름=값` 형식으로 연결한다. Query String이 없으면 빈 문자열을 사용한다.
- **Body**: 실제 전송하는 본문 바이트를 그대로 SHA-256으로 해시한다. 본문이 없는 요청은 빈 바이트 배열의 해시를 사용한다.
- **Nonce**: 요청마다 새로운 난수를 생성한다. 재시도 요청도 반드시 새로운 Nonce를 사용한다. Nonce 역시 서명에 포함되므로 요청이 탈취되더라도 Nonce만 변경해 유효한 서명을 재생성할 수 없다.

테스트 벡터는 Spring 서버의 `InternalApiSignerTest`와 AI 서버의 `tests/test_signing.py`에 같은 값으로 들어 있다.

### 서명 검증 및 재전송 방지

요청을 수신한 서버는 다음 순서로 서명을 검증한다.

1. **필수 헤더 확인**: 서명 관련 헤더가 모두 있는지 확인한다.
2. **Timestamp 검증**: Timestamp가 현재 시각 기준 ±300초 이내인지 확인한다.
3. **Nonce 형식 검증**: Nonce가 소문자 16진수 32자 형식인지 확인한다.
4. **Signature 검증**: 수신한 서명과 서버에서 계산한 서명을 상수 시간 비교(Constant-time Comparison)로 검증한다.
5. **재전송 여부 확인**: 이미 처리한 Nonce인지 확인한다. 처리한 Nonce는 600초 동안 보관한다.

검증 단계 중 하나라도 실패하면 HTTP 401로 요청을 거부한다.

재전송 방지를 위한 Nonce 저장소는 서버별로 다르게 구성한다.

- **Spring 서버**: Redis에 `internal:nonce:<nonce>` 키로 저장한다.
- **AI 서버**: 프로세스 메모리에 저장한다.

따라서 같은 초에 같은 본문으로 요청하더라도 Nonce가 다르면 서명이 서로 달라지므로 두 요청 모두 정상적으로 처리할 수 있다.

### Spring 서버의 추가 처리

Spring 서버는 서명 검증 전에 요청 본문을 읽는다. 비정상적으로 큰 요청의 메모리 사용을 제한하도록 본문 크기 상한을 사전에 설정한다.

- 본문 크기 상한은 `internal-api.max-body-size` 설정으로 지정하며 기본값은 1MB다.
- `Content-Length`가 상한을 초과하면 본문을 읽지 않고 HTTP 413으로 거부한다.
- `Content-Length`가 없거나 본문 크기를 사전에 알 수 없는 경우에도 설정한 상한까지만 읽으며 상한을 초과하면 HTTP 413으로 거부한다.

서명 검증에 성공한 요청에는 `ROLE_INTERNAL_API` 역할을 부여한다. 콜백 및 요약 API는 Spring Security 권한 규칙에서도 이 역할을 요구한다.

서명 검증 대상 경로와 역할 검사 대상 경로가 서로 달라지지 않도록 두 설정 모두 `InternalApiSignatureFilter.PROTECTED`에 정의된 같은 경로 목록을 사용한다.

### 오류 코드

Spring 서버는 서명 검증 실패 및 본문 크기 상한 초과 시 다음 오류 코드를 반환한다.

| 오류 코드 | 발생 조건 |
| --- | --- |
| `INTERNAL401_1` | 필수 헤더 누락(Nonce 헤더 포함) |
| `INTERNAL401_2` | Timestamp 허용 범위 초과 |
| `INTERNAL401_3` | 서명 불일치(Timestamp·Nonce 형식 오류, 깨진 Query String 인코딩 포함) |
| `INTERNAL401_4` | 이미 처리한 Nonce 재사용 |
| `INTERNAL413_1` | 요청 본문 크기 상한 초과 |

로그에는 오류 발생 사유와 요청 URI만 기록한다.

AI 서버도 서명 검증 실패와 본문 크기 상한 초과에 같은 오류 코드로 응답한다. AI 서버 전용 코드(`INTERNAL422_1` 등)는 `bizscan-ai` README의 「오류 응답」 항목을 참고한다.

### 로컬 실행 설정

Spring 서버와 AI 서버 모두 `INTERNAL_API_SECRET` 환경 변수를 설정해야 한다.

- `INTERNAL_API_SECRET`에는 32바이트 이상의 임의 문자열을 설정한다.
- 두 서버에 같은 값을 설정해야 한다.
- IntelliJ 실행 구성의 환경 변수 또는 셸 환경 변수로 설정할 수 있다.
- 환경 변수가 없거나 길이가 32바이트 미만이면 Spring 서버는 기동하지 않는다.
- 실제 Secret 값은 저장소에 커밋하지 않는다.
- 통합 테스트에서는 `application-test.yml`에 정의된 테스트 전용 Secret을 사용한다.

Mock AI 서버 및 k6 부하 테스트 관련 설정은 `load-test/README.md`의 「서버 간 요청 서명」 항목을 참고한다.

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
