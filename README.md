# Antigravity Android GUI Client（反重力 CLI 本地安卓图形端）

专为在安卓手机终端（Termux + `proot-distro` Ubuntu）中运行 Google Antigravity CLI (`agy`) 打造的原生 Android（Kotlin + Jetpack Compose）图形客户端，配合零依赖本地桥接服务 `agy_bridge.py` 实现全功能图形化操作。

## 视觉与交互设计
- **明暗模式即时切换**：顶栏圆形按钮一键切换浅色/深色，设置中支持跟随系统。
- **非连续曲率圆角矩形**：全局卡片、消息气泡、底栏输入框与弹窗均采用标准圆弧 `RoundedCornerShape`（G1 切线连续、直线与圆弧交界处曲率阶跃）。
- **模糊半透明圆形顶栏控件**：顶部悬浮独立圆形磨砂玻璃按钮（Android 12+ 使用硬件 `RenderEffect` 高斯模糊 + 半透明底色 + 1dp 高光细描边，底层对话滚动穿过时可见磨砂透视效果）。

## 已图形化的 Antigravity CLI (`agy`) 功能
- **流式对话与工具调用日志**：基于 `agy -p ... --output-format stream-json`，实时流式输出与中断取消。
- **执行模式切换 (`--mode`)**：`default` / `auto` / `accept-edits` / `plan`。
- **模型与推理深度 (`--model`, `--effort`)**：自动拉取 `agy models` 列表，支持 `low` / `medium` / `high` / `xhigh` / `max` 与子代理 (`--agent`) 选择。
- **工作区与文件引用 (`@path`, `--add-dir`)**：可视化浏览 Ubuntu 目录树，一键切换工作区、添加附加目录、插入 `@文件` 引用芯片。
- **斜杠命令面板 (`/`)**：内置 `/goal <objective>` 自主目标模式、`/diff` 代码变更视图、`/resume` 历史会话、`/fork`、`/rewind`、`/compact`、`/clear`、`/usage`、`/mcp`、`/statusline`、`/logout`。
- **终端直通 (`!cmd`)**：一键切换 Agent 模式与 Ubuntu 终端直通模式。
- **权限引擎与配置 (`/permissions`, `/config`)**：直接读写 `~/.gemini/antigravity-cli/settings.json`，支持 `Request Review` / `Default` / `Auto` / `Turbo` 预设、沙盒开关、`--dangerously-skip-permissions` 与 `Deny > Ask > Allow` 细粒度规则管理。

## 第一步：在安卓 Ubuntu 中启动本地桥接服务
1. 将本压缩包中的 `bridge/` 目录复制到你的 Ubuntu 环境中，执行：
   ```bash
   bash bridge/setup_ubuntu.sh
   python3 ~/agy-bridge/agy_bridge.py
   ```
   > 零第三方依赖（仅用 Python 3 标准库），默认监听 `http://127.0.0.1:18765`。
   > **提示**：启动后直接在手机浏览器打开 `http://127.0.0.1:18765` 即可立即体验内置的同款网页版，无需等待 APK 编译。
2. （可选）配置 Termux 一键唤醒：在 Termux（非 Ubuntu 内）执行：
   ```bash
   mkdir -p ~/.termux
   echo "allow-external-apps=true" >> ~/.termux/termux.properties
   ```
   并在安卓系统「设置 → 应用 → Antigravity → 权限 → 附加权限」中允许“在 Termux 环境中运行命令”。

## 第二步：编译成 APK（两种方式）

### 方式 A：GitHub Actions 云端自动编译（推荐，无需电脑装 Android Studio）
1. 在 GitHub 新建一个仓库，将解压后的整个项目文件夹上传/推送到 `main` 分支。
2. 打开仓库的 **Actions** 页面，等待 **Build Android APK** 工作流自动运行完成（约 3 分钟）。
3. 在构建结果的 **Artifacts** 中下载 `Antigravity-Android-APK`，解压即可得到 `app-debug.apk` 并直接安装到手机。

### 方式 B：本地 Android Studio / Gradle 编译
1. 用 Android Studio 打开项目根目录，等待 Gradle 同步完成。
2. 点击菜单 **Build → Build Bundle(s) / APK(s) → Build APK(s)**，或在终端运行 `gradle assembleDebug`。
3. 生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。
