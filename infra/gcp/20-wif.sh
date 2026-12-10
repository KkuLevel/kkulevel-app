#!/usr/bin/env bash
# GitHub Actions가 서비스 계정 키 없이 GCP를 부르도록 Workload Identity Federation을 만들어요.
# 00-apis.sh, 10-artifact-registry.sh 다음에 실행해요.
#
# 만드는 것:
#   Workload Identity 풀 github (global)
#   OIDC 제공자 kkulevel-app (발급자 https://token.actions.githubusercontent.com)
#     받는 토큰: 저장소 id·소유자 id·이름이 이 저장소이고, ref가 refs/heads/dev이고,
#     이벤트가 push, workflow_dispatch, schedule 중 하나인 실행만. PR, 다른 브랜치, 포크에서 온 토큰은 거절해요.
#   서비스 계정 github-deploy@kkulevel.iam.gserviceaccount.com (키는 만들지 않아요)
# 주는 역할:
#   roles/iam.workloadIdentityUser     대상: 서비스 계정 github-deploy
#                                      받는 쪽: 풀 안에서 attribute.repository_id가 이 저장소인 principalSet만 (풀 전체가 아님)
#   roles/artifactregistry.writer      대상: Artifact Registry 저장소 kkulevel 하나 (프로젝트 전체가 아님)
#                                      받는 쪽: github-deploy. push와 pull이 모두 돼요.
#                                      VM은 배포 job이 넘긴 이 계정의 1시간짜리 토큰으로 docker login 해서 받아요.
#
# 이미 있는 리소스는 만들지 않아요. 제공자 조건이 아래 값과 다르면 아래 값으로 고쳐요. 다시 실행해도 결과가 같아요.
# 끝에 저장소 변수로 넣을 두 값(제공자 이름, 서비스 계정 이메일)을 출력해요.
#
# 되돌리기 (만든 순서의 반대로):
#   gcloud artifacts repositories remove-iam-policy-binding kkulevel --location us-central1 \
#     --member serviceAccount:github-deploy@kkulevel.iam.gserviceaccount.com --role roles/artifactregistry.writer --project kkulevel
#   gcloud iam service-accounts delete github-deploy@kkulevel.iam.gserviceaccount.com --project kkulevel
#   gcloud iam workload-identity-pools providers delete kkulevel-app --workload-identity-pool github --location global --project kkulevel
#   gcloud iam workload-identity-pools delete github --location global --project kkulevel
#   풀과 제공자는 지운 뒤 30일 동안 같은 이름을 다시 쓸 수 없어요. 그 안에는 `... undelete`로 되살려요.
set -euo pipefail
source "$(dirname "$0")/env.sh"

PROJECT_NUMBER=$(project_number)
POOL_NAME="projects/${PROJECT_NUMBER}/locations/global/workloadIdentityPools/${WIF_POOL}"
PROVIDER_NAME="${POOL_NAME}/providers/${WIF_PROVIDER}"
REPO_PRINCIPALS="principalSet://iam.googleapis.com/${POOL_NAME}/attribute.repository_id/${GITHUB_REPO_ID}"

ATTRIBUTE_MAPPING="google.subject=assertion.sub,attribute.repository=assertion.repository,attribute.repository_id=assertion.repository_id,attribute.repository_owner_id=assertion.repository_owner_id,attribute.ref=assertion.ref"
ATTRIBUTE_CONDITION="assertion.repository_id == '${GITHUB_REPO_ID}' && assertion.repository_owner_id == '${GITHUB_OWNER_ID}' && assertion.repository == '${GITHUB_REPO}' && assertion.ref == '${DEPLOY_REF}' && (assertion.event_name == 'push' || assertion.event_name == 'workflow_dispatch' || assertion.event_name == 'schedule')"

# 1) 풀
pool_state=$(gcloud iam workload-identity-pools describe "$WIF_POOL" --quiet --location global \
  --project "$PROJECT" --format='value(state)' 2>/dev/null || true)
case "$pool_state" in
  ACTIVE) log "풀 $WIF_POOL: 이미 있어요" ;;
  DELETED)
    echo "풀 $WIF_POOL이 지워진 상태예요. 되살리려면: gcloud iam workload-identity-pools undelete $WIF_POOL --location global --project $PROJECT" >&2
    exit 1 ;;
  *)
    log "풀 $WIF_POOL: 만들어요"
    gcloud iam workload-identity-pools create "$WIF_POOL" --location global \
      --display-name="GitHub Actions" \
      --description="GitHub Actions OIDC for ${GITHUB_REPO}" \
      --project "$PROJECT" ;;
esac

# 2) 제공자
provider_state=$(gcloud iam workload-identity-pools providers describe "$WIF_PROVIDER" --quiet \
  --workload-identity-pool "$WIF_POOL" --location global \
  --project "$PROJECT" --format='value(state)' 2>/dev/null || true)
case "$provider_state" in
  ACTIVE)
    current=$(gcloud iam workload-identity-pools providers describe "$WIF_PROVIDER" --quiet \
      --workload-identity-pool "$WIF_POOL" --location global \
      --project "$PROJECT" --format='value(attributeCondition)')
    if [[ "$current" == "$ATTRIBUTE_CONDITION" ]]; then
      log "제공자 $WIF_PROVIDER: 이미 있고 조건이 같아요"
    else
      log "제공자 $WIF_PROVIDER: 조건이 달라서 고쳐요"
      log "  지금: $current"
      gcloud iam workload-identity-pools providers update-oidc "$WIF_PROVIDER" \
        --workload-identity-pool "$WIF_POOL" --location global \
        --attribute-mapping="$ATTRIBUTE_MAPPING" \
        --attribute-condition="$ATTRIBUTE_CONDITION" \
        --project "$PROJECT"
    fi ;;
  DELETED)
    echo "제공자 $WIF_PROVIDER가 지워진 상태예요. 되살리려면: gcloud iam workload-identity-pools providers undelete $WIF_PROVIDER --workload-identity-pool $WIF_POOL --location global --project $PROJECT" >&2
    exit 1 ;;
  *)
    log "제공자 $WIF_PROVIDER: 만들어요"
    gcloud iam workload-identity-pools providers create-oidc "$WIF_PROVIDER" \
      --workload-identity-pool "$WIF_POOL" --location global \
      --display-name="GitHub ${GITHUB_REPO} dev" \
      --issuer-uri="https://token.actions.githubusercontent.com" \
      --attribute-mapping="$ATTRIBUTE_MAPPING" \
      --attribute-condition="$ATTRIBUTE_CONDITION" \
      --project "$PROJECT" ;;
esac

# 3) 배포 서비스 계정
if gcloud iam service-accounts describe "$DEPLOY_SA" --quiet --project "$PROJECT" >/dev/null 2>&1; then
  log "서비스 계정 $DEPLOY_SA: 이미 있어요"
else
  log "서비스 계정 $DEPLOY_SA: 만들어요"
  gcloud iam service-accounts create "$DEPLOY_SA_NAME" \
    --display-name="GitHub Actions deploy (dev)" \
    --description="Used only via Workload Identity Federation from ${GITHUB_REPO} dev. No keys." \
    --project "$PROJECT"
fi

# 4) 이 저장소의 Actions만 서비스 계정을 쓸 수 있게
log "workloadIdentityUser: $REPO_PRINCIPALS → $DEPLOY_SA"
retry gcloud iam service-accounts add-iam-policy-binding "$DEPLOY_SA" \
  --role roles/iam.workloadIdentityUser \
  --member "$REPO_PRINCIPALS" \
  --project "$PROJECT" >/dev/null

# 5) Artifact Registry 저장소 하나에만 쓰기
if ! gcloud artifacts repositories describe "$AR_REPO" --quiet --location "$REGION" --project "$PROJECT" >/dev/null 2>&1; then
  echo "Artifact Registry 저장소 $AR_REPO가 없어요. 10-artifact-registry.sh를 먼저 실행해요." >&2
  exit 1
fi
log "artifactregistry.writer: $DEPLOY_SA → 저장소 $AR_REPO"
retry gcloud artifacts repositories add-iam-policy-binding "$AR_REPO" --location "$REGION" \
  --role roles/artifactregistry.writer \
  --member "serviceAccount:$DEPLOY_SA" \
  --project "$PROJECT" >/dev/null

cat <<EOF

저장소 변수로 넣을 값이에요 (이 스크립트는 넣지 않아요):
  Workload Identity 제공자: $PROVIDER_NAME
  서비스 계정:              $DEPLOY_SA
EOF
