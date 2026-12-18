// 분석 한 건을 요청하고 종료 상태(COMPLETED/FAILED)가 될 때까지 폴링한다. 모든 측정 시나리오가 이 함수를 사용한다.
import { check, sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';

import { code, getAnalysisStatus, requestAnalysis, result, TERMINAL_STATUSES } from './api.js';

export const pollsPerAnalysis = new Trend('polls_per_analysis');
export const analysisE2eMs = new Trend('analysis_e2e_ms', true);
export const analysisCompleted = new Counter('analysis_completed');
export const analysisFailed = new Counter('analysis_failed');
export const analysisTimedOut = new Counter('analysis_timed_out');
export const analysisRejected = new Counter('analysis_rejected');

/**
 * 분석을 요청하고 끝날 때까지 폴링한다.
 *
 * @param storeId 분석할 매장
 * @param token 매장 주인의 액세스 토큰
 * @param opts.timeoutMs 이 시간이 지나도 끝나지 않으면 timeout으로 끝낸다
 * @param opts.pollMs 주면 이 간격(ms)으로, 주지 않으면 응답의 pollingTime으로 기다린다
 * @param opts.requestTimeout 분석 요청의 응답을 이만큼 기다린다(k6 형식, 예: '120s'). 주지 않으면 k6 기본값(60s)을 사용한다
 * @returns {{requestId, status, polls, e2eMs}} 요청이 거절되면 status가 'REJECTED'다
 */
export function runAnalysis(storeId, token, opts = {}) {
    const timeoutMs = opts.timeoutMs || 6 * 60 * 1000;
    const started = Date.now();

    const res = requestAnalysis(storeId, true, token, opts.requestTimeout);
    const body = result(res);
    const accepted = check(res, {
        'analysis_request 2xx': (r) => r.status >= 200 && r.status < 300,
        'analysis_request requestId': () => !!(body && body.requestId),
    });
    if (!accepted) {
        analysisRejected.add(1);
        console.warn(`분석 요청 실패 storeId=${storeId} status=${res.status} code=${code(res)}`);
        return { requestId: null, status: 'REJECTED', polls: 0, e2eMs: Date.now() - started };
    }
    const requestId = body.requestId;

    let polls = 0;
    let status = null;
    while (Date.now() - started < timeoutMs) {
        const statusRes = getAnalysisStatus(requestId, token);
        polls++;
        const statusBody = result(statusRes);
        check(statusRes, { 'analysis_status 2xx': (r) => r.status >= 200 && r.status < 300 });
        if (!statusBody) {
            sleep(1);
            continue;
        }
        status = statusBody.status;
        if (TERMINAL_STATUSES.includes(status)) {
            break;
        }
        const waitMs = opts.pollMs || statusBody.pollingTime || 1000;
        sleep(waitMs / 1000);
    }

    const e2eMs = Date.now() - started;
    pollsPerAnalysis.add(polls);
    analysisE2eMs.add(e2eMs);
    if (status === 'COMPLETED') {
        analysisCompleted.add(1);
    } else if (status === 'FAILED') {
        analysisFailed.add(1);
    } else {
        analysisTimedOut.add(1);
        status = 'TIMEOUT';
    }
    return { requestId, status, polls, e2eMs };
}
