<div align="center">

![AutoTapper Banner](docs/assets/banner.svg)

<p>
  <a href="https://github.com/Kmali233/AutoTapper/releases/latest">
    <img src="https://img.shields.io/badge/Download-Latest%20APK%20(v2.9.1)-22c55e?style=for-the-badge&logo=android&logoColor=white" alt="Download Latest APK"/>
  </a>
  <a href="https://github.com/Kmali233/AutoTapper/releases">
    <img src="https://img.shields.io/badge/Releases-v1.0%20~%20v2.9.1-38bdf8?style=for-the-badge&logo=github" alt="All Releases"/>
  </a>
  <img src="https://img.shields.io/badge/Android-11%2B%20(API%2030)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 11+"/>
  <img src="https://img.shields.io/badge/Root-Not%20Required-f59e0b?style=for-the-badge" alt="No Root"/>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-a855f7?style=for-the-badge" alt="MIT License"/>
  </a>
</p>

<p>
  <b>简体中文</b> | <a href="README_EN.md">English</a> ·
  <a href="#-下载与安装-download">快速下载</a> ·
  <a href="#-实机演示-demo">实机演示</a> ·
  <a href="#-一次性校准指南">校准教程</a> ·
  <a href="CHANGELOG.md">更新日志</a>
</p>

</div>

---

**AutoTapper（自动助手）** 是一款轻量级、纯 Java 编写、零第三方依赖的 **免 Root Android 无障碍自动化工具**。内置两大运行模式：

1. **部落冲突智能自动模式（Clash of Clans Smart Bot）**：基于 Android 11+ `AccessibilityService.takeScreenshot` 实时画面识别与纯 Java 模板/OCR 引擎，自动完成 **「搜大鱼筛选 → 双指缩图 → 多指连放兵种 → 英雄二次点击开技能 → 自动回营 → 翻找城墙先金币后圣水升级」** 完整闭环，并内置 **三重防误花宝石保护**。
2. **通用脚本模式（Generic Script Mode）**：支持自定义中英文指令脚本（点击 / 长按 / 拖动 / 等待），配合悬浮窗一键「取点」，适配任意重复性触屏操作。

---

## 📦 下载与安装 (Download)

> **👇 想直接用手机安装？请前往本仓库右侧（或点击下方按钮）进入 [Releases 发布页](https://github.com/Kmali233/AutoTapper/releases) 下载最新 APK！**

| 下载入口 | 说明 |
| --- | --- |
| [**👉 最新版本直达（Latest Release · v2.9.1）**](https://github.com/Kmali233/AutoTapper/releases/latest) | **推荐下载**：在页面底部 `Assets` 中下载 **`AutoTapper-v2.9.1.apk`** |
| [**📚 全部历史版本（All Releases）**](https://github.com/Kmali233/AutoTapper/releases) | 查看 `v1.0` → `v2.9.1` 完整迭代历史与各版本更新说明（最新在最上方） |

### 系统要求与权限配置
- **系统版本**：Android 11（API 30）及以上，**无需 Root**。
- **Android 13+ 解锁受限制设置**：若开启无障碍提示「受限制的设置」，请先前往 `设置 → 应用管理 → 自动助手 → 右上角 ⋮ → 允许受限制的设置`，再返回开启无障碍服务。
- **国产手机后台保活**（小米 / OPPO / vivo / 华为 / 荣耀）：建议开启「允许自启动」、电池优化改为「无限制」，并在多任务界面「锁定」本应用。
- **版本更新不丢配置**：直接覆盖安装新版 APK（不要先卸载旧版）会自动保留已有配置；也可在主界面使用 **「导出配置备份 / 导入配置恢复」** 打包为 `.zip` 永久保存。

---

## 🎬 实机演示 (Demo)

### 完整自动化流程动图（搜大鱼 → 放兵 → 回营 → 刷城墙）
<div align="center">
  <img src="docs/assets/workflow.gif" alt="AutoTapper Complete Workflow" width="760"/>
</div>

### 核心界面与识别亮点
<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/assets/calib-ui.jpg" alt="Calibration Overlay" width="100%"/><br/>
      <b>横向悬浮控制条 + 游戏内一键校准与识别测试</b><br/>
      <sub>不遮挡游戏视野，实时显示每个图标的模板匹配分数</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/assets/loot-filter.jpg" alt="Loot OCR Filter" width="100%"/><br/>
      <b>搜大鱼 OCR 自动筛选（默认金或水 ≥ 100 万）</b><br/>
      <sub>自动锚定左上角资源图标 + 黑描边数字识别，无惧白雪背景</sub>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="2">
      <img src="docs/assets/wall-upgrade.jpg" alt="Wall Upgrade Gold then Elixir" width="72%"/><br/>
      <b>动态翻找最底端城墙 · 先金币、用完再圣水（绝不碰戒指与宝石）</b>
    </td>
  </tr>
</table>

---

## ⚙️ 自动运行流程图 (Architecture)

```mermaid
flowchart LR
    A[大厅识别] --> B[点击战斗 → 搜索对手 → 进攻!]
    B --> C{搜大鱼 OCR<br/>金或水 ≥ 100万?}
    C -- 不达标 --> D[点「下一个」跳过]
    D --> C
    C -- 达标! --> E[双指缩小 ×2<br/>三指连放兵 + 余兵补放]
    E --> F[独立英雄栏<br/>点1次放下 → 等3秒点1次开技能]
    F --> G[等待「回营」→ 循环 N 场]
    G -- 打满 N 场 --> H[打开建造 → 匀速下滑找城墙图标]
    H --> I{金币红字?}
    I -- 未变红 --> J[点金币升级]
    I -- 变红/用完 --> K{圣水红字?}
    K -- 未变红 --> L[改点圣水升级]
    K -- 也不足 --> M[关闭菜单 → 回大厅下一轮]
    J --> N[确认框双按钮校验 + 扣费校验]
    L --> N
    N -- 成功 --> H
    N -- 异常/未扣费 --> M
```

---

## ✨ 核心特性 (Features)

| 模块 | 功能亮点 |
| --- | --- |
| **🐟 搜大鱼战利品 OCR** | 自动锚定左上角金币/圣水图标，8-连通域 + 黑描边滤除白雪噪点，精准识别具体数值；默认任一项 ≥ 100 万才开打，门槛与最大跳过次数均可自定义。 |
| **🎯 战场战术板编排（自定义排兵）** | 悬浮条点击「战术」定格当前地图铺成画板：轻点=单点选兵/放英雄、按住=长按放兵、拖动=一字划铺兵，支持 `+等3秒`、`撤回`、`清空` 与余兵自动补漏，以后每局按你的排兵顺序精准回放。 |
| **🖐️ 拟人多指放兵 + 独立英雄栏** | 进场先双指捏合缩小视野 2 次；默认自动模式采用 40ms 交错三指连放 + 卡片变灰检测 + 全栏余兵二次补放；英雄独立成栏，只点 2 次（放下 + 开技能），绝不卡死错过回营。 |
| **🧱 动态翻墙 · 金水双修** | 建造列表单段平滑下滑搜索校准的城墙图标模板（不怕位置变动），优先用金币升级，金币用完自动切圣水，支持自定义单次刷墙上限。 |
| **🛡️ 三重防误花宝石护盾** | ① 升级前检测红字价格占比（`≥ 0.025` 即停）；② 确认框必须**同时识别到「确定」和「取消」**才点击，遇到宝石弹窗立刻按返回取消；③ 确认后比对资源数字像素变化，未扣费即停。 |
| **💾 一键 ZIP 配置备份** | 通过 Android SAF 导出/导入 `AutoTapper-backup.zip`（含全部参数、脚本、校准坐标与模板 PNG），换机或卸载重装 1 秒还原。 |
| **📜 通用脚本模式** | 支持中英文脚本指令（`tap/点击`、`press/长按`、`drag/拖动`、`wait/等待`）、防检测随机偏移与悬浮窗「取点」。 |

---

## 🎯 一次性校准指南

1. 打开「自动助手」，开启无障碍服务，运行模式选中 **「部落冲突自动」** 并点击 **「保存」**。
2. 进入《部落冲突》横屏界面，点击顶部悬浮条上的 **「校准」**，按页面顺序点选一次即可（校准点击被蒙层拦截，不会真正触发游戏按钮）：
   - **村庄大厅**：`大厅·战斗按钮`、`建造按钮`
   - **战斗面板 / 军队页**：左侧常规战 `搜索对手按钮` → `军队页·进攻按钮`
   - **侦察阶段**：`战斗·下一个按钮`、`普通兵·第一格`、`普通兵·最后一格(英雄前)`、`英雄栏·第一格`、`英雄栏·最后一格`、`投放点1~4`（选地图边缘空白草地）
   - **结算页面**：底部绿色 `回营按钮`
   - **建造菜单（滑到城墙）**：`城墙图标模板(自动翻找用)`（点最底端城墙左侧方块图标）、`金币数字(建造菜单打开时)`、`建造菜单·关闭X`
   - **选中城墙**：`城墙·金币升级按钮`（`城墙·圣水升级按钮` 与 `圣水数字` 为可选项，不校准也会按金币自动偏移定位）
   - **手动点升级弹出确认框**：依次校准 `确认框·确定`、`确认框·取消(仅识别)`，完成后手动点「取消」关闭弹窗。
3. 校准完成后可在任意界面点 **「识别测试」** 检查各按钮分值（`✓` 表示识别正常），回到大厅点 **「▶ 开始」** 即可自动挂机。

---

## 🛠️ 项目结构与本地编译 (Build from Source)

纯 Android SDK Java 工程，无 AndroidX 或第三方库依赖，极简轻巧：

```text
AutoTapper/
├── app/src/main/java/com/example/autotapper/
│   ├── MainActivity.java      # 主配置界面、模式切换、备份导出/导入
│   ├── AutoService.java       # 无障碍服务、横向悬浮条、截屏与多指手势
│   ├── CocBot.java            # 部落冲突核心状态机（搜鱼/放兵/英雄/刷墙）
│   ├── ImageMatcher.java      # 纯 Java 模板匹配、红字检测与饱和度计算
│   ├── LootReader.java        # 纯 Java 战利品图标定位与 0~9 字体 OCR
│   ├── Playbook.java          # 自定义战术板动作序列与持久化存储
│   ├── TacticalBoardView.java # 全屏战场战术画板（单点/长按/一字划预览）
│   ├── Calib.java             # 校准项定义与本地模板持久化
│   ├── BackupManager.java     # SAF ZIP 配置与模板一键备份/恢复
│   └── ScriptParser.java      # 通用中英文自动化脚本解析器
├── docs/assets/               # README 头图、实机演示动图与标注截图
├── CHANGELOG.md               # v1.0 ~ v2.6 完整更新日志
├── README.md                  # 中文文档
└── README_EN.md               # English Documentation
```

### 编译命令
需要 **JDK 17** 与 **Android SDK（API 34）**：

```bash
# 在 local.properties 中配置 sdk.dir 后执行：
gradle assembleDebug
# 输出 APK 位于：app/build/outputs/apk/debug/app-debug.apk
```

---

## ⚠️ 免责声明 (Disclaimer)

- 本项目仅供 Android 无障碍技术学习、图像识别算法研究与个人效率探索使用，不修改任何游戏客户端文件或内存数据。
- **风险提示**：Supercell 服务条款（Terms of Service）禁止在游戏中使用第三方自动化程序，即使不影响其他玩家仍存在被系统检测、警告或封号的风险。请遵守相关条款，自行评估并承担使用风险。
