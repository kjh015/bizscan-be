// callback-duplicate: AI 서버가 같은 콜백을 동시에 여러 번 보낼 때 분석이 끝까지 가는지와 결과가 몇 번 저장되는지 확인한다.
// AI 서버는 타임아웃·5xx면 같은 콜백을 다시 보내므로, Spring이 저장은 했는데 응답이 늦으면 같은 콜백이 두 번 온다.
//
// 준비: Mock AI 서버를 MOCK_MODE=duplicate로 실행하고 DUPLICATE_COUNT로 겹치는 수를 정한다. 지연은 짧게 설정한다(STAGE_DELAYS_MS=500,1000,1000,1000).
//       시드 계정·매장을 ANALYSIS_COUNT개 만들고 이전 측정의 분석은 lt reset-analyses로 지운다
// 지표: analysis_completed / analysis_failed / analysis_timed_out / analysis_rejected
//       저장 건수는 DB에서 센다. 끝난 뒤 lt check-callbacks로 분석마다 SWOT·전략·세부 계획 수가 기대값(4·3·9)과 다른 분석을 센다
// 기대: 수정 전에는 결과가 DUPLICATE_COUNT배로 저장되거나 분석이 FAILED가 되고, 수정 후에는 모두 COMPLETED이고 기대값과 다른 분석이 없다
import exec from 'k6/execution';
import { check } from 'k6';

import { runAnalysis } from '../lib/analysis.js';
import { loginStores } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv } from '../lib/config.js';

const ANALYSIS_COUNT = intEnv('ANALYSIS_COUNT', 50);
const VUS = intEnv('VUS', 10);
// 짧은 지연이면 4~5초에 끝난다. 재시도가 겹쳐도 이 시간이면 끝난다(Spring 폴링 타임아웃 5분을 기다리지 않는다)
const TIMEOUT_MS = intEnv('ANALYSIS_TIMEOUT_MS', 60000);

export const options = {
    setupTimeout: '5m',
    scenarios: {
        duplicate: {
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
    const store = data.stores[exec.scenario.iterationInTest];
    const outcome = runAnalysis(store.storeId, store.token, { timeoutMs: TIMEOUT_MS, pollMs: 1000 });
    if (outcome.status !== 'COMPLETED') {
        console.log(`storeId=${store.storeId} requestId=${outcome.requestId} status=${outcome.status}`);
    }
    check(outcome, { 'analysis COMPLETED': (o) => o.status === 'COMPLETED' });
}
