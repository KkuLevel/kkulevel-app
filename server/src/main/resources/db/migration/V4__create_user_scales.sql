-- 내 스케일 (PLAN §6, 소유: scale). 기준 착장 평가로 학습한 y = a·x + b와 피드백 보정값이에요.
-- users 테이블이 아직 없어서 user_id에 외래키를 걸지 않아요. 기능 간 외래키 정책은 PR #22에서 묻는 중이에요.
-- V2, V3은 열려 있는 PR #22, #26이 쓰고 있어서 V4부터 써요.
CREATE TABLE user_scales (
    user_id          bigint           PRIMARY KEY,
    a                double precision NOT NULL,
    b                double precision NOT NULL,
    feedback_offset  double precision NOT NULL DEFAULT 0,
    updated_at       timestamptz      NOT NULL
);
