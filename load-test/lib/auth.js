// 시드 계정으로 로그인한다. 액세스 토큰은 로그인 응답의 Authorization 헤더로 온다(TokenApiController).
// 토큰은 setup()에서 받아 VU들이 함께 사용한다. 액세스 토큰 만료 시간 안에 시나리오가 끝나도록 구성한다.
import http from 'k6/http';

import { getMyStore, result } from './api.js';

import { ACCOUNT_COUNT, ACCOUNT_DOMAIN, ACCOUNT_PREFIX, BASE_URL, requireEnv } from './config.js';

// 비밀번호는 회원가입 규칙(RegisterMemberDto)에 맞게 영문·숫자를 섞어 6~15자로 만든다
const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d)[A-Za-z\d]{6,15}$/;

export function seedPassword() {
    const password = requireEnv('SEED_PASSWORD');
    if (!PASSWORD_RULE.test(password)) {
        throw new Error('SEED_PASSWORD는 영문·숫자를 섞어 6~15자여야 한다 (특수문자 불가)');
    }
    return password;
}

/** i번째(1부터) 시드 계정을 반환한다. 닉네임과 이메일 앞부분이 같다 */
export function account(i) {
    const nickname = `${ACCOUNT_PREFIX}${String(i).padStart(4, '0')}`;
    return { nickname, email: `${nickname}@${ACCOUNT_DOMAIN}` };
}

/** 로그인해서 액세스 토큰을 반환한다. 실패하면 null */
export function login(email, password) {
    const res = http.post(`${BASE_URL}/api/tokens/login`, JSON.stringify({ email, password }), {
        headers: { 'Content-Type': 'application/json' },
        tags: { name: 'login' },
    });
    const header = res.headers.Authorization;
    if (res.status !== 200 || !header || !header.startsWith('Bearer ')) {
        return null;
    }
    return header.substring('Bearer '.length);
}

/** 시드 계정 count개로 로그인한다. 하나도 성공하지 못하면 테스트를 멈춘다 */
export function loginAccounts(count = ACCOUNT_COUNT) {
    const password = seedPassword();
    const tokens = [];
    for (let i = 1; i <= count; i++) {
        const token = login(account(i).email, password);
        if (token) {
            tokens.push(token);
        }
    }
    if (tokens.length === 0) {
        throw new Error('시드 계정 로그인이 모두 실패했다. lt seed-members, lt seed-stores를 먼저 실행한다');
    }
    if (tokens.length < count) {
        console.warn(`시드 계정 로그인 ${tokens.length}/${count}건 성공`);
    }
    return tokens;
}

/**
 * 시드 계정 1~count번으로 로그인하고 각자의 매장을 찾는다. 분석은 매장당 하나라, 동시에 여러 건을 실행하는 시나리오는 계정·매장을 하나씩 나눠 사용한다.
 * 하나라도 실패하면 측정 건수가 조용히 줄지 않게 테스트를 멈춘다.
 * @returns {{email, token, storeId}[]}
 */
export function loginStores(count) {
    const password = seedPassword();
    const stores = [];
    for (let i = 1; i <= count; i++) {
        const { email } = account(i);
        const token = login(email, password);
        if (!token) {
            throw new Error(`${email} 로그인 실패. ACCOUNT_COUNT=${count}로 lt seed-members, lt seed-stores를 먼저 실행한다`);
        }
        const store = result(getMyStore(token));
        if (!store || !store.storeId) {
            throw new Error(`${email}의 매장이 없다. lt seed-stores를 먼저 실행한다`);
        }
        stores.push({ email, token, storeId: store.storeId });
    }
    return stores;
}
