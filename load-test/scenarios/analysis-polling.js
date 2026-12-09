// analysis-polling: 같은 부하에서 폴링 전략별로 상태 조회 요청 수와 완료 감지 지연을 비교한다.
// VU 하나가 사용자 하나·매장 하나를 맡는다. 분석을 요청하고 끝날 때까지 폴링한 뒤 같은 매장으로 다시 분석한다(retry=true).
//
// 폴링 전략(POLL_MODE)
//   adaptive: 응답의 pollingTime만큼 기다린다. 간격은 서버의 analysis.polling.interval-ms 설정이 정하므로,
//             비교할 간격마다 Spring을 기동 인수(--analysis.polling.interval-ms.<STATUS>=...)로 바꿔 다시 실행한다
//   fixed:    FIXED_MS(기본 1000)마다 조회한다. 서버 설정과 관계없다
//
// 두 단계로 실행한다.
//   warmup: VU마다 분석 1건을 실행한다(JVM 워밍업). 결과 비교에서 제외한다
//   main:   WARMUP_MAX 뒤에 시작해 DURATION 동안 분석을 반복한다. 시간이 끝날 때 진행 중인 분석은 GRACEFUL_STOP 안에서 끝까지 폴링한다.
//           VU가 한꺼번에 시작하면 분석 단계가 겹쳐 요청이 몰리므로, VU마다 첫 분석을 STAGGER_S초 안에서 고르게 늦춘다
//
// 준비: Mock AI 서버를 MOCK_MODE=normal, 실측 지연(기본값 STAGE_DELAYS_MS=5500,12300,64800,4300)으로 실행한다.
//       Spring은 상태 API p95를 확인하도록 --management.metrics.distribution.percentiles-histogram.http.server.requests=true로 실행한다.
//       시드 계정·매장을 VUS개 만들고 이전 분석은 lt reset-analyses로 지운다
// 지표:
//   - k6(main 단계만): polls_per_analysis, analysis_e2e_ms, http_reqs·http_req_duration{name:analysis_status}
//   - 서버: 끝날 때 출력하는 lt polling-stats(상태 API 요청 수·초당 요청 수·p95, 커넥션 풀)와 lt detect-delay(완료 감지 지연) 명령으로
//     main 단계 구간만 Prometheus에서 조회한다
import exec from 'k6/execution';
import { check, sleep } from 'k6';

import { runAnalysis } from '../lib/analysis.js';
import { loginStores } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv, strEnv } from '../lib/config.js';

const VUS = intEnv('VUS', 20);
const DURATION = strEnv('DURATION', '10m');
// warmup 분석이 모두 끝날 만큼 설정한다. 실측 지연(합계 약 87초, ±20%)이면 분석 1건이 최대 약 110초 걸린다
const WARMUP_MAX = strEnv('WARMUP_MAX', '150s');
const GRACEFUL_STOP = strEnv('GRACEFUL_STOP', '3m');
const STAGGER_S = intEnv('STAGGER_S', 90);
const TIMEOUT_MS = intEnv('ANALYSIS_TIMEOUT_MS', 6 * 60 * 1000);
const POLL_MODE = strEnv('POLL_MODE', 'adaptive');
const FIXED_MS = intEnv('FIXED_MS', 1000);
// 결과에 남길 전략 이름이다. 서버 간격은 k6가 알 수 없으므로 adaptive로 실행할 때 Spring에 지정한 간격을 적는다
const STRATEGY = strEnv('STRATEGY', POLL_MODE === 'fixed' ? `fixed-${FIXED_MS}` : 'adaptive');

if (!['adaptive', 'fixed'].includes(POLL_MODE)) {
    throw new Error(`POLL_MODE는 adaptive 또는 fixed여야 한다: ${POLL_MODE}`);
}
if (POLL_MODE === 'fixed' && FIXED_MS <= 0) {
    throw new Error(`FIXED_MS는 0보다 커야 한다: ${FIXED_MS}`);
}

export const options = {
    setupTimeout: '2m',
    teardownTimeout: '1m',
    scenarios: {
        warmup: {
            executor: 'per-vu-iterations',
            exec: 'warmup',
            vus: VUS,
            iterations: 1,
            maxDuration: WARMUP_MAX,
            // main과 겹치지 않게 WARMUP_MAX에서 바로 멈춘다. 겹치지 않아야 두 단계가 같은 VU(1~VUS번)를 사용한다
            gracefulStop: '0s',
        },
        main: {
            executor: 'constant-vus',
            exec: 'main',
            vus: VUS,
            duration: DURATION,
            startTime: WARMUP_MAX,
            gracefulStop: GRACEFUL_STOP,
        },
    },
    // main 단계의 기준(threshold)을 설정해 요약에 main 단계만의 지표가 나오게 한다
    thresholds: {
        'analysis_completed{scenario:main}': ['count>0'],
        'analysis_failed{scenario:main}': ['count==0'],
        'analysis_timed_out{scenario:main}': ['count==0'],
        'analysis_rejected{scenario:main}': ['count==0'],
        'polls_per_analysis{scenario:main}': ['max>=0'],
        'analysis_e2e_ms{scenario:main}': ['max>=0'],
        'http_reqs{scenario:main,name:analysis_status}': ['count>=0'],
        'http_req_duration{scenario:main,name:analysis_status}': ['max>=0'],
        'http_req_failed{scenario:main}': ['rate==0'],
    },
    summaryTrendStats: SUMMARY_TREND_STATS,
};

function pollOpts() {
    return {
        timeoutMs: TIMEOUT_MS,
        pollMs: POLL_MODE === 'fixed' ? FIXED_MS : undefined,
    };
}

// VU 번호로 매장을 정한다. 한 매장을 두 VU가 동시에 분석하면 ANALYSIS_ALREADY_IN_PROGRESS로 거절되므로 VU마다 다른 매장을 사용한다
function storeOfVu(data) {
    return data.stores[(exec.vu.idInTest - 1) % data.stores.length];
}

function analyze(store) {
    const outcome = runAnalysis(store.storeId, store.token, pollOpts());
    if (outcome.status !== 'COMPLETED') {
        console.log(`storeId=${store.storeId} requestId=${outcome.requestId} status=${outcome.status}`);
    }
    check(outcome, { 'analysis COMPLETED': (o) => o.status === 'COMPLETED' });
}

export function setup() {
    console.log(`전략 ${STRATEGY}: POLL_MODE=${POLL_MODE}${POLL_MODE === 'fixed' ? ` FIXED_MS=${FIXED_MS}` : ''}, VUS=${VUS}, DURATION=${DURATION}`);
    const stores = loginStores(VUS);
    // main 단계는 setup이 끝난 뒤 WARMUP_MAX가 지나면 시작한다. teardown에서 Prometheus 조회 구간을 계산할 때 사용한다
    return { stores, setupEndMs: Date.now() };
}

export function warmup(data) {
    analyze(storeOfVu(data));
}

export function main(data) {
    if (exec.vu.iterationInScenario === 0 && STAGGER_S > 0) {
        sleep(((exec.vu.idInTest - 1) / VUS) * STAGGER_S);
    }
    analyze(storeOfVu(data));
}

function parseSeconds(value) {
    const match = /^(\d+)(s|m|h)$/.exec(value);
    if (!match) {
        throw new Error(`시간은 150s, 10m처럼 숫자와 단위(s, m, h)로 지정한다: ${value}`);
    }
    return parseInt(match[1], 10) * { s: 1, m: 60, h: 3600 }[match[2]];
}

// main 단계 구간의 서버 지표를 조회하는 명령을 출력한다. Prometheus가 5초마다 수집하므로 끝 시각에 10초를 더한다
export function teardown(data) {
    const mainStartMs = data.setupEndMs + parseSeconds(WARMUP_MAX) * 1000;
    const endMs = Date.now() + 10 * 1000;
    const rangeS = Math.ceil((endMs - mainStartMs) / 1000);
    const at = Math.floor(endMs / 1000);
    const iso = (ms) => new Date(ms).toISOString();
    console.log(`전략 ${STRATEGY}: main 구간 ${iso(mainStartMs)} ~ ${iso(endMs)} (${rangeS}s)`);
    console.log(`서버 지표: lt polling-stats -Range ${rangeS}s -At ${at}`);
    console.log(`완료 감지 지연: lt detect-delay -Range ${rangeS}s -At ${at}`);
}
