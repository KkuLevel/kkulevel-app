-- 테스트 DB에만 있는 Flyway 콜백이에요. 마이그레이션이 끝날 때마다 실행돼요 (application-test.yml의 spring.flyway.locations).
-- 테스트들은 users 행 없이 사용자 id 1~63을 바로 써요 (TestTokens.bearer(1), scaleService.fit(1, ...)).
-- 사용자 id 컬럼에 외래키가 있어서(V14, #124), 그 id의 사용자를 미리 만들어 둬요.
INSERT INTO users (id, login_type, provider_sub, nickname, created_at)
SELECT g, 'kakao', 'test-fixture-' || g, '테스트' || g, now()
FROM generate_series(1, 100) AS g
ON CONFLICT (id) DO NOTHING;

-- 가입 테스트가 새로 만드는 사용자는 101번부터 받게 해서, 위에서 넣은 id와 겹치지 않게 해요
SELECT setval(pg_get_serial_sequence('users', 'id'), GREATEST((SELECT max(id) FROM users), 100));
