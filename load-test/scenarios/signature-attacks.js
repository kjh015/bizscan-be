// signature-attacks: AI 서버만 호출하는 API(콜백, 요약 데이터)가 서명 없는 요청·위조·변조·재전송을 거부하는지 실제 HTTP로 확인한다.
//
// 준비: 백엔드 서버를 INTERNAL_API_SECRET을 설정해 실행한다. load-test/.env에도 같은 값으로 INTERNAL_API_SECRET을 넣는다(정상·재전송 요청을 서명하는 데 사용한다).
//       Mock AI 서버는 SIGN_SECRET을 같은 값으로 설정해 실행한다. 시드 계정·매장이 1개 이상 있어야 한다
// 흐름: 분석 1건을 요청해 requestId를 받고, 그 분석의 1차 콜백(SWOT_PROCESSING)을 경우마다 다르게 만들어 보낸다.
//       1차 콜백은 이미 지난 단계면 무시하고 200을 반환하므로, Mock AI가 보낸 콜백과 순서가 섞여도 응답 코드는 같다
// 결과: 경우마다 응답 코드와 에러 코드를 표로 출력한다. 기대와 다르면 check가 실패하고 signature_attack_unexpected가 늘어난다
import crypto from 'k6/crypto';
import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

import { code, requestAnalysis, result } from '../lib/api.js';
import { loginStores } from '../lib/auth.js';
import { BASE_URL, SUMMARY_TREND_STATS, requireEnv } from '../lib/config.js';

const SECRET = requireEnv('INTERNAL_API_SECRET');
const WRONG_SECRET = 'wrong-internal-api-secret-for-attack-scenario';
const SWOTS = '/api/analysis/callback/swots';
const FAIL = '/api/analysis/callback/fail';
const SUMMARY = '/api/swot/summary';
const EXPIRED_SECONDS = 301;

const unexpected = new Counter('signature_attack_unexpected');

export const options = {
    scenarios: {
        attacks: { executor: 'per-vu-iterations', vus: 1, iterations: 1, maxDuration: '1m' },
    },
    thresholds: {
        signature_attack_unexpected: ['count==0'],
    },
    summaryTrendStats: SUMMARY_TREND_STATS,
};

export function setup() {
    return { stores: loginStores(1) };
}

// 16바이트 난수를 소문자 16진수 32자로 만든다
function newNonce() {
    return Array.from(new Uint8Array(crypto.randomBytes(16)), (b) => b.toString(16).padStart(2, '0')).join('');
}

function sign(secret, timestamp, nonce, method, path, body) {
    const canonical = [timestamp, nonce, method, path, '', crypto.sha256(body, 'hex')].join('\n');
    return `v1=${crypto.hmac('sha256', secret, canonical, 'hex')}`;
}

function headers(timestamp, nonce, signature) {
    const h = { 'Content-Type': 'application/json' };
    if (timestamp !== null) {
        h['X-Bizscan-Timestamp'] = `${timestamp}`;
    }
    if (nonce !== null) {
        h['X-Bizscan-Nonce'] = nonce;
    }
    if (signature !== null) {
        h['X-Bizscan-Signature'] = signature;
    }
    return h;
}

function firstCallback(requestId) {
    return JSON.stringify({
        isSuccess: true,
        code: 'COMMON200_1',
        // Mock AI가 보내는 1차 콜백과 본문을 같게 구성한다. 같은 초에 같은 본문을 보내도 nonce가 달라 Mock AI의 콜백이 받아들여지는지 함께 확인한다
        message: 'Request processed successfully.',
        result: null,
        request_id: requestId,
        status: 'SWOT_PROCESSING',
    });
}

export default function (data) {
    const store = data.stores[0];
    const analysis = requestAnalysis(store.storeId, true, store.token);
    const requestId = result(analysis) && result(analysis).requestId;
    if (!requestId) {
        throw new Error(`분석 요청 실패 status=${analysis.status} code=${code(analysis)}`);
    }

    const body = firstCallback(requestId);
    const now = Math.floor(Date.now() / 1000);
    const nonce = newNonce();
    const valid = sign(SECRET, now, nonce, 'POST', SWOTS, body);

    const cases = [
        { name: '헤더 없음', path: SWOTS, body, h: headers(null, null, null), expect: [401, 'INTERNAL401_1'] },
        {
            name: 'nonce 없음',
            path: SWOTS,
            body,
            h: headers(now, null, valid),
            expect: [401, 'INTERNAL401_1'],
        },
        {
            name: '만료 (301초 전 서명)',
            path: SWOTS,
            body,
            h: headers(
                now - EXPIRED_SECONDS,
                nonce,
                sign(SECRET, now - EXPIRED_SECONDS, nonce, 'POST', SWOTS, body),
            ),
            expect: [401, 'INTERNAL401_2'],
        },
        {
            name: '본문 1바이트 변조',
            path: SWOTS,
            body: body.replace('COMMON200_1', 'COMMON200_2'),
            h: headers(now, nonce, valid),
            expect: [401, 'INTERNAL401_3'],
        },
        {
            name: '다른 경로의 서명 재사용',
            path: SWOTS,
            body,
            h: headers(now, nonce, sign(SECRET, now, nonce, 'POST', FAIL, body)),
            expect: [401, 'INTERNAL401_3'],
        },
        {
            name: '키 불일치',
            path: SWOTS,
            body,
            h: headers(now, nonce, sign(WRONG_SECRET, now, nonce, 'POST', SWOTS, body)),
            expect: [401, 'INTERNAL401_3'],
        },
        {
            name: '가로챈 요청의 nonce만 바꿈',
            path: SWOTS,
            body,
            h: headers(now, newNonce(), valid),
            expect: [401, 'INTERNAL401_3'],
        },
        { name: '정상', path: SWOTS, body, h: headers(now, nonce, valid), expect: [200, 'COMMON200_1'] },
        { name: '재전송 (정상 요청 그대로)', path: SWOTS, body, h: headers(now, nonce, valid), expect: [401, 'INTERNAL401_4'] },
    ];

    const rows = [];
    for (const c of cases) {
        const res = http.post(`${BASE_URL}${c.path}`, c.body, { headers: c.h, tags: { name: 'signature_attack' } });
        rows.push(record(c.name, `POST ${c.path}`, res, c.expect));
    }
    const summary = http.get(`${BASE_URL}${SUMMARY}?address=x&category=x&keyword=x`, {
        tags: { name: 'signature_attack' },
    });
    rows.push(record('요약 API 서명 없음', `GET ${SUMMARY}`, summary, [401, 'INTERNAL401_1']));

    console.log(
        ['', '| 경우 | 요청 | 응답 | 에러 코드 | 기대 |', '|---|---|---|---|---|', ...rows].join('\n'),
    );
}

function record(name, target, res, [status, errorCode]) {
    const actualCode = code(res);
    const ok = check(res, { [`${name}: ${status} ${errorCode}`]: (r) => r.status === status && actualCode === errorCode });
    if (!ok) {
        unexpected.add(1);
    }
    return `| ${name} | ${target} | ${res.status} | ${actualCode} | ${status} ${errorCode}${ok ? '' : ' (다름)'} |`;
}
