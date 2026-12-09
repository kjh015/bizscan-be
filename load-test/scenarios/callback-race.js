// callback-race: AI 서버가 분석 요청에 응답하기 전에 1차 콜백을 보낼 때, 분석이 몇 건이나 끝까지 가는지 센다.
// 분석 요청이 커밋되기 전에 콜백이 도착하면 콜백이 분석 요청을 찾지 못해(404) 분석이 FAILED가 되거나 REQUEST에 멈춘다.
//
// 준비: Mock AI 서버를 MOCK_MODE=instant로 실행하고 지연을 짧게 설정한다(STAGE_DELAYS_MS=500,1000,1000,1000).
//       시드 계정·매장을 ANALYSIS_COUNT개 만들고, 이전 측정의 분석은 lt reset-analyses로 지운다
// 지표: analysis_completed / analysis_failed / analysis_timed_out(ANALYSIS_TIMEOUT_MS 안에 끝나지 않음, REQUEST에 멈춘 경우) / analysis_rejected
// 기대: 수정 전에는 대부분 실패하고, 수정 후에는 analysis_completed == ANALYSIS_COUNT다
import exec from 'k6/execution';
import { check } from 'k6';

import { runAnalysis } from '../lib/analysis.js';
import { loginStores } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv } from '../lib/config.js';

const ANALYSIS_COUNT = intEnv('ANALYSIS_COUNT', 100);
const VUS = intEnv('VUS', 20);
// 짧은 지연이면 4~5초에 끝난다. 이 시간 안에 끝나지 않으면 멈춘 것으로 판단한다(Spring 폴링 타임아웃 5분을 기다리지 않는다)
const TIMEOUT_MS = intEnv('ANALYSIS_TIMEOUT_MS', 20000);

export const options = {
    setupTimeout: '5m',
    scenarios: {
        race: {
            executor: 'shared-iterations',
            vus: Math.min(VUS, ANALYSIS_COUNT),
            iterations: ANALYSIS_COUNT,
            maxDuration: '15m',
        },
    },
    thresholds: {
        analysis_completed: [`count==${ANALYSIS_COUNT}`],
    },
    summaryTrendStats: SUMMARY_TREND_STATS,
};

export function setup() {
    return { stores: loginStores(ANALYSIS_COUNT) };
}

export default function (data) {
    // 반복마다 다른 매장을 사용한다. 멈춘 분석이 있는 매장은 다시 요청하면 ANALYSIS_ALREADY_IN_PROGRESS로 거절된다
    const store = data.stores[exec.scenario.iterationInTest];
    const outcome = runAnalysis(store.storeId, store.token, { timeoutMs: TIMEOUT_MS, pollMs: 1000 });
    if (outcome.status !== 'COMPLETED') {
        console.log(`storeId=${store.storeId} requestId=${outcome.requestId} status=${outcome.status}`);
    }
    check(outcome, { 'analysis COMPLETED': (o) => o.status === 'COMPLETED' });
}
