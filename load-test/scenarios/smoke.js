// smoke: 로그인 → 분석 요청 → 완료까지 폴링을 1건 실행한다. 스크립트·서버·Mock AI 서버가 연동되는지만 확인하고 수치는 확인하지 않는다.
// 통과 기준: 분석 1건이 COMPLETED가 되고 HTTP 실패가 0건이다.
//
// 준비: Mock AI 서버(normal 모드)와 로컬 Spring을 실행하고 시드 계정·매장을 만든다 (load-test/README.md)
import { check } from 'k6';

import { getMyStore, result } from '../lib/api.js';
import { runAnalysis } from '../lib/analysis.js';
import { account, login, seedPassword } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv } from '../lib/config.js';

const TIMEOUT_MS = intEnv('ANALYSIS_TIMEOUT_MS', 6 * 60 * 1000);

export const options = {
    scenarios: {
        smoke: { executor: 'per-vu-iterations', vus: 1, iterations: 1, maxDuration: '8m' },
    },
    thresholds: {
        http_req_failed: ['rate==0'],
        checks: ['rate==1'],
        analysis_completed: ['count==1'],
    },
    summaryTrendStats: SUMMARY_TREND_STATS,
};

export function setup() {
    const token = login(account(1).email, seedPassword());
    if (!token) {
        throw new Error(`${account(1).email} 로그인 실패. lt seed-members, lt seed-stores를 먼저 실행한다`);
    }
    const store = result(getMyStore(token));
    if (!store || !store.storeId) {
        throw new Error(`${account(1).email}의 매장이 없다. lt seed-stores를 먼저 실행한다`);
    }
    return { token, storeId: store.storeId };
}

export default function (data) {
    const outcome = runAnalysis(data.storeId, data.token, { timeoutMs: TIMEOUT_MS });
    console.log(
        `requestId=${outcome.requestId} status=${outcome.status} polls=${outcome.polls} e2e=${outcome.e2eMs}ms`,
    );
    check(outcome, { 'analysis COMPLETED': (o) => o.status === 'COMPLETED' });
}
