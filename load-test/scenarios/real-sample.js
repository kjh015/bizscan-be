// real-sample: 실제 AI 서버로 분석을 한 건씩 차례로 ANALYSIS_COUNT건 실행한다. 단계별 실제 소요 시간을 상태 이력에 남긴다.
// 실제 OpenAI를 호출하므로 비용이 든다(분석 1건에 채팅 호출 약 8회, Qdrant가 켜져 있으면 임베딩 4회 추가). 에이전트는 실행하지 않는다.
// 분석끼리 겹치지 않게 1 VU로 실행하므로 AI 서버가 다른 분석을 처리하느라 늦어진 시간이 섞이지 않는다.
//
// 준비: 실제 AI 서버를 Mock AI 서버 대신 실행하고 공공데이터를 넣는다(load-test/README.md).
//       시드 계정·매장을 ANALYSIS_COUNT개 이상 만들고 이전 분석은 lt reset-analyses로 지운다
// 끝나면 lt stage-durations로 단계별 소요 시간을, lt detect-delay로 완료 감지 지연을 확인한다
import exec from 'k6/execution';
import { check, sleep } from 'k6';

import { runAnalysis } from '../lib/analysis.js';
import { loginStores } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv } from '../lib/config.js';

const ANALYSIS_COUNT = intEnv('ANALYSIS_COUNT', 15);
const TIMEOUT_MS = intEnv('ANALYSIS_TIMEOUT_MS', 6 * 60 * 1000);
// 앞 분석의 늦은 처리(벡터 적재 등)가 다음 분석과 겹치지 않게 분석 사이에 이 시간(초)만큼 기다린다
const PAUSE_S = intEnv('PAUSE_S', 10);

export const options = {
    setupTimeout: '2m',
    scenarios: {
        sample: {
            executor: 'per-vu-iterations',
            vus: 1,
            iterations: ANALYSIS_COUNT,
            maxDuration: `${ANALYSIS_COUNT * 8}m`,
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
    const index = exec.scenario.iterationInTest;
    const store = data.stores[index];
    // 실제 서비스처럼 응답의 pollingTime 간격으로 폴링한다
    const outcome = runAnalysis(store.storeId, store.token, { timeoutMs: TIMEOUT_MS });
    console.log(
        `[${index + 1}/${ANALYSIS_COUNT}] ${store.email} requestId=${outcome.requestId} status=${outcome.status} polls=${outcome.polls} e2e=${outcome.e2eMs}ms`,
    );
    check(outcome, { 'analysis COMPLETED': (o) => o.status === 'COMPLETED' });
    if (index + 1 < ANALYSIS_COUNT) {
        sleep(PAUSE_S);
    }
}

export function teardown() {
    console.log('단계별 소요 시간: lt stage-durations / 완료 감지 지연: lt detect-delay');
}
