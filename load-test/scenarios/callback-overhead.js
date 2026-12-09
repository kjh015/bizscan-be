// callback-overhead: 콜백 처리 방식을 바꾼 뒤에도 정상 흐름과 무관한 API의 성능이 그대로인지 확인한다.
// 코드 전·후를 같은 조건으로 실행해 비교하고 Mock AI 모드만 바꿔 중복 콜백이 있을 때의 영향도 확인한다.
//
// 두 시나리오를 동시에 실행한다.
//   analysis: 분석 ANALYSIS_COUNT건을 VUS개로 나눠 요청하고 POLL_MS 간격(기본 1초)으로 끝날 때까지 폴링한다.
//             POLL_MS=0이면 응답의 pollingTime만큼 기다린다(서버의 폴링 간격 설정을 바꾼 뒤 확인할 때 사용한다)
//   other:    내 정보 조회(GET /api/members/me, DB 조회)를 초당 OTHER_RATE건씩 DURATION_S초 동안 보낸다
//
// 준비: Mock AI 서버를 MOCK_MODE=normal(중복 없음) 또는 duplicate(DUPLICATE_COUNT=2·3)로 실행하고 지연을 짧게 설정한다(STAGE_DELAYS_MS=500,1000,1000,1000).
//       시드 계정·매장을 ANALYSIS_COUNT개 만들고 이전 측정의 분석은 lt reset-analyses로 지운다
// 지표:
//   - k6: analysis_e2e_ms, http_req_duration{name:analysis_status}(폴링), http_req_duration·http_req_failed{name:member_me}
//   - 콜백 처리 시간은 Spring의 http_server_requests_seconds로 확인한다. p50·p95를 확인하려면 Spring을
//     --management.metrics.distribution.percentiles-histogram.http.server.requests=true로 실행한다
//   - HikariCP 지표는 Prometheus에서 확인한다
import exec from 'k6/execution';
import { check } from 'k6';

import { getMe } from '../lib/api.js';
import { runAnalysis } from '../lib/analysis.js';
import { loginStores } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv } from '../lib/config.js';

const ANALYSIS_COUNT = intEnv('ANALYSIS_COUNT', 100);
const VUS = intEnv('VUS', 20);
const OTHER_RATE = intEnv('OTHER_RATE', 5);
// 분석이 모두 끝날 때까지 무관한 API를 함께 보낸다. 분석 100건·VUS 20이면 약 25초 걸린다
const DURATION_S = intEnv('DURATION_S', 40);
const TIMEOUT_MS = intEnv('ANALYSIS_TIMEOUT_MS', 60000);
const POLL_MS = intEnv('POLL_MS', 1000);

export const options = {
    setupTimeout: '5m',
    scenarios: {
        analysis: {
            executor: 'shared-iterations',
            exec: 'analysis',
            vus: Math.min(VUS, ANALYSIS_COUNT),
            iterations: ANALYSIS_COUNT,
            maxDuration: '10m',
        },
        other: {
            executor: 'constant-arrival-rate',
            exec: 'other',
            rate: OTHER_RATE,
            timeUnit: '1s',
            duration: `${DURATION_S}s`,
            preAllocatedVUs: 20,
            maxVUs: 100,
        },
    },
    // 요약에 이름별 지표가 나오게 기준(threshold)을 설정한다
    thresholds: {
        analysis_completed: [`count==${ANALYSIS_COUNT}`],
        'http_req_duration{name:analysis_status}': ['max>=0'],
        'http_req_failed{name:member_me}': ['rate==0'],
        'http_req_duration{name:member_me}': ['max>=0'],
    },
    summaryTrendStats: SUMMARY_TREND_STATS,
};

export function setup() {
    return { stores: loginStores(ANALYSIS_COUNT) };
}

export function analysis(data) {
    const store = data.stores[exec.scenario.iterationInTest];
    const outcome = runAnalysis(store.storeId, store.token, {
        timeoutMs: TIMEOUT_MS,
        pollMs: POLL_MS > 0 ? POLL_MS : undefined,
    });
    if (outcome.status !== 'COMPLETED') {
        console.log(`storeId=${store.storeId} requestId=${outcome.requestId} status=${outcome.status}`);
    }
    check(outcome, { 'analysis COMPLETED': (o) => o.status === 'COMPLETED' });
}

export function other(data) {
    const res = getMe(data.stores[0].token);
    check(res, { 'member_me 2xx': (r) => r.status >= 200 && r.status < 300 });
}
