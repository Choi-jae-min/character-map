#!/usr/bin/env bash
# EC2(Ubuntu 24.04)를 처음 만들었을 때 한 번만 실행:  sudo bash setup-server.sh
set -euo pipefail
apt-get update
apt-get install -y docker.io docker-compose-v2 cron
snap install aws-cli --classic
# GitHub Actions가 SSM으로 배포 명령을 보낸다 (Ubuntu AMI엔 보통 이미 깔려 있음)
snap list amazon-ssm-agent >/dev/null 2>&1 || snap install amazon-ssm-agent --classic
usermod -aG docker ubuntu
systemctl enable --now docker cron

# 메모리 2GB 서버라 빌드·배포 순간 여유용 스왑 2GB
if ! swapon --show | grep -q /swapfile; then
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

mkdir -p /srv/character-map
chown ubuntu:ubuntu /srv/character-map

# 매일 03:30(한국 시간) DB 백업
printf 'PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/snap/bin\n30 18 * * * ubuntu /srv/character-map/backup.sh >> /srv/character-map/backup.log 2>&1\n' > /etc/cron.d/character-map-backup
echo "끝! 한 번 로그아웃했다가 다시 접속하면 sudo 없이 docker를 쓸 수 있어요."
