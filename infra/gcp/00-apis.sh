#!/usr/bin/env bash
# 10·20·40 스크립트가 쓰는 API를 켜요. IAP API는 30-iap-oslogin-firewall.sh grant에서 켜요.
#
# 바꾸는 것: 아래 API 사용 설정. 리소스를 만들거나 역할을 주지 않아요.
#   artifactregistry  이미지 저장소 (10)
#   iam               서비스 계정, 커스텀 역할, Workload Identity 풀 (20, 30)
#   iamcredentials    Actions가 서비스 계정의 단기 토큰을 받을 때 (20)
#   sts               GitHub OIDC 토큰을 Google 토큰으로 바꿀 때 (20)
#   cloudresourcemanager  프로젝트 IAM 정책을 읽고 쓸 때 (30)
#   storage           백업 버킷 (40). 이미 켜져 있어요
#
# 이미 켜진 API는 건너뛰어요. 다시 실행해도 결과가 같아요.
#
# 되돌리기 (그 API를 쓰는 리소스를 먼저 지운 뒤에):
#   gcloud services disable <API> --project kkulevel
set -euo pipefail
source "$(dirname "$0")/env.sh"

APIS=(
  artifactregistry.googleapis.com
  iam.googleapis.com
  iamcredentials.googleapis.com
  sts.googleapis.com
  cloudresourcemanager.googleapis.com
  storage.googleapis.com
)

enabled=$(gcloud services list --enabled --project "$PROJECT" --format='value(config.name)')

for api in "${APIS[@]}"; do
  if grep -qx "$api" <<<"$enabled"; then
    log "$api: 이미 켜져 있어요"
  else
    log "$api: 켜요"
    gcloud services enable "$api" --project "$PROJECT"
  fi
done
