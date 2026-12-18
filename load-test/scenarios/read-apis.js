// read-apis: 로그인이 필요한 조회 API의 응답 시간을 측정한다. 영속성 컨텍스트 범위(open-in-view)처럼
// 모든 요청에 적용되는 설정을 바꾼 뒤에도 조회 API가 느려지지 않았는지 코드 전·후를 같은 조건으로 실행해 비교한다.
//
// 반복 한 번에 매장 하나를 선택해 아래 조회를 차례로 호출하고, 반복을 초당 RATE번씩 DURATION_S초 동안 시작한다.
//   내 정보, 내 매장, 매장 상세, 캐치프레이즈, SWOT 목록 → 첫 SWOT 진단, 실행 전략 목록 → 첫 전략 상세, 실행 노트 목록·상세
//
// 준비: 시드 계정·매장을 STORE_COUNT개 만들고, 매장마다 분석이 COMPLETED여야 한다(예: lt callback-overhead를 한 번 실행한 뒤).
//       이 시나리오는 조회만 하므로 데이터를 바꾸지 않는다. 전·후를 같은 데이터로 잴 수 있다
// 지표: http_req_duration{name:...}의 p50·p95, http_req_failed
import exec from 'k6/execution';
import { check } from 'k6';

import { get, result } from '../lib/api.js';
import { loginStores } from '../lib/auth.js';
import { SUMMARY_TREND_STATS, intEnv } from '../lib/config.js';

const STORE_COUNT = intEnv('STORE_COUNT', 20);
const RATE = intEnv('RATE', 10);
const DURATION_S = intEnv('DURATION_S', 60);

// 이름마다 요약에 p50·p95가 나오게 기준(threshold)을 설정한다
const NAMES = [
    'member_me',
    'my_store',
    'store_detail',
    'catchphrase',
    'swots',
    'swot_diagnosis',
    'action_plans',
    'action_plan_detail',
    'action_notes',
    'action_note_detail',
];
const thresholds = { http_req_failed: ['rate==0'] };
for (const name of NAMES) {
    thresholds[`http_req_duration{name:${name}}`] = ['max>=0'];
}

export const options = {
    setupTimeout: '5m',
    scenarios: {
        reads: {
            executor: 'constant-arrival-rate',
            rate: RATE,
            timeUnit: '1s',
            duration: `${DURATION_S}s`,
            preAllocatedVUs: 20,
            maxVUs: 100,
        },
    },
    thresholds,
    summaryTrendStats: SUMMARY_TREND_STATS,
};

export function setup() {
    return { stores: loginStores(STORE_COUNT) };
}

function ok(res, name) {
    return check(res, { [`${name} 2xx`]: (r) => r.status >= 200 && r.status < 300 });
}

export default function (data) {
    const { token, storeId } = data.stores[exec.scenario.iterationInTest % data.stores.length];

    ok(get('/api/members/me', 'member_me', token), 'member_me');
    ok(get('/api/stores/me', 'my_store', token), 'my_store');
    ok(get(`/api/stores/${storeId}`, 'store_detail', token), 'store_detail');
    ok(get(`/api/analysis/catchphrase?storeId=${storeId}`, 'catchphrase', token), 'catchphrase');

    const swots = get(`/api/analysis/swots?storeId=${storeId}`, 'swots', token);
    ok(swots, 'swots');
    const swotList = result(swots) || [];
    // 분석이 끝나지 않은 매장은 SWOT이 없다. 진단을 호출하지 못하면 실패로 집계한다
    check(swotList, { 'swots not empty': (list) => list.length > 0 });
    if (swotList.length > 0) {
        ok(get(`/api/analysis/swots/${swotList[0].swotId}/diagnosis`, 'swot_diagnosis', token), 'swot_diagnosis');
    }

    const plans = get(`/api/analysis/action-plans?storeId=${storeId}`, 'action_plans', token);
    ok(plans, 'action_plans');
    const planList = result(plans) || [];
    check(planList, { 'action_plans not empty': (list) => list.length > 0 });
    if (planList.length > 0) {
        const actionPlanId = planList[0].actionPlanId;
        ok(get(`/api/analysis/action-plans/${actionPlanId}`, 'action_plan_detail', token), 'action_plan_detail');
        ok(get(`/api/v1/action-notes/detail?actionPlanId=${actionPlanId}`, 'action_note_detail', token), 'action_note_detail');
    }

    ok(get(`/api/v1/action-notes?storeId=${storeId}&isCompleted=false`, 'action_notes', token), 'action_notes');
}
