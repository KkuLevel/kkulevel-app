#!/usr/bin/env bash
# 서버 이미지를 올릴 Artifact Registry Docker 저장소를 만들어요. 00-apis.sh 다음에 실행해요.
#
# 만드는 것:
#   저장소 kkulevel (Docker, us-central1). 이미지 주소: us-central1-docker.pkg.dev/kkulevel/kkulevel/app
#   정리 정책: 30일 지난 버전은 지우되, 가장 최근 10개는 날짜와 상관없이 남겨요 (이전 digest로 되돌릴 수 있게).
#     deployed 태그가 가리키는 버전(지금 VM에서 도는 이미지)도 날짜와 상관없이 남겨요. 배포가 오래 없어도
#     image-scan.yml이 매일 이 태그의 이미지를 받아 스캔해서예요. 겹치면 KEEP 규칙이 DELETE보다 우선해요.
# 주는 역할: 없음. 배포 서비스 계정의 쓰기 역할은 서비스 계정이 생긴 뒤인 20-wif.sh에서 이 저장소 단위로 줘요.
#
# 저장소가 이미 있으면 만들지 않고 정리 정책만 다시 적용해요. 다시 실행해도 결과가 같아요.
#
# 되돌리기:
#   정리 정책만 끄기: gcloud artifacts repositories delete-cleanup-policies kkulevel --location us-central1 \
#                      --policynames=delete-older-than-30d,keep-10-recent,keep-deployed --project kkulevel
#   저장소 삭제(안의 이미지도 모두 지워져요): gcloud artifacts repositories delete kkulevel --location us-central1 --project kkulevel
set -euo pipefail
source "$(dirname "$0")/env.sh"

if gcloud artifacts repositories describe "$AR_REPO" --quiet --location "$REGION" --project "$PROJECT" >/dev/null 2>&1; then
  log "저장소 $AR_REPO: 이미 있어요"
else
  log "저장소 $AR_REPO: 만들어요"
  gcloud artifacts repositories create "$AR_REPO" \
    --repository-format=docker \
    --location="$REGION" \
    --description="kkulevel server images (pushed by GitHub Actions)" \
    --project "$PROJECT"
fi

policy=$(mktemp)
trap 'rm -f "$policy"' EXIT
cat >"$policy" <<'JSON'
[
  {
    "name": "delete-older-than-30d",
    "action": { "type": "Delete" },
    "condition": { "tagState": "any", "olderThan": "30d" }
  },
  {
    "name": "keep-10-recent",
    "action": { "type": "Keep" },
    "mostRecentVersions": { "keepCount": 10 }
  },
  {
    "name": "keep-deployed",
    "action": { "type": "Keep" },
    "condition": { "tagState": "tagged", "tagPrefixes": ["deployed"] }
  }
]
JSON

log "정리 정책을 적용해요"
gcloud artifacts repositories set-cleanup-policies "$AR_REPO" \
  --location="$REGION" \
  --policy="$policy" \
  --no-dry-run \
  --project "$PROJECT"

log "이미지 주소: $IMAGE"
