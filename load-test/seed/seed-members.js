// 시드 회원 <ACCOUNT_PREFIX>0001 ~ <ACCOUNT_PREFIX>NNNN(@bizscan.test)을 비밀번호 SEED_PASSWORD로 만든다.
// 회원가입 API를 호출한다(비밀번호 해시는 Spring이 만든다). 이미 있는 계정은 건너뛴다.
// 매장은 seed-stores.sql로 넣는다(매장 생성 API는 Kakao 지오코딩을 호출한다).
import { register } from '../lib/api.js';
import { account, seedPassword } from '../lib/auth.js';
import { ACCOUNT_COUNT } from '../lib/config.js';

export const options = {
    scenarios: { seed: { executor: 'per-vu-iterations', vus: 1, iterations: 1, maxDuration: '5m' } },
};

export default function () {
    const password = seedPassword();
    let created = 0;
    let existed = 0;
    let failed = 0;
    for (let i = 1; i <= ACCOUNT_COUNT; i++) {
        const { email, nickname } = account(i);
        const res = register(email, nickname, password);
        if (res.status === 200) {
            created++;
        } else if (res.status === 409 || /ALREADY|DUPLICAT/i.test(res.body || '')) {
            existed++;
        } else {
            failed++;
            console.error(`회원가입 실패 ${email}: ${res.status} ${res.body}`);
        }
    }
    console.log(`시드 회원 ${ACCOUNT_COUNT}명: 생성 ${created}, 이미 있음 ${existed}, 실패 ${failed}`);
    if (failed > 0) {
        throw new Error('회원가입 실패가 있다. Spring 로그를 확인한다');
    }
}
