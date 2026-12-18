// analysis-latency: 분석 요청 API(POST /api/analysis)가 얼마나 빨리 응답하는지 잰다. Mock AI 서버 모드만 바꿔 두 번 실행한다.
//   MOCK_MODE=normal: AI 서버가 바로 응답하고 결과는 콜백으로 보낸다 (지금 설계)
//   MOCK_MODE=sync:   AI 서버가 1~4차 콜백을 모두 보낸 뒤에야 응답한다 (동기 설계를 흉내 낸다)
// sync는 분석이 끝날 때까지 백엔드 서버 요청 스레드가 점유된다. 백엔드 서버의 AI 서버 읽기 타임아웃(ai.fastapi.read-timeout, 기본 5s)보다 오래
// 걸리므로 sync 측정에서는 백엔드 서버를 AI_FASTAPI_READ_TIMEOUT=120s로 실행한다.
//
// 준비: 시드 계정·매장을 ANALYSIS_COUNT개 만들고 lt reset-analyses로 이전 분석을 지운다. Mock AI 지연은 두 모드에서 같게 설정한다
// 지표: http_req_duration{name:analysis_request} p50/p95, analysis_e2e_ms
import exec from 'k6/execution';
import { check } from 'k6';

import { runAnalysis } from '../lib/analysis.js';
import { loginStores } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv, strEnv } from '../lib/config.js';

const ANALYSIS_COUNT = intEnv('ANALYSIS_COUNT', 10);
const VUS = intEnv('VUS', 10);
const TIMEOUT_MS = intEnv('ANALYSIS_TIMEOUT_MS', 6 * 60 * 1000);
const REQUEST_TIMEOUT = strEnv('REQUEST_TIMEOUT', '180s');

export const options = {
    setupTimeout: '5m',
    scenarios: {
        latency: {
            executor: 'shared-iterations',
            vus: Math.min(VUS, ANALYSIS_COUNT),
            iterations: ANALYSIS_COUNT,
            maxDuration: '15m',
        },
    },
    thresholds: {
        analysis_completed: [`count==${ANALYSIS_COUNT}`],
        'http_req_duration{name:analysis_request}': ['max>=0'],
    },
    summaryTrendStats: SUMMARY_TREND_STATS,
};

export function setup() {
    return { stores: loginStores(ANALYSIS_COUNT) };
}

export default function (data) {
    const store = data.stores[exec.scenario.iterationInTest];
    const outcome = runAnalysis(store.storeId, store.token, {
        timeoutMs: TIMEOUT_MS,
        requestTimeout: REQUEST_TIMEOUT,
    });
    check(outcome, { 'analysis COMPLETED': (o) => o.status === 'COMPLETED' });
}
