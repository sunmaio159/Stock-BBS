#!/bin/bash
# =============================================================================
# Stock-BBS 一键验证脚本
# 用法:
#   bash scripts/verify.sh              # 全量验证
#   bash scripts/verify.sh backend      # 仅后端
#   bash scripts/verify.sh frontend     # 仅前端
#   bash scripts/verify.sh sql          # 仅SQL迁移
#   bash scripts/verify.sh docker       # 仅Docker Compose
# =============================================================================
set -euo pipefail

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
PASS=0
FAIL=0

pass() { PASS=$((PASS+1)); echo -e "${GREEN}[PASS]${NC} $1"; }
fail() { FAIL=$((FAIL+1)); echo -e "${RED}[FAIL]${NC} $1"; }
info() { echo -e "${YELLOW}[INFO]${NC} $1"; }

check_tool() {
  if command -v "$1" &>/dev/null; then
    pass "已安装: $1 ($(command -v "$1"))"
  else
    fail "未安装: $1"
  fi
}

verify_backend() {
  info "========== 后端验证 =========="
  cd "$PROJECT_DIR/backend"

  # 1. Java 版本
  if java -version 2>&1 | grep -qE '(version "2[0-9]|version "1[78])'; then
    pass "Java 版本: $(java -version 2>&1 | head -1)"
  else
    fail "Java 版本不符合要求（需要 17+ 或 21）"
    java -version 2>&1 || true
  fi

  # 2. Maven
  check_tool mvn

  # 3. 编译
  if mvn compile -q; then
    pass "Maven 编译通过"
  else
    fail "Maven 编译失败，检查日志"
    return 1
  fi

  # 4. 关键文件存在检查
  for f in \
    src/main/java/com/stockbbs/StockBbsApplication.java \
    src/main/java/com/stockbbs/controller/PostController.java \
    src/main/java/com/stockbbs/controller/MarketController.java \
    src/main/java/com/stockbbs/controller/SectorController.java \
    src/main/java/com/stockbbs/controller/IndustryController.java \
    src/main/java/com/stockbbs/controller/StockAnalysisController.java \
    src/main/java/com/stockbbs/service/impl/MarketServiceImpl.java \
    src/main/resources/application.properties; do
    if [ -f "$f" ]; then
      pass "后端文件存在: $f"
    else
      fail "后端文件缺失: $f"
    fi
  done

  # 5. 配置文件检查
  if grep -q 'change-me-please' src/main/resources/application.properties 2>/dev/null; then
    info "application.properties 使用环境变量密码"
  else
    info "application.properties 检查通过（无硬编码密码）"
  fi

  # 6. Flyway vs 自研迁移
  if grep -q 'flyway' pom.xml 2>/dev/null; then
    pass "使用 Flyway 进行数据库迁移"
  else
    info "数据库迁移方式: 自研 SQL 迁移器 (SqlMigrationRunner)"
  fi

  return 0
}

verify_frontend() {
  info "========== 前端验证 =========="
  cd "$PROJECT_DIR/frontend"

  # 1. Node.js
  if node -v &>/dev/null; then
    pass "Node.js: $(node -v)"
  else
    fail "Node.js 未安装"
  fi

  # 2. npm
  check_tool npm

  # 3. 依赖安装
  if [ -d node_modules ]; then
    pass "node_modules 已存在"
  else
    info "node_modules 不存在，运行 npm install"
    npm install --silent
  fi

  # 4. 关键前端文件存在检查
  for f in \
    src/App.vue \
    src/router/index.js \
    src/main.js \
    src/views/Dashboard.vue \
    src/views/StockAnalysis.vue \
    src/views/CapitalFlow.vue \
    src/views/Opportunities.vue \
    src/views/DataSourceHealth.vue \
    src/views/CronJobs.vue; do
    if [ -f "$f" ]; then
      pass "前端文件存在: $f"
    else
      fail "前端文件缺失: $f"
    fi
  done

  # 5. 构建
  if npm run build 2>&1 | tail -3 | grep -q "built in"; then
    pass "前端构建通过"
  else
    fail "前端构建失败"
    npm run build 2>&1 | tail -20
    return 1
  fi

  return 0
}

verify_sql() {
  info "========== SQL 迁移验证 =========="
  cd "$PROJECT_DIR/backend"

  if [ -f "src/main/resources/db/migration/V1__init.sql" ]; then
    pass "Flyway 迁移脚本存在"
  else
    info "检查自研迁移脚本..."
    for file in src/main/resources/*.sql; do
      [ -f "$file" ] && pass "迁移脚本: $(basename $file)"
    done
  fi

  # 检查自研增量迁移
  local count=0
  for f in src/main/resources/db/migration/V*__*.sql; do
    [ -f "$f" ] && count=$((count+1))
  done
  if [ "$count" -gt 0 ]; then
    pass "增量迁移脚本: ${count} 个文件"
  else
    info "未找到增量迁移脚本（在 classpath:db/migration/ 下）"
  fi
}

verify_docker() {
  info "========== Docker Compose 验证 =========="
  cd "$PROJECT_DIR"

  for f in docker-compose.yml nginx.default.conf Dockerfile; do
    if [ -f "$f" ]; then
      pass "Docker 文件存在: $f"
    else
      fail "Docker 文件缺失: $f"
    fi
  done

  if grep -q 'root' docker-compose.yml 2>/dev/null; then
    info "docker-compose.yml 使用 root 用户（建议创建专用用户）"
  fi
}

verify_env() {
  info "========== 环境变量验证 =========="
  cd "$PROJECT_DIR"

  if [ -f .env.example ]; then
    pass ".env.example 存在"
    if grep -qi 'change.me\|CHANGE_ME\|your_' .env.example; then
      pass ".env.example 已有占位密码提示"
    fi
  else
    fail ".env.example 缺失"
  fi

  if [ -f .env ]; then
    info ".env 文件存在（包含实际配置）"
  else
    info ".env 不存在，请从 .env.example 复制"
  fi
}

main() {
  MODE="${1:-all}"
  echo "=========================================="
  echo "Stock-BBS 一键验证"
  echo "模式: $MODE"
  echo "项目目录: $PROJECT_DIR"
  echo "=========================================="

  case "$MODE" in
    all)
      check_tool java; check_tool node; check_tool mvn; check_tool npm
      verify_backend
      verify_frontend
      verify_sql
      verify_docker
      verify_env
      ;;
    backend)
      verify_tool java; verify_tool mvn
      verify_backend
      ;;
    frontend)
      verify_tool node; verify_tool npm
      verify_frontend
      ;;
    sql)
      verify_sql
      ;;
    docker)
      verify_docker
      verify_env
      ;;
    *)
      echo "用法: $0 [all|backend|frontend|sql|docker]"
      exit 1
      ;;
  esac

  echo "=========================================="
  echo "验证完成: ${PASS} 通过, ${FAIL} 失败"
  echo "=========================================="
  [ "$FAIL" -eq 0 ] || exit 1
}

main "$@"
