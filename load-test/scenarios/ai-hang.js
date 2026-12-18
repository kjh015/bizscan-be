// ai-hang: AI 서버가 요청을 받고 응답하지 않을 때, 분석 요청과 무관한 API까지 영향을 받는지 확인한다.
//
// 두 시나리오를 동시에 실행한다.
//   analysis: 매장마다 한 번씩, 초당 ANALYSIS_RATE건의 분석 요청을 DURATION_S초 동안 보낸다
//   other:    내 정보 조회(GET /api/members/me, DB 조회)를 초당 OTHER_RATE건씩 같은 시간 동안 보낸다
//
// 준비:
//   - Mock AI 서버를 MOCK_MODE=hang으로 실행한다
//   - 시드 계정·매장을 ANALYSIS_RATE × DURATION_S개씩 만든다 (계정 하나에 매장 하나를 사용한다)
//   - lt reset-analyses로 이전 분석을 지운다
//
// 지표:
//   - k6: http_req_duration, http_req_failed
//     · {name:analysis_request}
//     · {name:member_me}
//   - HikariCP·Tomcat 지표는 Prometheus에서 확인한다
//     (load-test/README.md의 「커넥션 풀·스레드 지표」 참고)
import exec from 'k6/execution';
import { check } from 'k6';

import { getMe, requestAnalysis } from '../lib/api.js';
import { loginStores } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv, strEnv } from '../lib/config.js';

const ANALYSIS_RATE = intEnv('ANALYSIS_RATE', 1);
const OTHER_RATE = intEnv('OTHER_RATE', 5);
const DURATION_S = intEnv('DURATION_S', 60);
// 수정 전에는 분석 요청이 끝나지 않으므로 k6가 이 시간에 끊는다
const REQUEST_TIMEOUT = strEnv('REQUEST_TIMEOUT', '60s');
const STORE_COUNT = ANALYSIS_RATE * DURATION_S;

export const options = {
    setupTimeout: '5m',
    scenarios: {
        analysis: {
            executor: 'constant-arrival-rate',
            exec: 'analysis',
            rate: ANALYSIS_RATE,
            timeUnit: '1s',
            duration: `${DURATION_S}s`,
            preAllocatedVUs: STORE_COUNT,
            maxVUs: STORE_COUNT,
            gracefulStop: '70s',
        },
        other: {
            executor: 'constant-arrival-rate',
            exec: 'other',
            rate: OTHER_RATE,
            timeUnit: '1s',
            duration: `${DURATION_S}s`,
            preAllocatedVUs: 50,
            maxVUs: 300,
            gracefulStop: '70s',
        },
    },
    // 요약에 이름별 지표가 나오게 기준(threshold)을 설정한다. 수정 전에는 넘는 것이 정상이다
    thresholds: {
        'http_req_duration{name:analysis_request}': ['p(95)<10000'],
        'http_req_failed{name:member_me}': ['rate==0'],
        'http_req_duration{name:member_me}': ['p(95)<1000'],
    },
    summaryTrendStats: SUMMARY_TREND_STATS,
};

export function setup() {
    return { stores: loginStores(STORE_COUNT) };
}

export function analysis(data) {
    const store = data.stores[exec.scenario.iterationInTest % STORE_COUNT];
    const res = requestAnalysis(store.storeId, true, store.token, REQUEST_TIMEOUT);
    // AI 서버가 응답하지 않으면 분석 요청은 실패해야 한다. 여기서는 정해진 시간 안에 응답이 오는지만 확인한다
    check(res, { 'analysis_request answered': (r) => r.status !== 0 });
}

export function other(data) {
    const res = getMe(data.stores[0].token);
    check(res, { 'member_me 2xx': (r) => r.status >= 200 && r.status < 300 });
}
