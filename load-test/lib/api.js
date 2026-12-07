// bizscan API 호출 도우미.
// 요청마다 tags.name을 붙여 URL(requestId 등)별로 지표가 쪼개지지 않게 한다.
import http from 'k6/http';
import { check } from 'k6';

import { BASE_URL } from './config.js';

const JSON_HEADERS = { 'Content-Type': 'application/json' };

function params(name, token) {
    const headers = { ...JSON_HEADERS };
    if (token) {
        headers.Authorization = `Bearer ${token}`;
    }
    return { headers, tags: { name } };
}

export function get(path, name, token) {
    return http.get(`${BASE_URL}${path}`, params(name, token));
}

export function post(path, body, name, token) {
    return http.post(`${BASE_URL}${path}`, JSON.stringify(body), params(name, token));
}

/** 공통 응답(ApiResponse)의 result. 본문이 JSON이 아니면 null */
export function result(res) {
    try {
        return res.json('result');
    } catch (e) {
        return null;
    }
}

/** 공통 응답(ApiResponse)의 code. 본문이 JSON이 아니면 null */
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

// ── 분석 ──

/** 분석 요청. retry=true면 기존 분석(완료·실패)을 지우고 다시 한다 */
export function requestAnalysis(storeId, retry, token) {
    return post('/api/analysis', { storeId, retry }, 'analysis_request', token);
}

/** 분석 상태 조회(폴링). 로그인은 필요하지만 소유자 검사는 없다 */
export function getAnalysisStatus(requestId, token) {
    return get(`/api/analysis/${requestId}/status`, 'analysis_status', token);
}

export const TERMINAL_STATUSES = ['COMPLETED', 'FAILED'];
