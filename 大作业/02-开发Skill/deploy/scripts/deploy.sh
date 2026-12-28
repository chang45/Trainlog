#!/usr/bin/env bash
# 启动课程提交副本；默认以脚本位置定位，不依赖调用目录。
set -euo pipefail
base="$(cd "$(dirname "$0")/../../.." && pwd)"
if [[ -f "$base/03-源码/docker-compose.yml" ]]; then
  cd "$base/03-源码"
elif [[ -f "$base/../docker-compose.yml" ]]; then
  cd "$base/.."
else
  echo '未找到 Compose 文件' >&2; exit 1
fi
if ! command -v docker >/dev/null; then
  echo '请安装 Docker 与 Compose 插件' >&2; exit 1
fi
docker compose config --quiet
docker compose up -d --build
docker compose ps
echo '容器已启动或正在启动，请检查健康状态，再打开 http://localhost'
