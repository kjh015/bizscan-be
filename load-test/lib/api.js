// bizscan API를 호출하는 함수 모음이다.
// 요청마다 tags.name을 지정해 URL(requestId 등)별로 지표가 나뉘지 않게 한다.
import http from 'k6/http';
import { check } from 'k6';

import { BASE_URL } from './config.js';

const JSON_HEADERS = { 'Content-Type': 'application/json' };

function params(name, token, extra = {}) {
    const headers = { ...JSON_HEADERS };
    if (token) {
        headers.Authorization = `Bearer ${token}`;
    }
    return { headers, tags: { name }, ...extra };
}

export function get(path, name, token) {
    return http.get(`${BASE_URL}${path}`, params(name, token));
}

/** extra는 k6 요청 옵션(timeout 등)으로 그대로 전달한다 */
export function post(path, body, name, token, extra = {}) {
    return http.post(`${BASE_URL}${path}`, JSON.stringify(body), params(name, token, extra));
}

/** 공통 응답(ApiResponse)의 result를 추출한다. 본문이 JSON이 아니면 null을 반환한다 */
export function result(res) {
    try {
        return res.json('result');
    } catch (e) {
        return null;
    }
}

/** 공통 응답(ApiResponse)의 code를 추출한다. 본문이 JSON이 아니면 null을 반환한다 */
export function code(res) {
    try {
        return res.json('code');
    } catch (e) {
        return null;
    }
}

export function checkOk(res, name) {
    return check(res, { [`${name} 2xx`]: (r) => r.status >= 200 && r.status < 300 });
}

// ── 회원·매장 ──

export function register(email, nickname, password) {
    return post('/api/members/register', { email, nickname, password }, 'register');
}

export function getMyStore(token) {
    return get('/api/stores/me', 'my_store', token);
}

/** 내 정보를 조회한다. 회원·매장을 DB에서 읽으므로 분석과 무관한 API의 기준선으로 사용한다 */
export function getMe(token) {
    return get('/api/members/me', 'member_me', token);
}

// ── 분석 ──

/** 분석을 요청한다. retry=true면 기존 분석(완료·실패)을 지우고 다시 한다. timeout을 주지 않으면 k6 기본값(60s)을 사용한다 */
export function requestAnalysis(storeId, retry, token, timeout) {
    return post('/api/analysis', { storeId, retry }, 'analysis_request', token, timeout ? { timeout } : {});
}

/** 분석 상태를 조회한다(폴링). 로그인은 필요하지만 소유자는 검사하지 않는다 */
export function getAnalysisStatus(requestId, token) {
    return get(`/api/analysis/${requestId}/status`, 'analysis_status', token);
}

export const TERMINAL_STATUSES = ['COMPLETED', 'FAILED'];
