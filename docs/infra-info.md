# 꾸레벨 인프라 정보 (GCP VM)

> 담당: 김준엽 · 최종 수정: 2026-11-17
> 비밀값(키, 비밀번호, 토큰)은 이 문서에 적지 않아요.

## 1. 현재 구성

| 항목 | 값 |
|---|---|
| GCP 프로젝트 | `kkulevel` |
| VM | `kku-level` |
| 존 / 리전 | `us-central1-f` / `us-central1` |
| 머신 타입 | `e2-medium` (2 vCPU, 4GB) — 2026-11-17 `e2-micro`에서 변경 |
| OS | Debian 13 (trixie) |
| 부팅 디스크 | `kku-level`, 30GB |
| 스왑 | 2GB (기존에 있음) |
| 외부 IP | `34.71.*.*` — 고정 IP `kkulevel-ip`로 예약됨 |
| 내부 IP | `10.128.0.2` |
| 네트워크 | `default` |
| 네트워크 태그 | `http-server`, `https-server` |
| 서비스 계정 | `kkulevel-vm@kkulevel.iam.gserviceaccount.com` (역할: `logging.logWriter`, `monitoring.metricWriter` / 범위: `logging-write`, `monitoring-write`) |
| Shielded VM | Secure Boot, vTPM, 무결성 모니터링 모두 켜짐 |
| 스냅샷 일정 | `kkulevel-daily`: 매일 18:00 UTC(03:00 KST), 7일 보관, 원본 디스크를 지우면 보관 정책대로 만료 |

### 방화벽 (VPC `default`)

| 규칙 | 허용 | 소스 | 대상 |
|---|---|---|---|
| `default-allow-http` | tcp:80 | 0.0.0.0/0 | 태그 `http-server` |
| `default-allow-https` | tcp:443 | 0.0.0.0/0 | 태그 `https-server` |
| `default-allow-ssh` | tcp:22 | 0.0.0.0/0 | 전체 |
| `default-allow-icmp` | icmp | 0.0.0.0/0 | 전체 |
| `default-allow-internal` | 전체 | 10.128.0.0/9 | 전체 |
| ~~`default-allow-rdp`~~ | ~~tcp:3389~~ | | **2026-11-17 삭제** |

- 5432(Postgres) 등 앱 내부 포트는 열지 않아요. Docker가 publish한 포트는 VM 안의 방화벽을 우회하지만, VPC 방화벽은 VM 바깥에 있어서 그대로 막혀요.

## 2. 결정 사항

| 결정 | 내용 | 이유 |
|---|---|---|
| 리전 유지 | `us-central1`을 그대로 써요 | 한국에서 지연 약 150ms라 데모에 충분. 옮기려면 VM을 다시 만들어야 해요 |
| 도메인 없음 | 앱은 공인 IP로 바로 접속해요 | 정식 출시 계획이 없고, 데모는 Flutter 앱만 보여줘요 |
| HTTP / HTTPS | **미정.** Caddyfile 작성 때 정해요. 추천은 `https://<IP>` (Let's Encrypt IP 인증서, `shortlived` 프로필, 유효기간 약 6일, Caddy 2.10 이상) | Android release 빌드는 HTTP를 막을 수 있고, iOS `Info.plist`도 원격 HTTP를 허용하지 않아요. 세션 토큰과 ID Token이 평문으로 오가는 걸 막아요 |
| 머신 업그레이드 | `e2-micro` → `e2-medium` | Spring Boot, Postgres, Caddy와 VM에서 돌리는 Gradle 빌드에 1GB는 부족해요 |
| VM 전용 서비스 계정 | 기본 Compute 계정 대신 로그·메트릭 쓰기만 되는 `kkulevel-vm` | VM이 털려도 피해가 프로젝트로 번지지 않게 |
| 비용 | GCP 무료 체험 크레딧 사용 | 프로젝트가 50일 안에 끝나서 체험 기간 안에 들어와요 |
| FastAPI 폐기 | 기존 `app` systemd 서비스를 끄고 Spring Boot 컨테이너로 바꿔요 | 팀 프레임워크를 Spring으로 통일 |

## 3. 작업 방식

- **GCP 설정**(IP, 방화벽, VM 사양, IAM): 콘솔의 **Cloud Shell**에서 `gcloud`로 실행해요.
- **VM 안 작업**: 콘솔의 **SSH**로 들어가서 실행해요.
- VM 안에서는 `gcloud auth login`을 하지 않아요. VM의 서비스 계정은 범위가 좁아서 VM 안의 `gcloud`로는 GCP 리소스를 다룰 수 없어요. 이건 의도한 거예요.

## 4. 진행 기록

### 0단계: 상태 확인 — 완료
- 머신 `e2-micro`, 외부 IP는 임시 IP, 디스크 30GB, 스왑 2GB, Docker 없음, FastAPI `app` 서비스 실행 중이었어요.

### 1단계: GCP 설정 (VM 정지 없음) — 완료

```bash
VM=kku-level; ZONE=us-central1-f; REGION=us-central1
gcloud compute addresses create kkulevel-ip --addresses=34.71.*.* --region="$REGION"
gcloud compute firewall-rules delete default-allow-rdp --quiet
DISK=$(gcloud compute instances describe "$VM" --zone "$ZONE" --format="value(disks[0].source.basename())")
gcloud compute resource-policies create snapshot-schedule kkulevel-daily --region="$REGION" --max-retention-days=7 --start-time=18:00 --daily-schedule --on-source-disk-delete=apply-retention-policy
gcloud compute disks add-resource-policies "$DISK" --zone "$ZONE" --resource-policies=kkulevel-daily
```

- 80·443은 기존 `http-server`/`https-server` 태그 규칙으로 이미 열려 있어서 새 규칙을 만들지 않았어요.
- 디스크가 이미 30GB라 확장하지 않았어요.

### 2단계: VM 사양 변경 — 완료

```bash
PROJECT=kkulevel
SA="kkulevel-vm@${PROJECT}.iam.gserviceaccount.com"
gcloud iam service-accounts create kkulevel-vm --display-name="kkulevel VM"
gcloud projects add-iam-policy-binding "$PROJECT" --member="serviceAccount:$SA" --role=roles/logging.logWriter --condition=None
gcloud projects add-iam-policy-binding "$PROJECT" --member="serviceAccount:$SA" --role=roles/monitoring.metricWriter --condition=None

gcloud compute instances stop "$VM" --zone "$ZONE"
gcloud compute instances set-machine-type "$VM" --zone "$ZONE" --machine-type=e2-medium
gcloud compute instances set-service-account "$VM" --zone "$ZONE" --service-account="$SA" --scopes=logging-write,monitoring-write
gcloud compute instances update "$VM" --zone "$ZONE" --shielded-secure-boot
gcloud compute instances start "$VM" --zone "$ZONE"
```

- 결과: `e2-medium`, `RUNNING`, 외부 IP `34.71.*.*` 유지, Secure Boot를 켠 상태로 정상 부팅됨.
- Secure Boot 때문에 부팅이 안 되면 VM을 멈추고 `--no-shielded-secure-boot`로 끄면 돼요.

### 3단계: VM 안 작업 (SSH) — 완료

| # | 작업 | 상태 |
|---|---|---|
| 3-1 | FastAPI `app` 서비스 끄기 | 완료 (재부팅 후 `inactive`) |
| 3-2 | OS 업데이트, 자동 보안 업데이트 | 완료 |
| 3-3 | Docker Engine, compose 플러그인 설치 (공식 apt 저장소) | 완료 (Docker 29.10.0, Compose v5.7.1) |
| 3-4 | Docker 로그 순환 (`/etc/docker/daemon.json`) | 완료 |
| 3-5 | 스왑 | **건너뜀** (이미 2GB) |
| 3-6 | `deploy` 사용자, `/opt/kkulevel`(750), `/opt/kkulevel/secrets`(700) | 완료. `deploy`로 `hello-world` 실행 확인 |
| 3-7 | GitHub Actions 배포 키 등록 | 완료. 키는 Mac이 아니라 **VM에서** 만들었고, 개인 키를 GitHub Secret에 넣은 뒤 VM에서 **두 키 파일 모두 삭제함** |
| 3-8 | `VM_KNOWN_HOSTS` 값 만들기 | 완료 |
| 3-9 | 확인 후 재부팅 | 완료. 재부팅 후 메모리 3.8GiB, 디스크 30GB 중 7GB 사용 |

```bash
# 3-1
sudo systemctl disable --now app

# 3-2
sudo apt-get update && sudo apt-get -y upgrade
sudo apt-get install -y unattended-upgrades
sudo dpkg-reconfigure -f noninteractive unattended-upgrades

# 3-3
sudo apt-get install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
. /etc/os-release
sudo curl -fsSL "https://download.docker.com/linux/${ID}/gpg" -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/${ID} ${UBUNTU_CODENAME:-$VERSION_CODENAME} stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt-get update
sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

# 3-4
sudo tee /etc/docker/daemon.json > /dev/null <<'EOF'
{
  "log-driver": "json-file",
  "log-opts": { "max-size": "10m", "max-file": "3" },
  "live-restore": true
}
EOF
sudo systemctl restart docker

# 3-6
sudo useradd --create-home --shell /bin/bash deploy
sudo usermod -aG docker deploy
sudo install -d -o deploy -g deploy -m 750 /opt/kkulevel
sudo install -d -o deploy -g deploy -m 700 /opt/kkulevel/secrets
```

3-7: Mac에서 배포 전용 키를 만들고, 공개 키만 VM에 등록해요.

```bash
# Mac
ssh-keygen -t ed25519 -C "kkulevel-deploy" -f ~/.ssh/kkulevel_deploy -N ""
cat ~/.ssh/kkulevel_deploy.pub
```

```bash
# VM
sudo install -d -o deploy -g deploy -m 700 /home/deploy/.ssh
echo '<공개키 한 줄>' | sudo tee /home/deploy/.ssh/authorized_keys > /dev/null
sudo chown deploy:deploy /home/deploy/.ssh/authorized_keys && sudo chmod 600 /home/deploy/.ssh/authorized_keys
```

```bash
# 3-8: VM 안에서 호스트 키를 직접 읽어요 (원격 ssh-keyscan은 중간자 공격 여지가 있어요)
EXT_IP=$(curl -s -H "Metadata-Flavor: Google" http://metadata.google.internal/computeMetadata/v1/instance/network-interfaces/0/access-configs/0/external-ip)
echo "$EXT_IP $(cut -d' ' -f1,2 /etc/ssh/ssh_host_ed25519_key.pub)"

# 3-9
docker --version && docker compose version
sudo -u deploy docker run --rm hello-world
free -h; df -h /
sudo reboot
```

- `deploy`는 `docker` 그룹이라 sudo 없이 compose를 실행할 수 있어요. `docker` 그룹은 사실상 root 권한과 같다는 점은 트레이드오프로 받아들여요.

### 4단계: GitHub Secrets — 완료

레포 → Settings → Secrets and variables → Actions

| 이름 | 값 |
|---|---|
| `VM_HOST` | 고정 IP 전체 (문서에는 `34.71.*.*`로 가림. Secret에는 실제 값) |
| `VM_USER` | `deploy` |
| `VM_SSH_KEY` | Mac의 `~/.ssh/kkulevel_deploy` 내용 (개인 키). 등록한 뒤 Mac에서 지워도 돼요 |
| `VM_KNOWN_HOSTS` | 3-8 출력 한 줄 (IP를 가리지 않고 그대로) |

## 5. 남은 일

- [x] 3단계 완료 (2026-11-17)
- [x] 4단계 완료 (2026-11-17)
- [ ] `deploy.yml`을 rsync+systemd에서 `docker compose up -d --build`로 바꾸고 `StrictHostKeyChecking=accept-new`를 `VM_KNOWN_HOSTS`로 교체 (CLAUDE.md §14-8). 그 전까지는 `server/` 변경이 main에 머지되면 배포 job이 실패해요
- [ ] `infra/docker-compose.yml`, `Caddyfile`, `server/Dockerfile` 작성 (§14-7). HTTP/HTTPS 결정 포함
- [ ] compose secrets 파일 (`/opt/kkulevel/secrets/`): DB 비밀번호, FCM 키, OAuth 설정. 컨테이너가 non-root(distroless uid 65532)로 돌아서 파일 권한을 맞춰야 해요
- [ ] 기존 배포 계정(`/home/kkulevel`)과 예전 FastAPI 코드, 예전 CI 키 정리
- [ ] 프로젝트가 끝나면 VM 삭제와 고정 IP `kkulevel-ip` 반납 (고정 IP는 쓰지 않고 잡아만 둬도 요금이 나가요)
