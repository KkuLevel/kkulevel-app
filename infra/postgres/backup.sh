#!/bin/sh
# 매일 DB를 /backups에 pg_dump(custom 형식)로 남겨요. Compose의 db-backup 서비스가 실행해요 (infra/README.md "DB 백업").
# - 컨테이너가 뜰 때 오늘 백업이 없으면 바로 하나 만들고, 그 뒤로는 매일 BACKUP_HOUR시(기본 4시, TZ 기준)가 지나면 하나 만들어요.
# - BACKUP_KEEP_DAYS일(기본 7일)이 지난 백업은 지워요.
# - 앱과 같은 kkulevel_app 계정으로 읽어요. 테이블 주인이라 전부 읽을 수 있어요. 비밀번호는 compose secret 파일에서 읽고 로그에 남기지 않아요.
# - 실행 권한에 기대지 않으려고 `sh backup.sh`로 실행해요 (init 스크립트를 .sql로 둔 것과 같은 이유).

BACKUP_DIR=/backups
BACKUP_HOUR=${BACKUP_HOUR:-4}
BACKUP_KEEP_DAYS=${BACKUP_KEEP_DAYS:-7}
RETRY_SECONDS=600

PGPASSWORD=$(cat /run/secrets/db_app_password) || exit 1
export PGPASSWORD

log() { echo "$(date '+%F %T') backup: $*"; }

backup() {
  target="$BACKUP_DIR/kkulevel-$(date +%F).dump"
  # 다 쓴 뒤에 이름을 바꿔서, 중간에 끊긴 파일이 백업처럼 남지 않게 해요
  if pg_dump --format=custom --file="$target.tmp" && mv "$target.tmp" "$target"; then
    log "saved $target ($(du -h "$target" | cut -f1))"
    find "$BACKUP_DIR" -name 'kkulevel-*.dump' -mtime +"$((BACKUP_KEEP_DAYS - 1))" -exec rm -f {} \; -exec echo "removed {}" \;
    return 0
  fi
  rm -f "$target.tmp"
  return 1
}

if ! touch "$BACKUP_DIR/.write-test" 2>/dev/null; then
  log "cannot write to $BACKUP_DIR. On the VM run: sudo install -d -o 70 -g 70 -m 700 /opt/kkulevel/backups"
fi
rm -f "$BACKUP_DIR/.write-test"

first=1
while true; do
  today_file="$BACKUP_DIR/kkulevel-$(date +%F).dump"
  hour=$(date +%H)
  if [ ! -f "$today_file" ] && { [ "$first" = 1 ] || [ "${hour#0}" -ge "$BACKUP_HOUR" ]; }; then
    if ! backup; then
      log "FAILED. retry in ${RETRY_SECONDS}s"
      sleep "$RETRY_SECONDS"
      continue
    fi
  fi
  first=0
  sleep 60
done
