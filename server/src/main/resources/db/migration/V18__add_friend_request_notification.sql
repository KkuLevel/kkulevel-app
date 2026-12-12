-- 친구 요청 알림 (#297, 소유: notify)
-- 누가 나에게 친구 요청을 보내면 받는 사람에게 friend_request 알림을 남기고 푸시를 보내요.
-- 친구 요청은 약속과 상관없어서 appointment_id를 비워 둬요. 약속 알림은 계속 약속 id가 있어야 해요.

ALTER TABLE notifications ALTER COLUMN appointment_id DROP NOT NULL;

-- V6이 컬럼에 건 CHECK(이름은 PostgreSQL이 붙인 notifications_type_check)를 넓혀요
ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications
    ADD CONSTRAINT notifications_type_check
        CHECK (type IN ('submitted', 'result', 'feedback_request', 'friend_request'));

ALTER TABLE notifications
    ADD CONSTRAINT ck_notifications_appointment
        CHECK ((appointment_id IS NULL) = (type = 'friend_request'));

-- 알림을 일으킨 사람(친구 요청이면 요청한 사람)이에요. 약속 알림은 비워 둬요.
-- 같은 사람이 같은 사람에게 24시간 안에 친구 요청 알림을 다시 남기지 않게 거를 때와, 요청한 사람이 탈퇴할 때 그 알림을 지울 때 써요.
-- 사용자는 탈퇴해도 행이 남아서(deleted_at) 다른 사용자 id 컬럼처럼 외래키를 걸어요 (V14).
ALTER TABLE notifications ADD COLUMN actor_user_id bigint;
ALTER TABLE notifications
    ADD CONSTRAINT fk_notifications_actor_user FOREIGN KEY (actor_user_id) REFERENCES users (id);
ALTER TABLE notifications
    ADD CONSTRAINT ck_notifications_actor
        CHECK (type <> 'friend_request' OR actor_user_id IS NOT NULL);
CREATE INDEX idx_notifications_actor_user_id
    ON notifications (actor_user_id, user_id, created_at DESC)
    WHERE actor_user_id IS NOT NULL;

-- 기존 줄도 켠 상태로 채워져요. 줄이 없는 사용자는 지금처럼 모두 켠 것으로 봐요
ALTER TABLE notification_settings ADD COLUMN friend_request boolean NOT NULL DEFAULT true;
