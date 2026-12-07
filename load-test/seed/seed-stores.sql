-- 시드 매장: 시드 회원(@prefix로 시작하는 @bizscan.test 이메일) 중 매장이 없는 회원마다 매장 1개를 넣는다.
-- 매장 생성 API는 Kakao 지오코딩을 호출하므로 SQL로 넣는다. 여러 번 실행해도 된다.
-- run.ps1(lt seed-stores)이 앞에 SET @prefix = '<ACCOUNT_PREFIX>'; 를 붙여 실행한다. 직접 실행할 때는 아래 기본값을 쓴다.
SET @prefix = COALESCE(@prefix, 'loadtest');

INSERT INTO store (member_id, name, address, lat, lon, category, category_detail, signature,
                   price, target, pain_point, created_at, updated_at)
SELECT m.id,
       CONCAT('loadtest store ', m.nickname),
       CONCAT('Seoul Seongdong-gu Seongsu-dong loadtest-ro ', m.id),
       37.5445000,
       127.0560000,
       'CAFE_BAKERY',
       'GENERAL_CAFE',
       'americano',
       'UNDER_10000',
       'TWENTIES',
       'CUSTOMER_ACQUISITION',
       NOW(6),
       NOW(6)
FROM member m
         LEFT JOIN store s ON s.member_id = m.id
WHERE m.email LIKE CONCAT(@prefix, '%@bizscan.test')
  AND s.id IS NULL;

SELECT COUNT(*) AS seed_members, COUNT(s.id) AS seed_stores
FROM member m
         LEFT JOIN store s ON s.member_id = m.id
WHERE m.email LIKE CONCAT(@prefix, '%@bizscan.test');
