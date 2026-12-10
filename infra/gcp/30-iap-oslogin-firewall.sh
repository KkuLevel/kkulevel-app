#!/usr/bin/env bash
# VM SSH를 IAP 터널과 OS Login으로 바꾸고 22번 포트를 IAP 대역에만 열어요. 20-wif.sh 다음에 실행해요.
# 단계마다 따로 실행해요. 순서: grant → enable-oslogin → (IAP로 배포가 되는지 확인) → close-ssh
#
#   ./30-iap-oslogin-firewall.sh status                     지금 상태만 보여 줘요 (읽기 전용)
#   ./30-iap-oslogin-firewall.sh grant [user:이메일 ...]     API, 방화벽 규칙, 역할
#   ./30-iap-oslogin-firewall.sh enable-oslogin             VM에 OS Login 켜기
#   ./30-iap-oslogin-firewall.sh close-ssh [--yes]          0.0.0.0/0의 22번 규칙 지우기 (--yes가 없으면 출력만)
#
# 이 설정으로 접속하는 워크플로가 지킬 것:
#   gcloud compute ssh에 --zone us-central1-f를 꼭 줘요. 없으면 존을 찾으려고 compute.zones.list 같은 권한을 더 요구해요.
#   --ssh-key-expire-after(예: 30m)를 줘요. 실행마다 새 키가 서비스 계정의 OS Login 프로필에 쌓이지 않게 해요.
#
# ── grant ───────────────────────────────────────────────────────────────
# 켜는 API: iap.googleapis.com
# 만드는 것:
#   방화벽 규칙 allow-ssh-from-iap: tcp:22, 소스 35.235.240.0/20(IAP TCP 전달 대역)만,
#     대상은 서비스 계정 kkulevel-vm을 쓰는 VM(= kku-level 하나). VM에 태그를 새로 붙이지 않으려고 서비스 계정으로 좁혔어요.
#   커스텀 역할 sshProjectViewer (프로젝트): compute.projects.get 권한 하나만
# 주는 역할 (배포 서비스 계정 github-deploy와, 인자로 받은 사람 계정 각각에):
#   sshProjectViewer                프로젝트    gcloud compute ssh가 프로젝트 메타데이터를 읽어 OS Login 여부를 봐요.
#                                               osAdminLogin에도 이 권한이 있지만 VM 단위로 주면 프로젝트에는 닿지 않아요
#   roles/compute.osAdminLogin      VM 하나     OS Login으로 접속하고 sudo를 써요. VM 정보 읽기(compute.instances.get)도 들어 있어요.
#                                               /opt/kkulevel이 deploy 소유(750)라 배포가 `sudo -u deploy`로 실행해야 해서
#                                               osLogin이 아니라 osAdminLogin이에요
#   roles/iap.tunnelResourceAccessor  프로젝트  IAP 터널을 열어요. gcloud에는 VM 단위로 줄 명령이 없어서 프로젝트에 줘요.
#                                               이 프로젝트의 VM은 kku-level 하나이고, IAP 대역에서 닿는 포트는
#                                               이 규칙의 22번과 원래 모두에게 열린 80·443뿐이에요
#   roles/iam.serviceAccountUser    서비스 계정 kkulevel-vm 하나
#                                               서비스 계정이 붙은 VM에 OS Login으로 접속하려면 그 서비스 계정에 대한 이 역할이 필요해요
# 사람 계정은 이메일을 스크립트에 적지 않고 인자로 받아요. `user:`가 없으면 붙여요. 그룹은 `group:이메일`로 줘요.
# 되돌리기:
#   gcloud compute firewall-rules delete allow-ssh-from-iap --project kkulevel
#   gcloud compute instances remove-iam-policy-binding kku-level --zone us-central1-f \
#     --member <MEMBER> --role roles/compute.osAdminLogin --project kkulevel
#   gcloud projects remove-iam-policy-binding kkulevel --member <MEMBER> --role roles/iap.tunnelResourceAccessor --condition=None
#   gcloud projects remove-iam-policy-binding kkulevel --member <MEMBER> --role projects/kkulevel/roles/sshProjectViewer --condition=None
#   gcloud iam service-accounts remove-iam-policy-binding kkulevel-vm@kkulevel.iam.gserviceaccount.com \
#     --member <MEMBER> --role roles/iam.serviceAccountUser --project kkulevel
#   gcloud iam roles delete sshProjectViewer --project kkulevel
#   (<MEMBER>는 serviceAccount:github-deploy@kkulevel.iam.gserviceaccount.com 또는 user:이메일)
#
# ── enable-oslogin ──────────────────────────────────────────────────────
# 바꾸는 것: VM 인스턴스 메타데이터 enable-oslogin=TRUE. VM을 멈추지 않아요.
# 켜면 프로젝트·VM 메타데이터 ssh-keys에 등록된 키로는 들어갈 수 없고, 콘솔 SSH 버튼과 `gcloud compute ssh`도
# OS Login 역할이 있어야 돼요. grant로 팀원 계정에 역할을 먼저 준 뒤에 실행해요.
# deploy 계정의 ~/.ssh/authorized_keys(지금 배포 키)는 메타데이터가 아니라 VM의 파일이라 계속 된다고 보지만,
# 켠 뒤 기존 배포가 되는지 한 번 확인해요.
# 되돌리기:
#   gcloud compute instances remove-metadata kku-level --zone us-central1-f --keys enable-oslogin --project kkulevel
#
# ── close-ssh ───────────────────────────────────────────────────────────
# 바꾸는 것: 방화벽 규칙 default-allow-ssh(tcp:22, 0.0.0.0/0) 삭제.
# --yes가 없으면 지울 규칙의 값과 되돌리는 명령만 출력하고 끝나요(종료 코드 0, 바꾸는 것 없음).
# 아래 중 하나라도 맞지 않으면 지우지 않고 종료 코드 1로 끝나요:
#   allow-ssh-from-iap가 켜져 있고, INGRESS, 소스 35.235.240.0/20, tcp:22, 대상 서비스 계정 kkulevel-vm이다
#   VM 메타데이터에 enable-oslogin=TRUE가 있다
#   방화벽 규칙 조회가 성공한다 (권한·네트워크 오류를 "규칙 없음"으로 보지 않아요)
# 지우면 GitHub 러너가 22번에 바로 붙을 수 없어서, 배포가 IAP 터널로 성공한 뒤에 실행해요.
# 되돌리기 (2026-12-10에 본 값):
#   gcloud compute firewall-rules create default-allow-ssh --network default --direction INGRESS --priority 65534 \
#     --action allow --rules tcp:22 --source-ranges 0.0.0.0/0 --description "Allow SSH from anywhere" --project kkulevel
set -euo pipefail
source "$(dirname "$0")/env.sh"

usage() {
  sed -n '2,9p' "$0" | sed 's/^# \{0,1\}//'
  exit 2
}

instance_metadata() {
  # $1: 키. 값이 없으면 빈 줄
  gcloud compute instances describe "$VM" --zone "$ZONE" --project "$PROJECT" \
    --flatten='metadata.items[]' --format='value(metadata.items.key,metadata.items.value)' \
    | awk -F'\t' -v key="$1" '$1 == key { print $2 }'
}

# 규칙이 있으면 0, 없으면 1. 조회 자체가 실패하면(권한, 네트워크) "없음"으로 보지 않고 스크립트를 끝내요
firewall_exists() {
  local found
  if ! found=$(gcloud compute firewall-rules list --project "$PROJECT" \
      --filter="name=$1" --format='value(name)'); then
    echo "방화벽 규칙 $1을 조회하지 못했어요. 권한과 네트워크를 확인해요." >&2
    exit 1
  fi
  [[ "$found" == "$1" ]]
}

cmd_status() {
  log "방화벽 규칙"
  gcloud compute firewall-rules list --project "$PROJECT" \
    --format='table(name,network.basename(),direction,priority,sourceRanges.list(),allowed[].map().firewall_rule().list(),targetTags.list(),targetServiceAccounts.list())'
  log "VM 메타데이터 enable-oslogin: $(instance_metadata enable-oslogin)"
  log "VM IAM 정책"
  gcloud compute instances get-iam-policy "$VM" --zone "$ZONE" --project "$PROJECT"
  log "서비스 계정 $VM_SA의 IAM 정책"
  gcloud iam service-accounts get-iam-policy "$VM_SA" --project "$PROJECT"
  log "프로젝트에서 IAP 터널, $SSH_VIEWER_ROLE 역할을 가진 계정"
  gcloud projects get-iam-policy "$PROJECT" --project "$PROJECT" \
    --flatten='bindings[].members' \
    --filter="bindings.role=roles/iap.tunnelResourceAccessor OR bindings.role=projects/${PROJECT}/roles/${SSH_VIEWER_ROLE}" \
    --format='table(bindings.role,bindings.members)'
}

ensure_viewer_role() {
  local want="compute.projects.get"
  local deleted perms
  if deleted=$(gcloud iam roles describe "$SSH_VIEWER_ROLE" --project "$PROJECT" --format='value(deleted)' 2>/dev/null); then
    if [[ "$deleted" == "True" ]]; then
      log "커스텀 역할 $SSH_VIEWER_ROLE: 지워진 상태라 되살려요"
      gcloud iam roles undelete "$SSH_VIEWER_ROLE" --project "$PROJECT" >/dev/null
    fi
    perms=$(gcloud iam roles describe "$SSH_VIEWER_ROLE" --project "$PROJECT" --format='value(includedPermissions)')
    if [[ "$perms" == "$want" ]]; then
      log "커스텀 역할 $SSH_VIEWER_ROLE: 이미 있어요"
    else
      log "커스텀 역할 $SSH_VIEWER_ROLE: 권한이 달라서 고쳐요 (지금: $perms)"
      gcloud iam roles update "$SSH_VIEWER_ROLE" --project "$PROJECT" \
        --permissions="$want" --quiet >/dev/null
    fi
  else
    log "커스텀 역할 $SSH_VIEWER_ROLE: 만들어요"
    gcloud iam roles create "$SSH_VIEWER_ROLE" --project "$PROJECT" \
      --title="SSH project metadata viewer" \
      --description="Read project metadata so gcloud compute ssh can check OS Login" \
      --permissions="$want" \
      --stage=GA >/dev/null
  fi
}

grant_member() {
  local member=$1
  log "$member"
  log "  $SSH_VIEWER_ROLE (프로젝트)"
  retry gcloud projects add-iam-policy-binding "$PROJECT" --project "$PROJECT" \
    --member "$member" --role "projects/${PROJECT}/roles/${SSH_VIEWER_ROLE}" --condition=None >/dev/null
  log "  roles/compute.osAdminLogin (VM $VM)"
  retry gcloud compute instances add-iam-policy-binding "$VM" --zone "$ZONE" --project "$PROJECT" \
    --member "$member" --role roles/compute.osAdminLogin >/dev/null
  log "  roles/iap.tunnelResourceAccessor (프로젝트)"
  retry gcloud projects add-iam-policy-binding "$PROJECT" --project "$PROJECT" \
    --member "$member" --role roles/iap.tunnelResourceAccessor --condition=None >/dev/null
  log "  roles/iam.serviceAccountUser (서비스 계정 $VM_SA)"
  retry gcloud iam service-accounts add-iam-policy-binding "$VM_SA" --project "$PROJECT" \
    --member "$member" --role roles/iam.serviceAccountUser >/dev/null
}

cmd_grant() {
  local enabled
  enabled=$(gcloud services list --enabled --project "$PROJECT" --format='value(config.name)')
  if grep -qx iap.googleapis.com <<<"$enabled"; then
    log "iap.googleapis.com: 이미 켜져 있어요"
  else
    log "iap.googleapis.com: 켜요"
    gcloud services enable iap.googleapis.com --project "$PROJECT"
  fi

  if firewall_exists "$IAP_SSH_RULE"; then
    log "방화벽 규칙 $IAP_SSH_RULE: 이미 있어요"
  else
    log "방화벽 규칙 $IAP_SSH_RULE: 만들어요 (tcp:22, $IAP_RANGE → $VM_SA)"
    gcloud compute firewall-rules create "$IAP_SSH_RULE" --project "$PROJECT" \
      --network "$NETWORK" --direction INGRESS --priority 1000 --action allow \
      --rules tcp:22 --source-ranges "$IAP_RANGE" --target-service-accounts "$VM_SA" \
      --description "SSH only through IAP TCP forwarding"
  fi
  gcloud compute firewall-rules describe "$IAP_SSH_RULE" --project "$PROJECT" \
    --format='value(sourceRanges.list(),allowed[].map().firewall_rule().list(),targetServiceAccounts.list())'

  ensure_viewer_role

  if ! gcloud iam service-accounts describe "$DEPLOY_SA" --project "$PROJECT" >/dev/null 2>&1; then
    echo "서비스 계정 $DEPLOY_SA가 없어요. 20-wif.sh를 먼저 실행해요." >&2
    exit 1
  fi
  grant_member "serviceAccount:$DEPLOY_SA"

  local m
  for m in "$@"; do
    [[ "$m" == *:* ]] || m="user:$m"
    grant_member "$m"
  done
}

cmd_enable_oslogin() {
  local current
  current=$(instance_metadata enable-oslogin)
  if [[ "$(printf '%s' "$current" | tr '[:lower:]' '[:upper:]')" == "TRUE" ]]; then
    log "VM $VM: OS Login이 이미 켜져 있어요"
    return
  fi
  log "VM $VM: OS Login을 켜요 (지금 값: ${current:-없음})"
  gcloud compute instances add-metadata "$VM" --zone "$ZONE" --project "$PROJECT" \
    --metadata enable-oslogin=TRUE
}

cmd_close_ssh() {
  local confirm=${1:-}
  if [[ -n "$confirm" && "$confirm" != "--yes" ]]; then
    usage
  fi

  # 1) IAP 규칙이 기대한 값인지
  if ! firewall_exists "$IAP_SSH_RULE"; then
    echo "$IAP_SSH_RULE 규칙이 없어요. grant를 먼저 실행해요. $OLD_SSH_RULE는 지우지 않았어요." >&2
    exit 1
  fi
  local iap_vals want_vals
  iap_vals=$(gcloud compute firewall-rules describe "$IAP_SSH_RULE" --project "$PROJECT" \
    --format='value(direction,sourceRanges.list(),allowed[].map().firewall_rule().list(),targetServiceAccounts.list(),disabled)')
  want_vals=$(printf '%s\t%s\t%s\t%s\t%s' INGRESS "$IAP_RANGE" tcp:22 "$VM_SA" False)
  if [[ "$iap_vals" != "$want_vals" ]]; then
    echo "$IAP_SSH_RULE 값이 기대와 달라요. $OLD_SSH_RULE는 지우지 않았어요." >&2
    echo "  기대(방향, 소스, 허용, 대상 서비스 계정, 꺼짐): $want_vals" >&2
    echo "  지금:                                         $iap_vals" >&2
    exit 1
  fi
  log "$IAP_SSH_RULE: $iap_vals"

  # 2) OS Login이 켜져 있는지
  local oslogin
  oslogin=$(instance_metadata enable-oslogin)
  if [[ "$(printf '%s' "$oslogin" | tr '[:lower:]' '[:upper:]')" != "TRUE" ]]; then
    echo "VM $VM의 enable-oslogin이 TRUE가 아니에요 (지금: ${oslogin:-없음}). enable-oslogin을 먼저 실행해요. $OLD_SSH_RULE는 지우지 않았어요." >&2
    exit 1
  fi
  log "VM $VM: enable-oslogin=$oslogin"

  # 3) 지울 규칙
  if ! firewall_exists "$OLD_SSH_RULE"; then
    log "방화벽 규칙 $OLD_SSH_RULE: 이미 없어요"
    return
  fi

  log "지울 규칙 $OLD_SSH_RULE의 지금 값"
  gcloud compute firewall-rules describe "$OLD_SSH_RULE" --project "$PROJECT"

  local vals description network direction priority sources rules tags
  vals=$(gcloud compute firewall-rules describe "$OLD_SSH_RULE" --project "$PROJECT" \
    --format='value(network.basename(),direction,priority,sourceRanges.list(),allowed[].map().firewall_rule().list(),targetTags.list())')
  IFS=$'\t' read -r network direction priority sources rules tags <<<"$vals"
  description=$(gcloud compute firewall-rules describe "$OLD_SSH_RULE" --project "$PROJECT" --format='value(description)')
  log "다시 만들려면:"
  printf '  gcloud compute firewall-rules create %s --network %s --direction %s --priority %s --action allow --rules %s --source-ranges %s%s --description %q --project %s\n' \
    "$OLD_SSH_RULE" "$network" "$direction" "$priority" "$rules" "$sources" \
    "${tags:+ --target-tags $tags}" "$description" "$PROJECT"

  if [[ "$confirm" != "--yes" ]]; then
    log "--yes가 없어서 지우지 않았어요. 지우려면: $0 close-ssh --yes"
    return
  fi
  log "방화벽 규칙 $OLD_SSH_RULE: 지워요"
  gcloud compute firewall-rules delete "$OLD_SSH_RULE" --project "$PROJECT" --quiet
}

[[ $# -ge 1 ]] || usage
sub=$1
shift
case "$sub" in
  status) cmd_status ;;
  grant) cmd_grant "$@" ;;
  enable-oslogin) cmd_enable_oslogin ;;
  close-ssh) cmd_close_ssh "$@" ;;
  *) usage ;;
esac
