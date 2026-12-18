-- 시드 매장의 분석마다 콜백으로 저장된 결과 수를 세고 기대값과 다른 분석이 몇 건인지 출력한다. callback-duplicate·callback-late·callback-overhead 뒤에 쓴다.
-- 기대값은 Mock AI 픽스처 기준으로 SWOT 4, 실행 전략 3, 상세 실행 전략 9다. COMPLETED가 아닌 분석은 상세 실행 전략이 없어야 한다.
-- run.ps1(lt check-callbacks)이 앞에 SET @prefix = '<ACCOUNT_PREFIX>'; 를 붙여 실행한다.
SET @prefix = COALESCE(@prefix, 'loadtest');

DROP TEMPORARY TABLE IF EXISTS callback_counts;
CREATE TEMPORARY TABLE callback_counts AS
SELECT a.id                                                                             AS analysis_id,
       r.status                                                                         AS status,
       (SELECT COUNT(*) FROM swot sw WHERE sw.analysis_id = a.id)                       AS swots,
       (SELECT COUNT(*) FROM action_plan p WHERE p.analysis_id = a.id)                  AS plans,
       (SELECT COUNT(*)
        FROM action_detail d
                 JOIN action_plan p ON p.id = d.action_plan_id
        WHERE p.analysis_id = a.id)                                                     AS details
FROM analysis a
         JOIN analysis_request r ON r.analysis_id = a.id
         JOIN store s ON s.id = a.store_id
         JOIN member m ON m.id = s.member_id
WHERE m.email LIKE CONCAT(@prefix, '%@bizscan.test');

-- 상태별로 분석 수를 센다
SELECT status, COUNT(*) AS analyses
FROM callback_counts
GROUP BY status
ORDER BY status;

-- 기대값과 다른 분석 수와 가장 많이 저장된 값을 출력한다
SELECT COUNT(*)                                                                  AS analyses,
       SUM(swots NOT IN (0, 4))                                                  AS swot_mismatch,
       SUM(plans NOT IN (0, 3))                                                  AS plan_mismatch,
       SUM(details NOT IN (0, 9))                                                AS detail_mismatch,
       SUM(status = 'COMPLETED' AND (swots <> 4 OR plans <> 3 OR details <> 9)) AS completed_mismatch,
       SUM(status <> 'COMPLETED' AND details > 0)                                AS details_after_not_completed,
       MAX(swots)                                                                AS max_swots,
       MAX(plans)                                                                AS max_plans,
       MAX(details)                                                              AS max_details
FROM callback_counts;

DROP TEMPORARY TABLE callback_counts;
