# 九号控制器调试 3.11.1

Android BLE 控制器调试工具（九号控制器调试），包名 `com.nailongtangwang.amperewriter`，版本 `3.11.1`（versionCode `3915`，minSdk 26 / targetSdk 33）。

- 仓库：https://github.com/nailongtangwang-67/NinebotControllerDebug
- 下载：https://github.com/nailongtangwang-67/NinebotControllerDebug/releases/latest
- 固件目录：[`firmware/`](firmware/)

> **仅供开发者测试。** 非九号官方软件，不验证固件签名/车型适配性。
> 未确认固件可能导致控制器变砖，甚至失去动力或安全功能。仅限本人车辆、封闭场地、可恢复的设备。
> 氮气灯效固件写入针对 **MZ3 30 / MZ3 30 闪骑，SN 前缀 `4LDA` / `4LDB`**；其他车型不要写。

## 3.11.1 已包含的功能

- 九号车辆 BLE 扫描、连接与 Encryption2 会话认证。
- 车辆状态/控制器数据读取、调试与 BLE 收发包日志。
- 自定义控制器 `.bin` 写入（MCU 等原有页面；高风险，带确认流程）。
- MZ3 30 赛道氮气相关控制与状态读取。
- **仪表氮气灯效 / DIS 原厂恢复** 页面（`DashboardFirmwareActivity`，board 1）：
  - 根据官方 App 配置和 NinebotDebug 的生成器现场生成 MZ3 30 DIS 灯效固件（TEA 容器）。
  - 待机、行驶、氮气暴闪三个颜色通过 **24 色选色板** 选择。
  - 默认颜色：待机 `#0000FF`、行驶 `#87CEFA`、氮气 `#FA00D9`。
  - 待机呼吸灯开关；默认关闭 = 待机蓝色灯条常亮。
  - 固定触发参数：`nitro_source=3`（仅自定义）、`custom_trigger_type=1`（峰值百分比）、`peakPercent=90`、`minSpeedMkmh=5000`（≥5.0 km/h）、4 Hz 爆闪。
  - 写入前再次确认，写入中不可退出；成功后回读校验。
  - 写入目标为仪表 **DIS board 0x01**，不是 MCU board 2。
- DIS 原厂恢复：`assets/dis/MZ3_30_original.bin`（SHA-256 `05CE8DF3…9CD1AC`）。
- 3.11.1 自定义颜色的选色板改动；详见源码 `DashboardFirmwareActivity.java`。

## 氮气固件文件

`firmware/` 包含：

| 文件 | 说明 | SHA-256 |
|---|---|---|
| `MZ3_30_DIS_lighting_v1_NITRO_3.11.1_DEFAULT.bin` | 由 3.11.1 默认选项从 base 生成，**推荐** | `B5B50BEF16792F9C5FF3CB21964DD22DE427FB3ED7855357E1615775213D237B` |
| `MZ3_30_DIS_lighting_v1_NITRO_PEAK90_SRC3_MIN5KMH_ZeusColors.bin` | 3.10.3 阶段的固定历史文件，仅作对照 | `21EE81D8A35412875639ED7941ECEDB68CC35D115F66490AB878BAE8D9C0D6FD` |

`MZ3_30_DIS_lighting_v1_NITRO_3.11.1_DEFAULT.bin` 的参数：

- 基于 `assets/dis/MZ3_30_DIS_lighting_v1_BASE.bin`（SHA-256 `B286C851…AB27C9`）
- `breathing=false`：待机灯条常亮 `#0000FF`
- 行驶灯条 `#87CEFA`，氮气爆闪 `#FA00D9`
- `nitro_source=3`、峰值百分比、`peakPercent=90`、`minSpeedMkmh=5000`
- 420,128 字节

该文件由本仓库的 `Mz3LightingMaker.build()` 生成。3.10.3 的旧固定资产没有 3.11 的待机蓝色灯条修复，不建议优先使用；3.11.1 App 按默认选项重新生成即可得到推荐文件。更多细节见 [`firmware/README.md`](firmware/README.md)。

## 构建

需要 JDK 17、Android build-tools（aapt2 / d8 / apksigner / zipalign）和 android.jar。
公开版 `build_apk.py` 不含任何签名密钥，签名材料通过环境变量传入：

```powershell
$env:XFW_TOOLS       = "C:\path\to\tools"
$env:XFW_JDK         = "C:\path\to\jdk17"
$env:XFW_BUILD_TOOLS = "C:\path\to\build-tools34\android-14"
$env:XFW_ANDROID_JAR = "C:\path\to\platform33\android-13\android.jar"
$env:XFW_KEYSTORE    = "C:\path\to\your-release.jks"
$env:XFW_KEY_ALIAS   = "your-key-alias"
$env:XFW_KEY_PASSWORD= "your-keystore-password"

python build_apk.py
```

也可把源码导入 Android Studio 自行构建。不要把 keystore/密码提交到仓库；`signing/`、`build/`、`dist/` 已 `.gitignore`。
Windows 上 aapt2 可能要求 ASCII 路径；如遇路径问题请在纯 ASCII 目录构建。

## 测试与协议

- `tests/`：JVM 协议模拟测试（BLE 日志、TFT/DIS/MCU IAP、MZ3 灯效生成）。
- `src/com/reawork/tftpatcher/`：`Mz3LightingMaker` / `F2zLightingConfig` / `F2zLightingFirmwareBuilder` / `NinebotTea`。
- `THIRD_PARTY_NOTICES.md`：第三方来源与许可。
- `FIRMWARE_ASSETS_NOTICE.md`：固件资产来源及权利说明。

## 许可

- 本项目源码：MIT（`LICENSE`）。
- RideCurrent：Apache License 2.0（`LICENSE-RideCurrent-Apache-2.0.txt`）。
- NinebotDebug：MIT，Copyright (c) 2026 ReaWork（`LICENSE-NinebotDebug-MIT.txt`）。
- `assets/` 与 `firmware/` 中的固件镜像来自 NinebotDebug 或由该仓库的生成器生成；其原权利人权利不因本仓库的源码许可而改变，详见 `FIRMWARE_ASSETS_NOTICE.md`。

九号、Ninebot、Segway 等商标属于其各自权利人；本项目无关联。
