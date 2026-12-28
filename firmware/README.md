# MZ3 30 氮气灯效固件

适用：**MZ3 30 / MZ3 30 闪骑**（SN 前缀 `4LDA` / `4LDB`）的仪表 DIS（board 0x01）。
其他车型、其他控制器不要写入。

## 推荐：`MZ3_30_DIS_lighting_v1_NITRO_3.11.1_DEFAULT.bin`

- 大小：420,128 字节
- SHA-256：`B5B50BEF16792F9C5FF3CB21964DD22DE427FB3ED7855357E1615775213D237B`
- 来源：本仓库 `Mz3LightingMaker.build(base, false, 0xFF0000FF, 0xFF87CEFA, 0xFFFA00D9)`
- base：`assets/dis/MZ3_30_DIS_lighting_v1_BASE.bin`（SHA-256 `B286C851E64484F656F8C2A57E0C5C6B167359004E2F432810CEC22EC3AB27C9`）

文件内参数：

- 待机 `breathing=false`，灯条常亮 `#0000FF`（原厂蓝）
- 行驶灯条 `#87CEFA`
- 氮气爆闪 `#FA00D9`，4 Hz
- `nitro_source=3`（仅自定义功率触发）
- `custom_trigger_type=1`（峰值百分比）
- `peakPercent=90`（学习峰值的 90%）
- `minSpeedMkmh=5000`（≥5.0 km/h 才触发）
- 其余生成器安全项保持不变

该文件与 3.11.1 App 在默认选项（不开启待机呼吸灯、默认三个颜色）下现场生成的固件一致。
3.11.1 App 也可在「仪表氮气灯效 / DIS 恢复」页按所选颜色重新生成，不需要手工导入此文件。

## 历史对照：`MZ3_30_DIS_lighting_v1_NITRO_PEAK90_SRC3_MIN5KMH_ZeusColors.bin`

- 大小：420,128 字节
- SHA-256：`21EE81D8A35412875639ED7941ECEDB68CC35D115F66490AB878BAE8D9C0D6FD`
- 3.10.3 阶段的固定资产（`nitro_source=3` / `peakPercent=90` / `minSpeedMkmh=5000`、默认用户颜色）。
- **注意**：3.11 更新说明记录了 3.10.3 的 `park`（P 档 / 低于 3 km/h）写成橙色呼吸灯、覆盖原厂蓝色灯条的问题；该旧固定资产不含 3.11 的待机蓝色灯条修复。优先使用 `MZ3_30_DIS_lighting_v1_NITRO_3.11.1_DEFAULT.bin`。
- 保留它只是为了对照与复现当时配置。

## 安全边界

- 这是 MZ3 30 的 **DIS 灯效固件**，不是 MCU 固件，也不是中控/TFT 固件。
- 写错车型/board 有变砖风险；仅在本人车辆、可恢复的测试环境使用。
- 请先确认应用已连接且认证成功，并保留 `assets/dis/MZ3_30_original.bin` 原厂恢复文件。