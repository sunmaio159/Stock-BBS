#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

echo "========================================"
echo "  东方财富股吧监控看板  一键启动"
echo "========================================"
echo ""

# ---- 检查依赖 ----
check_cmd() {
	if ! command -v "$1" &>/dev/null; then
		echo "[错误] 未检测到 $1，请先安装"
		exit 1
	fi
}

check_cmd java
check_cmd mvn
check_cmd node

echo "[1/4] 依赖检查通过"
echo ""

# ---- 前端依赖 ----
if [ ! -d frontend/node_modules ]; then
	echo "[2/4] 安装前端依赖（首次运行，请耐心等待）..."
	cd frontend
	npm install
	cd ..
else
	echo "[2/4] 前端依赖已就绪，跳过"
fi
echo ""

# ---- 启动后端 ----
echo "[3/4] 启动 Spring Boot 后端 (端口 8081)..."
cd backend
mvn spring-boot:run &
BACKEND_PID=$!
cd ..

# 等待后端就绪
echo "等待后端就绪..."
for i in $(seq 1 30); do
	if curl -sf http://localhost:8081/api/posts/600519 >/dev/null 2>&1; then
		break
	fi
	sleep 2
done

echo "[4/4] 启动前端开发服务器 (端口 5173)..."
cd frontend
npm run dev &
FRONTEND_PID=$!
cd ..

echo ""
echo "========================================"
echo "  启动完成！"
echo "  前端: http://localhost:5173"
echo "  后端: http://localhost:8081"
echo "  按 Ctrl+C 关闭所有服务"
echo "========================================"
echo ""

# 打开浏览器（尽量）
if command -v xdg-open &>/dev/null; then
	xdg-open http://localhost:5173 2>/dev/null &
elif command -v open &>/dev/null; then
	open http://localhost:5173 2>/dev/null &
fi

# 等待用户中断
trap 'kill $BACKEND_PID $FRONTEND_PID 2>/dev/null; exit 0' INT TERM
wait
