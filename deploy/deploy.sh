#!/usr/bin/env bash
# Deploy lên một VPS Linux (Ubuntu 22.04/24.04) qua SSH. Chạy từ Git Bash ở gốc repo:
#   deploy/deploy.sh ubuntu@1.2.3.4            # lần đầu: cài Docker, chép code, build, chạy
#   SSH_KEY=~/.ssh/oracle.key deploy/deploy.sh ubuntu@1.2.3.4
# Cần file deploy/.env.prod (chép từ deploy/.env.prod.example, KHÔNG commit).
set -euo pipefail
TARGET="${1:?Cần user@host}"
SSH_OPTS=(-o StrictHostKeyChecking=accept-new ${SSH_KEY:+-i "$SSH_KEY"})
APP_DIR="${APP_DIR:-ontap}"
[ -f deploy/.env.prod ] || { echo "Thiếu deploy/.env.prod (chép từ deploy/.env.prod.example)"; exit 1; }

echo "== Đóng gói mã nguồn (không gồm sách, node_modules, build, .env) =="
TAR=$(mktemp -t ontap-XXXX.tgz)
tar --exclude='./frontend/node_modules' --exclude='./frontend/.next' --exclude='./backend/target' \
    --exclude='./docs/demo' --exclude='./_to_delete' --exclude='./.env' --exclude='./deploy/.env.prod' \
    --exclude='./frontend/test-results' --exclude='./frontend/playwright-report' --exclude='./backups' \
    -czf "$TAR" .
ls -lh "$TAR"

echo "== Chép lên $TARGET =="
ssh "${SSH_OPTS[@]}" "$TARGET" "mkdir -p ~/$APP_DIR"
scp "${SSH_OPTS[@]}" "$TAR" "$TARGET:~/$APP_DIR/src.tgz"
scp "${SSH_OPTS[@]}" deploy/.env.prod "$TARGET:~/$APP_DIR/.env.upload"

echo "== Cài Docker (nếu chưa có), build và chạy =="
ssh "${SSH_OPTS[@]}" "$TARGET" bash -s -- "$APP_DIR" <<'REMOTE'
set -euo pipefail
APP_DIR="$1"; cd ~/"$APP_DIR"
if ! command -v docker >/dev/null; then
  curl -fsSL https://get.docker.com | sudo sh
  sudo usermod -aG docker "$USER"
fi
# máy nhỏ: thêm swap 2 GB để build Maven/Next không hết RAM
if ! sudo swapon --show | grep -q swapfile; then
  sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
  echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
fi
tar -xzf src.tgz && rm src.tgz
mv .env.upload .env && chmod 600 .env
sudo docker compose -f docker-compose.yml -f deploy/docker-compose.prod.yml up -d --build
for i in $(seq 1 60); do sudo docker compose exec -T backend bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /health HTTP/1.0\r\n\r\n" >&3 && grep -q UP <&3' && break; sleep 5; done
sudo docker compose -f docker-compose.yml -f deploy/docker-compose.prod.yml ps
REMOTE
rm -f "$TAR"
echo "== Xong. Mở https://\$SITE_ADDRESS (xem deploy/.env.prod) =="
