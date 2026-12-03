#!/usr/bin/env bash
set -euo pipefail

TARGET_DIR="$HOME/agy-bridge"
mkdir -p "$TARGET_DIR"
cp "$(dirname "$0")/agy_bridge.py" "$TARGET_DIR/agy_bridge.py"
chmod +x "$TARGET_DIR/agy_bridge.py"

echo "[1/2] 已安装 agy_bridge.py 到 $TARGET_DIR"
if command -v agy >/dev/null 2>&1; then
  echo "[2/2] 检测到 agy: $(agy --version || true)"
else
  echo "[提示] 当前 PATH 未检测到 agy，请确认已完成 Antigravity CLI 安装。"
fi

echo ""
echo "启动桥接服务命令："
echo "  python3 $TARGET_DIR/agy_bridge.py"
echo ""
echo "若希望 Android App 一键唤醒 Termux 中的 Ubuntu 桥接服务，请在 Termux（非 Ubuntu 内）执行："
echo "  mkdir -p ~/.termux && echo 'allow-external-apps=true' >> ~/.termux/termux.properties"
echo "  然后在安卓系统设置 -> 应用 -> Antigravity -> 权限 -> 附加权限 中允许 '在 Termux 环境中运行命令'。"
