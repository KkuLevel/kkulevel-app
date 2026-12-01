-- users(V12)보다 먼저 만든 테이블의 사용자 id 컬럼에 외래키를 걸어요 (#124, docs/erd.md의 FK).
-- 사용자는 탈퇴해도 행을 지우지 않고 deleted_at만 채워서(#109), 외래키 때문에 탈퇴가 막히지 않아요.
-- 그래서 ON DELETE 동작은 기본값(NO ACTION)으로 두고, users를 지우는 쪽의 인덱스도 따로 만들지 않아요.

ALTER TABLE level_photos
    ADD CONSTRAINT fk_level_photos_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE device_tokens
    ADD CONSTRAINT fk_device_tokens_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE user_scales
    ADD CONSTRAINT fk_user_scales_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE notifications
    ADD CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE appointments
    ADD CONSTRAINT fk_appointments_creator FOREIGN KEY (creator_id) REFERENCES users (id);

ALTER TABLE appointment_participants
    ADD CONSTRAINT fk_appointment_participants_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE appointment_feedbacks
    ADD CONSTRAINT fk_appointment_feedbacks_user FOREIGN KEY (user_id) REFERENCES users (id);
