// callback-late: 폴링 시간 초과(생성 후 5분)로 FAILED가 된 분석에 4차 콜백이 늦게 오면 끝난 분석의 상태가 바뀌는지 확인한다.
//
// 준비: Mock AI 서버를 MOCK_MODE=late, JITTER_PCT=0, STAGE_DELAYS_MS=500,1000,1000,1000으로 실행한다.
//       LATE_DELAY_MS(기본 330000)가 지나 4차 콜백이 오므로 분석은 그 전에 폴링 시간 초과로 FAILED가 된다.
//       시드 계정·매장을 ANALYSIS_COUNT개 만들고 이전 측정의 분석은 lt reset-analyses로 지운다
// 흐름: 분석을 모두 동시에 요청하고 1초 간격으로 폴링해 끝난 상태를 기록한다. 4차 콜백이 온 뒤인 CHECK_AT_MS(요청 기준)에 다시 조회한다
// 지표: status_changed_after_end(끝난 뒤 상태가 바뀐 분석 수), analysis_failed(시간 초과로 끝난 분석 수)
//       세부 계획이 저장됐는지는 끝난 뒤 lt check-callbacks로 확인한다
// 기대: 수정 전에는 늦은 4차 콜백이 FAILED를 COMPLETED로 덮어쓰고, 수정 후에는 status_changed_after_end가 0이다
import exec from 'k6/execution';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';

import { result, getAnalysisStatus } from '../lib/api.js';
import { runAnalysis } from '../lib/analysis.js';
import { loginStores } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv } from '../lib/config.js';

const ANALYSIS_COUNT = intEnv('ANALYSIS_COUNT', 10);
// Spring 폴링 타임아웃(5분)보다 길게 기다려야 시간 초과를 볼 수 있다
const TIMEOUT_MS = intEnv('ANALYSIS_TIMEOUT_MS', 6 * 60 * 1000);
// 4차 콜백(요청 후 약 LATE_DELAY_MS + 2.5초)이 처리된 뒤에 다시 조회한다
const CHECK_AT_MS = intEnv('CHECK_AT_MS', 6 * 60 * 1000);

const statusChangedAfterEnd = new Counter('status_changed_after_end');

export const options = {
    setupTimeout: '5m',
    scenarios: {
        late: {
            executor: 'per-vu-iterations',
            vus: ANALYSIS_COUNT,
            iterations: 1,
            maxDuration: '15m',
        },
    },
    thresholds: {
        status_changed_after_end: ['count==0'],
    },
    summaryTrendStats: SUMMARY_TREND_STATS,
};

export function setup() {
    return { stores: loginStores(ANALYSIS_COUNT) };
}

export default function (data) {
    const store = data.stores[exec.vu.idInTest - 1];
    const started = Date.now();
    const outcome = runAnalysis(store.storeId, store.token, { timeoutMs: TIMEOUT_MS, pollMs: 1000 });
    if (!outcome.requestId) {
        return;
    }

    const waitMs = CHECK_AT_MS - (Date.now() - started);
    if (waitMs > 0) {
        sleep(waitMs / 1000);
    }
    const later = result(getAnalysisStatus(outcome.requestId, store.token));
    const laterStatus = later ? later.status : null;
    if (laterStatus !== outcome.status) {
        statusChangedAfterEnd.add(1);
        console.log(`requestId=${outcome.requestId} ${outcome.status} -> ${laterStatus}`);
    }
    check(laterStatus, { 'status unchanged after end': (s) => s === outcome.status });
}
