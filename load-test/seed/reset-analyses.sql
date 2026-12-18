-- 시드 매장의 분석을 모두 지운다. 측정을 다시 돌리기 전에 쓴다.
-- 멈춘 분석(REQUEST 등 진행 중)이 남아 있으면 retry=true로 다시 요청해도 ANALYSIS_ALREADY_IN_PROGRESS로 거절되기 때문이다.
-- 분석 요청·SWOT·실행 전략 등은 외래 키의 ON DELETE CASCADE로 함께 지워진다(AnalysisRepository.deleteByIdBulk와 같은 방식).
-- run.ps1(lt reset-analyses)이 앞에 SET @prefix = '<ACCOUNT_PREFIX>'; 를 붙여 실행한다.
SET @prefix = COALESCE(@prefix, 'loadtest');

DELETE a
FROM analysis a
         JOIN store s ON s.id = a.store_id
         JOIN member m ON m.id = s.member_id
WHERE m.email LIKE CONCAT(@prefix, '%@bizscan.test');

SELECT COUNT(*) AS remaining_seed_analyses
FROM analysis a
         JOIN store s ON s.id = a.store_id
         JOIN member m ON m.id = s.member_id
WHERE m.email LIKE CONCAT(@prefix, '%@bizscan.test');
