#!/usr/bin/env bash
# DB 백업(pg_dump)을 VM 밖에 둘 GCS 버킷을 만들어요. 00-apis.sh, 20-wif.sh 다음에 실행해요.
# VM 서비스 계정의 액세스 범위로는 GCS에 쓸 수 없어서, Actions의 스케줄 job이 VM에서 dump를 받아
# 배포 서비스 계정(github-deploy)으로 올려요.
#
# 만드는 것:
#   버킷 gs://kkulevel-db-backups (us-central1, STANDARD)
#     균일한 버킷 수준 액세스(객체별 ACL 없음), 공개 액세스 방지(enforced)
#     수명 주기: 만든 지 30일 지난 객체 삭제
# 주는 역할:
#   roles/storage.objectCreator    대상: 이 버킷 하나 (프로젝트 전체가 아님)
#                                  받는 쪽: github-deploy. 새 객체를 올리기만 해요.
#                                  읽기, 목록, 삭제는 안 되고 같은 이름의 객체를 덮어쓰지도 못해요 (덮어쓰기에는 삭제 권한이 필요해요).
#
# 버킷이 이미 있으면 만들지 않고 위 설정과 수명 주기를 다시 적용해요. 다시 실행해도 결과가 같아요.
#
# 되돌리기:
#   gcloud storage buckets remove-iam-policy-binding gs://kkulevel-db-backups \
#     --member serviceAccount:github-deploy@kkulevel.iam.gserviceaccount.com --role roles/storage.objectCreator --project kkulevel
#   수명 주기만 끄기: gcloud storage buckets update gs://kkulevel-db-backups --clear-lifecycle --project kkulevel
#   버킷 삭제(안의 dump도 모두 지워져요): gcloud storage rm --recursive gs://kkulevel-db-backups --project kkulevel
set -euo pipefail
source "$(dirname "$0")/env.sh"

BUCKET_URL="gs://${BACKUP_BUCKET}"

lifecycle=$(mktemp)
trap 'rm -f "$lifecycle"' EXIT
cat >"$lifecycle" <<JSON
{
  "rule": [
    { "action": { "type": "Delete" }, "condition": { "age": ${BACKUP_RETENTION_DAYS} } }
  ]
}
JSON

if gcloud storage buckets describe "$BUCKET_URL" --project "$PROJECT" >/dev/null 2>&1; then
  log "버킷 $BUCKET_URL: 이미 있어요. 액세스 설정과 수명 주기를 다시 적용해요"
  gcloud storage buckets update "$BUCKET_URL" --project "$PROJECT" \
    --uniform-bucket-level-access \
    --public-access-prevention \
    --lifecycle-file="$lifecycle"
else
  log "버킷 $BUCKET_URL: 만들어요"
  gcloud storage buckets create "$BUCKET_URL" --project "$PROJECT" \
    --location="$REGION" \
    --default-storage-class=STANDARD \
    --uniform-bucket-level-access \
    --public-access-prevention \
    --lifecycle-file="$lifecycle"
fi

if ! gcloud iam service-accounts describe "$DEPLOY_SA" --project "$PROJECT" >/dev/null 2>&1; then
  echo "서비스 계정 $DEPLOY_SA가 없어요. 20-wif.sh를 먼저 실행해요." >&2
  exit 1
fi
log "storage.objectCreator: $DEPLOY_SA → $BUCKET_URL"
retry gcloud storage buckets add-iam-policy-binding "$BUCKET_URL" --project "$PROJECT" \
  --member "serviceAccount:$DEPLOY_SA" \
  --role roles/storage.objectCreator >/dev/null

gcloud storage buckets describe "$BUCKET_URL" --project "$PROJECT" \
  --format='yaml(name,location,uniform_bucket_level_access,public_access_prevention,lifecycle_config)'
