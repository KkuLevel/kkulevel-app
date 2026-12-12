-- 푸시 종류별 수신 설정 (12 설정, #274, 소유: notify)
-- 사용자마다 한 줄이고, 처음 바꿀 때 생겨요. 줄이 없으면 모두 켠 것으로 봐요.
-- 종류는 지금 서버가 보내는 세 가지(NotificationType)만 있어요. 종류가 늘면 새 마이그레이션으로 컬럼을 더해요.
-- 끈 종류도 notifications 기록은 남기고 푸시만 보내지 않아요.
CREATE TABLE notification_settings (
    user_id           bigint      PRIMARY KEY,
    submitted         boolean     NOT NULL DEFAULT true,
    result            boolean     NOT NULL DEFAULT true,
    feedback_request  boolean     NOT NULL DEFAULT true,
    updated_at        timestamptz NOT NULL,
    CONSTRAINT fk_notification_settings_user FOREIGN KEY (user_id) REFERENCES users (id)
);
