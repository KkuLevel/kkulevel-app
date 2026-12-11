# shellcheck shell=bash disable=SC2034
# infra/gcp/*.sh가 같이 쓰는 값과 함수예요. 각 스크립트가 맨 처음에 source 해요. 직접 실행하지 않아요.
# 값은 2026-12-10에 읽기 전용 조회(describe, list, get-iam-policy)로 확인했어요.

# 로컬 gcloud 설정에 서비스 계정 가장(impersonation)이 켜져 있어도 이 스크립트는 내 계정으로 실행해요.
# 로컬 설정 파일은 바꾸지 않고, 이 프로세스에서만 꺼요.
export CLOUDSDK_AUTH_IMPERSONATE_SERVICE_ACCOUNT=

PROJECT=kkulevel
REGION=us-central1
ZONE=us-central1-f

# VM (docs/infra-info.md). 네트워크 태그는 http-server, https-server뿐이라 22번 규칙은 서비스 계정으로 대상을 좁혀요
VM=kku-level
NETWORK=default
VM_SA="kkulevel-vm@${PROJECT}.iam.gserviceaccount.com"

# Artifact Registry (10)
AR_REPO=kkulevel
AR_HOST="${REGION}-docker.pkg.dev"
IMAGE="${AR_HOST}/${PROJECT}/${AR_REPO}/app"

# GitHub 저장소. id는 저장소 이름을 바꾸거나 같은 이름으로 다시 만들어도 바뀌지 않아요
#   gh api repos/KkuLevel/kkulevel-app --jq .id,.owner.id
GITHUB_REPO=KkuLevel/kkulevel-app
GITHUB_REPO_ID=1452333824
GITHUB_OWNER_ID=354783737
DEPLOY_REF=refs/heads/dev

# Workload Identity Federation (20). Actions가 키 없이 이 서비스 계정으로 GCP를 불러요
WIF_POOL=github
WIF_PROVIDER=kkulevel-app
DEPLOY_SA_NAME=github-deploy
DEPLOY_SA="${DEPLOY_SA_NAME}@${PROJECT}.iam.gserviceaccount.com"

# IAP·OS Login·방화벽 (30). IAP TCP 전달이 VM에 붙을 때 쓰는 출발지 대역이에요
IAP_RANGE=35.235.240.0/20
IAP_SSH_RULE=allow-ssh-from-iap
OLD_SSH_RULE=default-allow-ssh
SSH_VIEWER_ROLE=sshProjectViewer

# DB 백업 버킷 (40)
BACKUP_BUCKET="${PROJECT}-db-backups"
BACKUP_RETENTION_DAYS=30

log() { printf '==> %s\n' "$*"; }

# 방금 만든 서비스 계정은 몇 초 동안 IAM에서 보이지 않을 수 있어서, 역할 주기는 몇 번 다시 해 봐요
retry() {
  local i
  for i in 1 2 3 4 5; do
    if "$@"; then return 0; fi
    [[ $i -lt 5 ]] && { log "실패해서 10초 뒤에 다시 해요 ($i/5)"; sleep 10; }
  done
  return 1
}

project_number() {
  gcloud projects describe "$PROJECT" --quiet --project "$PROJECT" --format='value(projectNumber)'
}
