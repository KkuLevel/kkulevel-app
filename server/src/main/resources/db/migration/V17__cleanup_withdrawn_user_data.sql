-- 이미 탈퇴한 사용자의 행을 지워요 (#296, docs/internal-api.md §9).
-- #296부터는 탈퇴할 때 friend·notify·photo가 같은 트랜잭션에서 지워요. 그 전에 탈퇴한 사용자의 행이 남아 있어서 한 번 정리해요.
-- level_photos의 저장 파일(PHOTO_DIR의 {user_id}/ 폴더)은 SQL로 지울 수 없어서 남아요. 행이 없으니 API로는 내려가지 않아요.

DELETE FROM friendships
WHERE user_id IN (SELECT id FROM users WHERE deleted_at IS NOT NULL)
   OR friend_id IN (SELECT id FROM users WHERE deleted_at IS NOT NULL);

DELETE FROM device_tokens
WHERE user_id IN (SELECT id FROM users WHERE deleted_at IS NOT NULL);

DELETE FROM notification_settings
WHERE user_id IN (SELECT id FROM users WHERE deleted_at IS NOT NULL);

DELETE FROM level_photos
WHERE user_id IN (SELECT id FROM users WHERE deleted_at IS NOT NULL);
