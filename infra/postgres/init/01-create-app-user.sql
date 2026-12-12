-- 빈 DB 볼륨으로 postgres가 처음 뜰 때 한 번만 실행돼요 (/docker-entrypoint-initdb.d).
-- 앱 전용 계정 kkulevel_app(superuser 아님)과 그 계정이 주인인 kkulevel DB를 만들어요.
-- 테이블은 앱이 시작할 때 이 계정으로 Flyway가 만들어요 (server/docs/database.md).
-- .sh 대신 .sql로 둬요: 파일 실행 권한(체크아웃·마운트 환경마다 다름)에 기대지 않으려고요.
\set ON_ERROR_STOP on
-- 비밀번호는 compose secret 파일에서 읽어요 (끝 줄바꿈은 psql이 떼요). 로그에 찍히지 않아요
\set app_password `cat /run/secrets/db_app_password`
CREATE ROLE kkulevel_app LOGIN PASSWORD :'app_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE DATABASE kkulevel OWNER kkulevel_app;
REVOKE ALL ON DATABASE kkulevel FROM PUBLIC;
\unset app_password
