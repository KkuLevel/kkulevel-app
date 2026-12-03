-- 읽기 전용 DB 계정 kkulevel_readonly를 만들어요 (#159). DataGrip 같은 도구로 운영 DB를 볼 때 써요.
-- 관리자 계정(postgres)으로 kkulevel DB에서 한 번 실행해요 (infra/README.md "DB 도구로 보기"). 다시 실행해도 괜찮아요.
--
-- init/에 두지 않은 이유: init 스크립트는 빈 볼륨에서만 돌고, 그때는 앱(Flyway)이 아직 테이블을 만들기 전이라
-- 아래의 세션 테이블 REVOKE가 실패해요. 이미 있는 VM DB에도 init은 다시 돌지 않아요.
-- 세션 테이블을 다시 만드는 마이그레이션 뒤나 백업을 복원한 뒤에는 다시 실행해요. 아래 REVOKE는 그때 있던
-- 세션 테이블에만 걸려서, 새로 만든 세션 테이블은 ALTER DEFAULT PRIVILEGES 때문에 다시 읽혀요.
-- 비밀번호는 이 파일에 넣지 않고, 실행한 뒤 psql의 \password로 정해요. 그 전에는 로그인할 수 없어요.
\set ON_ERROR_STOP on

SELECT 'CREATE ROLE kkulevel_readonly LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE'
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'kkulevel_readonly') \gexec

-- 실수로라도 쓰지 못하게 세션 기본값을 읽기 전용으로 둬요. 권한도 SELECT만 줘요
ALTER ROLE kkulevel_readonly SET default_transaction_read_only = on;

GRANT CONNECT ON DATABASE kkulevel TO kkulevel_readonly;
GRANT USAGE ON SCHEMA public TO kkulevel_readonly;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO kkulevel_readonly;
-- 앞으로 마이그레이션이 만드는 테이블도 읽을 수 있게 해요 (테이블 주인은 kkulevel_app)
ALTER DEFAULT PRIVILEGES FOR ROLE kkulevel_app IN SCHEMA public GRANT SELECT ON TABLES TO kkulevel_readonly;

-- 세션 ID가 곧 앱의 access_token이라, 세션 테이블을 읽으면 다른 사용자로 로그인할 수 있어요. 읽지 못하게 해요
REVOKE SELECT ON spring_session, spring_session_attributes FROM kkulevel_readonly;
