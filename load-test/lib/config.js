// 실행 설정을 읽는다. 대상 주소와 계정 정보는 환경 변수로만 받는다.

const LOCAL_HOSTS = ['localhost', '127.0.0.1', 'host.docker.internal'];

export function requireEnv(name) {
    const value = __ENV[name];
    if (!value) {
        throw new Error(`환경 변수 ${name}가 필요하다 (load-test/README.md 참고)`);
    }
    return value;
}

export function intEnv(name, defaultValue) {
    const value = __ENV[name];
    if (value === undefined || value === '') {
        return defaultValue;
    }
    const parsed = parseInt(value, 10);
    if (Number.isNaN(parsed)) {
        throw new Error(`환경 변수 ${name}는 정수여야 한다: ${value}`);
    }
    return parsed;
}

export function strEnv(name, defaultValue) {
    return __ENV[name] || defaultValue;
}

export const BASE_URL = requireEnv('BASE_URL').replace(/\/+$/, '');

// 측정은 로컬에서만 한다. 실수로 배포 서버에 부하를 주지 않도록 로컬이 아닌 주소는 받지 않는다
const host = BASE_URL.replace(/^https?:\/\//, '').split(/[:/]/)[0];
if (!LOCAL_HOSTS.includes(host)) {
    throw new Error(`로컬 주소가 아니다: ${BASE_URL}. BASE_URL은 ${LOCAL_HOSTS.join(', ')} 중 하나여야 한다`);
}

// 시드 계정은 <ACCOUNT_PREFIX>0001@bizscan.test ~ <ACCOUNT_PREFIX>NNNN@bizscan.test다. 비밀번호는 load-test/.env의 SEED_PASSWORD를 사용한다
export const ACCOUNT_PREFIX = strEnv('ACCOUNT_PREFIX', 'loadtest');
export const ACCOUNT_COUNT = intEnv('ACCOUNT_COUNT', 20);
export const ACCOUNT_DOMAIN = 'bizscan.test';

if (!/^[a-z0-9]{1,16}$/.test(ACCOUNT_PREFIX)) {
    throw new Error('ACCOUNT_PREFIX는 영문 소문자·숫자 16자 이하여야 한다');
}

// 요약에 출력할 통계다. 비교는 p50·p95·p99로 한다
export const SUMMARY_TREND_STATS = ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max', 'count'];
