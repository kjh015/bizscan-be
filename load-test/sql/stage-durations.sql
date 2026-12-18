-- 시드 매장 분석의 상태 이력으로 단계별 소요 시간(다음 상태 시각 - 이 상태 시각)을 계산한다.
-- 시각은 모두 백엔드 서버가 저장한 값이라 k6와 서버 사이의 시계 차이가 섞이지 않는다.
-- 분위수는 정렬한 값에서 CEIL(p * n)번째 값을 선택한다(nearest-rank). 건수가 적으면 p90은 최댓값에 가깝다.
-- 분석은 매장당 하나만 남으므로(retry=true면 이전 분석과 이력을 지운다) 결과는 매장마다 마지막 분석이다.
-- run.ps1(lt stage-durations)이 앞에 SET @prefix = '<ACCOUNT_PREFIX>'; 를 추가해 실행한다.
SET @prefix = COALESCE(@prefix, 'loadtest');

DROP TEMPORARY TABLE IF EXISTS stage_durations;
CREATE TEMPORARY TABLE stage_durations AS
WITH seed_history AS (SELECT h.analysis_request_id,
                             h.status,
                             h.occurred_at,
                             LEAD(h.status) OVER w      AS next_status,
                             LEAD(h.occurred_at) OVER w AS next_at
                      FROM analysis_status_history h
                               JOIN analysis_request r ON r.id = h.analysis_request_id
                               JOIN analysis a ON a.id = r.analysis_id
                               JOIN store s ON s.id = a.store_id
                               JOIN member m ON m.id = s.member_id
                      WHERE m.email LIKE CONCAT(@prefix, '%@bizscan.test')
                      WINDOW w AS (PARTITION BY h.analysis_request_id ORDER BY h.occurred_at, h.id))
SELECT analysis_request_id,
       status                                                   AS from_status,
       next_status                                              AS to_status,
       TIMESTAMPDIFF(MICROSECOND, occurred_at, next_at) / 1000 AS ms
FROM seed_history
WHERE next_at IS NOT NULL;

-- 상태 전이마다 건수·평균·p50·p90·최대(ms)를 출력한다. 단계를 건너뛰거나 FAILED로 간 전이는 따로 한 줄씩 출력한다
SELECT from_status,
       to_status,
       MAX(n)                                          AS count,
       ROUND(AVG(ms))                                  AS avg_ms,
       ROUND(MAX(CASE WHEN rn = CEIL(0.5 * n) THEN ms END)) AS p50_ms,
       ROUND(MAX(CASE WHEN rn = CEIL(0.9 * n) THEN ms END)) AS p90_ms,
       ROUND(MAX(ms))                                  AS max_ms
FROM (SELECT from_status,
             to_status,
             ms,
             ROW_NUMBER() OVER (PARTITION BY from_status, to_status ORDER BY ms) AS rn,
             COUNT(*) OVER (PARTITION BY from_status, to_status)                AS n
      FROM stage_durations) ranked
GROUP BY from_status, to_status
ORDER BY FIELD(from_status, 'REQUEST', 'SWOT_PROCESSING', 'ACTION_PLAN_PROCESSING', 'ACTION_DETAIL_PROCESSING'),
         FIELD(to_status, 'SWOT_PROCESSING', 'ACTION_PLAN_PROCESSING', 'ACTION_DETAIL_PROCESSING', 'COMPLETED', 'FAILED');

-- COMPLETED까지 간 분석의 전체 소요 시간(REQUEST 이력 ~ COMPLETED 이력)을 같은 통계로 출력한다
SELECT 'REQUEST'                                       AS from_status,
       'COMPLETED'                                     AS to_status,
       MAX(n)                                          AS count,
       ROUND(AVG(ms))                                  AS avg_ms,
       ROUND(MAX(CASE WHEN rn = CEIL(0.5 * n) THEN ms END)) AS p50_ms,
       ROUND(MAX(CASE WHEN rn = CEIL(0.9 * n) THEN ms END)) AS p90_ms,
       ROUND(MAX(ms))                                  AS max_ms
FROM (SELECT ms,
             ROW_NUMBER() OVER (ORDER BY ms) AS rn,
             COUNT(*) OVER ()                AS n
      FROM (SELECT analysis_request_id, SUM(ms) AS ms
            FROM stage_durations
            GROUP BY analysis_request_id
            HAVING SUM(to_status = 'COMPLETED') = 1) total) ranked;

-- 가장 최근에 COMPLETED가 된 분석 1건의 이력을 이전 상태부터의 경과 시간과 함께 출력한다
SELECT r.request_id,
       h.status,
       h.occurred_at,
       ROUND(TIMESTAMPDIFF(MICROSECOND, LAG(h.occurred_at) OVER (ORDER BY h.occurred_at, h.id), h.occurred_at) / 1000) AS since_prev_ms
FROM analysis_status_history h
         JOIN analysis_request r ON r.id = h.analysis_request_id
WHERE h.analysis_request_id = (SELECT h2.analysis_request_id
                               FROM analysis_status_history h2
                                        JOIN stage_durations d ON d.analysis_request_id = h2.analysis_request_id
                               WHERE h2.status = 'COMPLETED'
                               ORDER BY h2.occurred_at DESC
                               LIMIT 1)
ORDER BY h.occurred_at, h.id;

DROP TEMPORARY TABLE stage_durations;
