# GPMobile (PocketTab)

可以在 Android 手机上离线读取与播放 Guitar Pro（`.gp3` / `.gp4` / `.gp5` / `.gpx` / `.gp`）曲谱的原生应用。

> 现已发布预编译安装包，可前往 [Releases](https://github.com/pyms305666/GPMobile/releases) 下载安装。

## 功能特性

- **多格式曲谱解析与排版**：基于 `net.alphatab:alphaTab:1.9.0`（MPL-2.0），支持 `.gp3 / .gp4 / .gp5 / .gpx / .gp` 解析（兼容中文曲名 UTF-8 编码）、五线谱与六线谱双显、播放光标跟随以及点击谱面跳转。
- **便捷打开与最近记录**：支持通过系统文件选择器（SAF）打开本地曲谱、从文件管理器「打开方式」直接唤起，并持久化最近打开记录；内置 `Canon Rock` 示例曲谱（`demo-canon.gp5`）开箱试听。
- **横竖屏双布局自适应**：旋转屏幕不重建 Activity，播放不中断；竖屏提供双行控制条，横屏收窄顶栏并采用单行紧凑控制条，把纵向空间留给曲谱。
- **丰富的播放与练琴控制**：
  - **速度调节**：`0.25× ~ 2.0×` 变速（`50% / 75% / 100% / 125% / 150% / 200%` 快捷预设 + 滑条微调）
  - **辅助练习**：主音量控制、节拍器、播放倒数（Count-in）
  - **音轨管理**：支持各音轨独立 独奏 / 静音 / 音量调节 / 显示与隐藏切换，并针对吉他（GM 24~31）与鼓组默认提供自动增益
  - **选段与循环**：支持通过段落标记（Intro / Verse / Chorus 等）或小节网格选择起点「从此处播放」，以及设定 A-B 循环区间
- **完全离线多音源切换**：内置默认 `sonivox.sf2`、`GeneralUser GS`、`MS Basic`、`FluidR3` 四套音源随时切换，也支持导入本地 `.sf2 / .sf3 / .zip` 自定义音源。

## 界面预览

| 主页 | 竖屏看谱 | 横屏看谱 |
| :---: | :---: | :---: |
| ![主页](docs/shot-home-portrait.png) | ![竖屏看谱](docs/shot-score-portrait.png) | ![横屏看谱](docs/shot-landscape.png) |

| 音轨面板 | 选段播放 | 系统架构 |
| :---: | :---: | :---: |
| ![音轨面板](docs/shot-trackpanel.png) | ![选段面板](docs/shot-section-portrait.png) | ![系统架构](docs/architecture.svg) |

## 技术栈与环境要求

- **语言与 UI**：Kotlin 2.4.21 + Jetpack Compose (Material 3) + `AndroidView`
- **核心引擎**：`net.alphatab:alphaTab:1.9.0`（解析、排版、AlphaSynth 合成）
- **构建工具**：AGP 9.5.1 / Gradle 9.9.1 / JDK 17
- **SDK 要求**：`minSdk = 27`（Android 8.1+）、`targetSdk = 35`、`compileSdk = 37`

## 本地构建指南

### 1. 克隆仓库（含 Git LFS 音源）

`app/src/main/assets/soundfonts/` 下的 `.sf2` / `.sf3` 音源文件通过 Git LFS 托管，请确保已安装 [Git LFS](https://git-lfs.com/)：

```bash
git lfs install
git clone https://github.com/pyms305666/GPMobile.git
cd GPMobile
git lfs pull
```

### 2. 配置 Android SDK 与签名（可选）

- 在根目录创建 `local.properties` 指定本地 Android SDK 路径（Android Studio 打开项目会自动生成）：
  ```properties
  sdk.dir=/path/to/Android/Sdk
  ```
- 若需构建签名版 Release APK，可参考 [`keystore.properties.example`](keystore.properties.example) 创建本地 `keystore.properties`（已被 `.gitignore` 忽略），或通过环境变量 `POCKETTAB_STORE_FILE`、`POCKETTAB_STORE_PASSWORD`、`POCKETTAB_KEY_ALIAS`、`POCKETTAB_KEY_PASSWORD` 传入。未配置时默认构建 Debug 或未签名 Release 包。

### 3. 编译 APK

```bash
# Windows
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease

# macOS / Linux
./gradlew assembleDebug
./gradlew assembleRelease
```

## 目录结构

```text
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── assets/
│   │   ├── demo-canon.gp5              # 内置示例曲谱
│   │   └── soundfonts/                 # 内置音源（Git LFS 托管）
│   └── java/com/pockettab/app/
│       ├── MainActivity.kt             # 入口与 SAF / 文件关联唤起
│       ├── AppViewModel.kt             # 核心状态与 alphaTab API 桥接
│       ├── data/
│       │   ├── RecentFilesStore.kt     # 最近打开历史
│       │   └── SoundfontManager.kt     # 音源加载与自定义导入
│       └── ui/                         # Compose 界面与控制面板
├── docs/                               # 架构图与功能截图
├── 方案.md                              # 初期技术选型与开发方案
└── 项目进度.md                          # 里程碑与版本变更记录
```

## 开源协议与致谢

- 本项目源码采用 [Apache License 2.0](LICENSE) 协议开源。
- 核心库及内置音源版权归各自作者所有：
  - [alphaTab](https://github.com/coderline/alphaTab)（MPL-2.0）
  - sonivox（Apache-2.0）
  - GeneralUser GS（© S. Christian Collins）
  - MS Basic / MuseScore General（MuseScore）
  - FluidR3（Frank Wen, CC）
