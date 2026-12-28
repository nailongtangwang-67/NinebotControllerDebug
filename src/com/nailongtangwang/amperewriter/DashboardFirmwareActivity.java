package com.nailongtangwang.amperewriter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.reawork.tftpatcher.Mz3LightingMaker;
import com.nailongtangwang.amperewriter.ble.BleLog;
import com.nailongtangwang.amperewriter.ble.FirmwareImage;
import com.nailongtangwang.amperewriter.ble.SessionHolder;
import com.nailongtangwang.amperewriter.ble.VehicleSession;
import com.nailongtangwang.amperewriter.security.IntegrityGuard;
import com.nailongtangwang.amperewriter.ui.Dialogs;
import com.nailongtangwang.amperewriter.ui.Ui;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;








public final class DashboardFirmwareActivity extends Activity {
    private static final String ASSET_LIGHT_BASE = "dis/MZ3_30_DIS_lighting_v1_BASE.bin";
    private static final int SIZE_LIGHT_BASE = 420128;
    private static final String SHA_LIGHT_BASE = "B286C851E64484F656F8C2A57E0C5C6B167359004E2F432810CEC22EC3AB27C9";
    private static final String ASSET_STOCK = "dis/MZ3_30_original.bin";
    private static final int SIZE_STOCK = 418104;
    private static final String SHA_STOCK = "05CE8DF3D7E987291254E627DA1E5DCAC31F27FDBB03BB125CE5D23C099CD1AC";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean resumed;
    private boolean loading;
    private boolean destroyed;

    private TextView tvStatus;
    private TextView tvProgress;
    private TextView tvCapability;
    private ProgressBar progress;
    private TextView btnLight;
    private TextView btnRestore;
    private CheckBox cbBreathing;
    private TextView btnBarColor;
    private TextView btnRideColor;
    private TextView btnNitroColor;
    private int selBarColor = Mz3LightingMaker.DEFAULT_BAR_RGB;
    private int selRideColor = Mz3LightingMaker.DEFAULT_RIDE_RGB;
    private int selNitroColor = Mz3LightingMaker.DEFAULT_NITRO_RGB;
    private boolean optBreathing;
    private int optBarColor;
    private int optRideColor;
    private int optNitroColor;

    private static final int[] PALETTE_COLORS = {
            0xFFFFFFFF, 0xFFC0C0C0, 0xFF808080, 0xFF000000,
            0xFFFF0000, 0xFFFF4500, 0xFFFFA500, 0xFFFFD700,
            0xFFFFFF00, 0xFF7FFF00, 0xFF00FF00, 0xFF00FA9A,
            0xFF00FFFF, 0xFF87CEFA, 0xFF0000FF, 0xFF4169FF,
            0xFF1E90FF, 0xFF800080, 0xFF8A2BE2, 0xFFFA00D9,
            0xFFFF69B4, 0xFFFFB6C1, 0xFF8B4513, 0xFFC71585
    };
    private static final String[] PALETTE_NAMES = {
            "白", "银", "灰", "黑",
            "红", "珊瑚橙", "橙", "金",
            "黄", "青柠", "绿", "青绿",
            "青", "天蓝", "蓝", "皇家蓝",
            "深天蓝", "紫", "紫罗兰", "洋红",
            "粉", "浅粉", "棕", "玫红"
    };

    private interface OnColorPicked {
        void onColor(int color);
    }

    private final Runnable poller = new Runnable() {
        @Override
        public void run() {
            if (!resumed) return;
            render();
            handler.postDelayed(this, 250L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.styleActivityWindow(this);
        if (!IntegrityGuard.isTrustedRun(this)) {
            Dialogs.alert(this, "完整性校验失败", "此 APK 未通过完整性校验，已拒绝进入仪表固件页。");
            finish();
            return;
        }
        buildUi();
    }

    private void buildUi() {
        LinearLayout content = Ui.screen(this);
        LinearLayout top = Ui.row(this);
        TextView back = Ui.compact(Ui.button(this, "‹ 返回", Ui.QUIET));
        back.setOnClickListener(v -> {
            if (isDisFlashing()) {
                Toast.makeText(this, "DIS 仪表写入中不能退出，请等待结束", Toast.LENGTH_SHORT).show();
                return;
            }
            finish();
        });
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(Ui.badge(this, "DIS / DASHBOARD", Ui.MUTED));
        content.addView(top, Ui.matchWrap());
        content.addView(Ui.header(this, "仪表氮气灯效 / DIS 固件",
                "MZ3 30  ·  DIS IAP", 24f),
                Ui.withTop(Ui.matchWrap(), this, 16));

        LinearLayout capability = Ui.card(this);
        capability.addView(Ui.text(this, "车型校验", 15.5f, Ui.TEXT, true));
        capability.addView(Ui.divider(this, 12, 10));
        tvCapability = Ui.text(this, "等待已认证会话…", 12f, Ui.SOFT_TEXT);
        capability.addView(tvCapability);
        content.addView(capability, Ui.withTop(Ui.matchWrap(), this, 12));

        LinearLayout light = Ui.card(this);
        light.addView(Ui.text(this, "氮气灯效固件 · 峰值90% · ≥5km/h触发", 15.5f, Ui.TEXT, true));
        light.addView(Ui.divider(this, 12, 10));
        TextView lightInfo = Ui.text(this,
                "MZ3 30 DIS v2.37.8412 · RAW 95PROVC1 · 420,128 B\n"
                        + "写入时按下面选项现场生成 TEA 固件。\n\n"
                        + "固定参数：nitro_source=3（仅自定义）、triggerType=1（峰值百分比）、"
                        + "peakPercent=90%、minSpeedMkmh=5000（≥5.0 km/h）、4Hz 爆闪。\n"
                        + "保持原厂 25km/h 表显（unlockSpeedDisplay25=false）。\n"
                        + "触发：速度≥5.0 km/h 且功率达到学习峰值的 90%；低于 5.0 km/h 不触发。\n"
                        + "来源：NinebotDebug PR #181 MZ3_30_DIS_lighting_v1 底包。",
                11.5f, Ui.SOFT_TEXT);
        lightInfo.setLineSpacing(Ui.dp(this, 2), 1.06f);
        light.addView(lightInfo);

        cbBreathing = new CheckBox(this);
        cbBreathing.setText("开启待机呼吸灯（不勾选＝待机蓝色灯条常亮）");
        cbBreathing.setTextColor(Ui.TEXT);
        cbBreathing.setTextSize(12.5f);
        cbBreathing.setChecked(false);
        cbBreathing.setButtonTintList(ColorStateList.valueOf(Ui.ACCENT));
        light.addView(cbBreathing, Ui.withTop(Ui.matchWrap(), this, 12));

        light.addView(Ui.text(this, "灯条 / 爆闪颜色 · 点颜色块打开选色板",
                11f, Ui.MUTED, true), Ui.withTop(Ui.matchWrap(), this, 8));
        btnBarColor = addColorPicker(light, "待机灯条颜色", selBarColor,
                color -> selBarColor = color);
        btnRideColor = addColorPicker(light, "行驶灯条颜色", selRideColor,
                color -> selRideColor = color);
        btnNitroColor = addColorPicker(light, "氮气爆闪颜色", selNitroColor,
                color -> selNitroColor = color);

        btnLight = Ui.button(this, "写入氮气灯效固件（峰值90%触发）", Ui.DANGER_BUTTON);
        btnLight.setOnClickListener(v -> confirmLightFirst());
        light.addView(btnLight, Ui.withTop(Ui.matchWrap(), this, 12));
        content.addView(light, Ui.withTop(Ui.matchWrap(), this, 12));

        LinearLayout restore = Ui.card(this);
        restore.addView(Ui.text(this, "DIS 原厂恢复（NinebotDebug）", 15.5f, Ui.TEXT, true));
        restore.addView(Ui.divider(this, 12, 10));
        TextView stockInfo = Ui.text(this,
                "MZ3_30_original.bin · 418,104 B\n"
                        + "SHA-256 " + SHA_STOCK + "\n\n"
                        + "用途：测试失败后恢复 MZ3 30 DIS 原厂固件。"
                        + "使用同一 DIS IAP 流程（board1）。",
                11.5f, Ui.SOFT_TEXT);
        stockInfo.setLineSpacing(Ui.dp(this, 2), 1.06f);
        restore.addView(stockInfo);
        btnRestore = Ui.button(this, "恢复 DIS 原厂固件", Ui.DANGER_BUTTON);
        btnRestore.setOnClickListener(v -> confirmRestore());
        restore.addView(btnRestore, Ui.withTop(Ui.matchWrap(), this, 12));
        content.addView(restore, Ui.withTop(Ui.matchWrap(), this, 12));

        LinearLayout progressCard = Ui.card(this);
        progressCard.addView(Ui.text(this, "DIS IAP 状态", 15.5f, Ui.TEXT, true));
        progressCard.addView(Ui.divider(this, 12, 10));
        tvStatus = Ui.text(this, "请在主页连接并认证车辆。", 12f, Ui.SOFT_TEXT);
        tvStatus.setLineSpacing(Ui.dp(this, 2), 1.06f);
        progressCard.addView(tvStatus);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        progressCard.addView(progress, Ui.withTop(Ui.matchWrap(), this, 10));
        tvProgress = Ui.text(this, "", 10.5f, Ui.DIM, true);
        progressCard.addView(tvProgress, Ui.withTop(Ui.matchWrap(), this, 5));
        progressCard.addView(Ui.text(this,
                "DIS IAP：board 1 · iapBegin(7) → iapWrite(8) 128B 包 → iapCRC(9) → reset(10)。"
                        + "写完后仪表会重启，蓝牙可能断开。\n"
                        + "恢复原厂必须走本页的 DIS IAP；不要用主页的控制器 .bin 页（那是 MCU target=2）。",
                10.5f, Ui.DIM), Ui.withTop(Ui.matchWrap(), this, 8));
        content.addView(progressCard, Ui.withTop(Ui.matchWrap(), this, 12));
    }

    private TextView addColorPicker(LinearLayout parent, String label, int initial,
                                    OnColorPicked onColorPicked) {
        LinearLayout row = Ui.row(this);
        row.addView(Ui.text(this, label, 12f, Ui.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView button = new TextView(this);
        button.setGravity(Gravity.CENTER);
        button.setTextSize(11f);
        button.setTag(initial);
        button.setOnClickListener(v -> showColorPalette(label, (Integer) v.getTag(), color -> {
            v.setTag(color);
            paintColorButton((TextView) v, color);
            onColorPicked.onColor(color);
        }));
        paintColorButton(button, initial);
        row.addView(button, new LinearLayout.LayoutParams(Ui.dp(this, 108), Ui.dp(this, 40)));
        parent.addView(row, Ui.withTop(Ui.matchWrap(), this, 6));
        return button;
    }

    private void paintColorButton(TextView button, int color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(Ui.dp(this, 10));
        bg.setColor(color);
        bg.setStroke(Ui.dp(this, 1), 0x66FFFFFF);
        button.setBackground(bg);
        button.setText("选色 ▾");
        button.setTextColor(isLightColor(color) ? Color.BLACK : Color.WHITE);
        button.setContentDescription("当前颜色 " + colorHex(color) + "，点击打开选色板");
    }

    private void showColorPalette(String label, int current, OnColorPicked onColorPicked) {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        int gap = Ui.dp(this, 8);
        int cell = Ui.dp(this, 58);
        grid.setPadding(gap, gap, gap, gap);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(label + " · 选色板")
                .setView(grid)
                .setNegativeButton("取消", null)
                .create();
        for (int i = 0; i < PALETTE_COLORS.length; i++) {
            final int color = PALETTE_COLORS[i];
            TextView swatch = new TextView(this);
            swatch.setGravity(Gravity.CENTER);
            swatch.setTextSize(18f);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(color);
            boolean selected = color == current;
            bg.setStroke(Ui.dp(this, selected ? 3 : 1),
                    selected ? (isLightColor(color) ? Color.BLACK : Color.WHITE) : 0x66FFFFFF);
            swatch.setBackground(bg);
            swatch.setText(selected ? "✓" : "");
            swatch.setTextColor(isLightColor(color) ? Color.BLACK : Color.WHITE);
            swatch.setContentDescription("颜色：" + PALETTE_NAMES[i] + " " + colorHex(color));
            swatch.setOnClickListener(v -> {
                onColorPicked.onColor(color);
                dialog.dismiss();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cell;
            lp.height = cell;
            lp.setMargins(gap / 2, gap / 2, gap / 2, gap / 2);
            grid.addView(swatch, lp);
        }
        dialog.show();
    }

    private static boolean isLightColor(int color) {
        return (Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114)
                / 1000 > 160;
    }

    private static String colorHex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    private boolean isDisFlashing() {
        VehicleSession s = SessionHolder.get();
        return s != null && s.isDisFlashing();
    }

    private static boolean isMz3Serial(String serial) {
        if (serial == null) return false;
        String s = serial.trim().toUpperCase(Locale.ROOT);
        return s.startsWith("4LDA") || s.startsWith("4LDB");
    }

    private void confirmLightFirst() {
        VehicleSession s = SessionHolder.get();
        if (s == null || !s.isReady() || !isMz3Serial(s.getName())) {
            Toast.makeText(this, "请先在主页连接并认证 MZ3 30（SN 4LDA/4LDB）车辆", Toast.LENGTH_LONG).show();
            return;
        }
        optBreathing = cbBreathing.isChecked();
        optBarColor = selBarColor;
        optRideColor = selRideColor;
        optNitroColor = selNitroColor;
        String msg = "将按下面选项现场生成 TEA 灯效固件并写入仪表 DIS（board 1）：\n\n"
                + "待机/低速灯条：" + (optBreathing ? "呼吸灯 " : "常亮 ") + colorHex(optBarColor) + "\n"
                + "行驶灯条：" + colorHex(optRideColor) + "\n"
                + "氮气爆闪：" + colorHex(optNitroColor) + "（4Hz）\n"
                + "触发：nitro_source=3（仅自定义）· 峰值百分比 · peakPercent=90% · "
                + "最低速度 5.0 km/h\n"
                + "保留原厂 25km/h 表显，不改变 MCU/动力参数。\n\n"
                + "写入中断或断电可能导致仪表变砖；请保持供电并准备好 DIS 原厂恢复。\n\n"
                + "这是第一次确认，继续会进入第二次确认，不会立即写入。";
        Dialogs.confirmChecked(this, "第一次确认：写入仪表灯效固件", msg,
                "继续：第二次确认", true,
                "我已准备好 DIS 原厂恢复，并知悉写入中断或断电可能导致仪表变砖",
                this::confirmLightSecond);
    }

    private void confirmLightSecond() {
        VehicleSession s = SessionHolder.get();
        if (s == null || !s.isReady() || !isMz3Serial(s.getName())) {
            Toast.makeText(this, "车辆连接状态已变化，请重新连接认证", Toast.LENGTH_LONG).show();
            return;
        }
        String msg = "即将向仪表 DIS（board 1）发送 IAP：\n"
                + "iapBegin(7) → iapWrite(8) 128B 包 → iapCRC(9) → reset(10)。\n\n"
                + "将现场生成 420,128 B TEA 固件\n"
                + "待机/低速：" + (optBreathing ? "呼吸灯 " : "常亮 ") + colorHex(optBarColor) + "\n"
                + "行驶灯条：" + colorHex(optRideColor) + "\n"
                + "氮气爆闪：" + colorHex(optNitroColor) + "（4Hz）\n"
                + "底包 SHA-256：" + SHA_LIGHT_BASE + "\n\n"
                + "开始后不可撤回。仪表会重启，蓝牙可能断开。"
                + "请保持车辆供电、关闭其它蓝牙控制 App，并准备好 DIS 原厂恢复。";
        Dialogs.confirmChecked(this, "第二次确认：开始 DIS IAP 写入", msg,
                "开始写入（不可撤回）", true,
                "我再次确认：写入期间保持供电，并保留 DIS 原厂恢复路径",
                () -> beginLightFlash(optBreathing, optBarColor, optRideColor, optNitroColor));
    }

    private void beginLightFlash(boolean breathing, int barRgb, int rideRgb, int nitroRgb) {
        VehicleSession s = SessionHolder.get();
        if (s == null || !s.isReady() || !isMz3Serial(s.getName())) {
            Toast.makeText(this, "必须先在主页连接并认证 MZ3 30（SN 4LDA/4LDB）", Toast.LENGTH_LONG).show();
            return;
        }
        loading = true;
        render();
        new Thread(() -> {
            try {
                byte[] base = readAsset(ASSET_LIGHT_BASE);
                if (base.length != SIZE_LIGHT_BASE) {
                    throw new IllegalStateException("内置 MZ3 30 lighting_v1 底包大小不匹配");
                }
                String baseSha = FirmwareImage.sha256Hex(base);
                if (!SHA_LIGHT_BASE.equalsIgnoreCase(baseSha)) {
                    throw new SecurityException("内置 MZ3 30 lighting_v1 底包 SHA-256 不匹配");
                }
                byte[] data = Mz3LightingMaker.build(base, breathing, barRgb, rideRgb, nitroRgb);
                if (data.length != SIZE_LIGHT_BASE) {
                    throw new IllegalStateException("生成的灯效固件大小不匹配");
                }
                String sha = FirmwareImage.sha256Hex(data);
                handler.post(() -> {
                    if (destroyed) return;
                    loading = false;
                    VehicleSession current = SessionHolder.get();
                    if (current == null || current != s || !current.isReady()
                            || !isMz3Serial(current.getName())) {
                        Toast.makeText(this, "车辆连接状态已变化，未开始 DIS 写入", Toast.LENGTH_LONG).show();
                        render();
                        return;
                    }
                    BleLog.add("ACTION", "DIS firmware generated; kind=MZ3 30 氮气灯效; "
                            + "breathing=" + breathing + "; bar=" + colorHex(barRgb)
                            + "; ride=" + colorHex(rideRgb) + "; nitro=" + colorHex(nitroRgb)
                            + "; bytes=" + data.length + "; sha256=" + sha);
                    current.startDisFirmware(data);
                    render();
                });
            } catch (Exception e) {
                handler.post(() -> {
                    if (destroyed) return;
                    loading = false;
                    Toast.makeText(this, "生成/校验灯效固件失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                    render();
                });
            }
        }, "xc-dis-light-build").start();
    }

    private void confirmRestore() {
        VehicleSession s = SessionHolder.get();
        if (s == null || !s.isReady() || !isMz3Serial(s.getName())) {
            Toast.makeText(this, "请先在主页连接并认证 MZ3 30（SN 4LDA/4LDB）车辆", Toast.LENGTH_LONG).show();
            return;
        }
        String msg = "将向仪表 DIS（board 1）写入 NinebotDebug 的 MZ3 30 DIS 原厂固件 "
                + "MZ3_30_original.bin（418,104 B）。\n\n"
                + "SHA-256：" + SHA_STOCK + "\n\n"
                + "用于测试灯效固件失败后的原厂恢复。写入过程中不要断电。"
                + "如果仪表已无法启动，请按 NinebotDebug 的恢复流程处理。";
        Dialogs.confirmChecked(this, "确认恢复 MZ3 30 DIS 原厂固件", msg,
                "开始恢复原厂", true,
                "我已确认对 MZ3 30 仪表执行 DIS 原厂恢复，并保持车辆供电",
                () -> beginAssetFlash(ASSET_STOCK, SHA_STOCK, SIZE_STOCK, "MZ3 30 DIS 原厂恢复"));
    }

    private void beginAssetFlash(String asset, String expectedSha, int expectedSize, String label) {
        VehicleSession s = SessionHolder.get();
        if (s == null || !s.isReady() || !isMz3Serial(s.getName())) {
            Toast.makeText(this, "必须先在主页连接并认证 MZ3 30（SN 4LDA/4LDB）", Toast.LENGTH_LONG).show();
            return;
        }
        loading = true;
        render();
        new Thread(() -> {
            try {
                byte[] data = readAsset(asset);
                if (data.length != expectedSize) {
                    throw new IllegalStateException("内置 DIS 固件大小不匹配");
                }
                String sha = FirmwareImage.sha256Hex(data);
                if (!expectedSha.equalsIgnoreCase(sha)) {
                    throw new SecurityException("内置 DIS 固件 SHA-256 不匹配");
                }
                handler.post(() -> {
                    if (destroyed) return;
                    loading = false;
                    VehicleSession current = SessionHolder.get();
                    if (current == null || current != s || !current.isReady()
                            || !isMz3Serial(current.getName())) {
                        Toast.makeText(this, "车辆连接状态已变化，未开始 DIS 写入", Toast.LENGTH_LONG).show();
                        render();
                        return;
                    }
                    BleLog.add("ACTION", "DIS firmware confirmed; kind=" + label
                            + "; asset=" + asset + "; bytes=" + data.length + "; sha256=" + sha);
                    current.startDisFirmware(data);
                    render();
                });
            } catch (Exception e) {
                handler.post(() -> {
                    if (destroyed) return;
                    loading = false;
                    Toast.makeText(this, "读取/校验 DIS 固件失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                    render();
                });
            }
        }, "xc-dis-asset").start();
    }

    private byte[] readAsset(String path) throws Exception {
        try (InputStream in = getAssets().open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private void render() {
        VehicleSession s = SessionHolder.get();
        boolean flashing = s != null && s.isDisFlashing();
        boolean ready = s != null && s.isReady();
        boolean mz3 = s != null && isMz3Serial(s.getName());

        if (s == null) {
            tvCapability.setText("未连接：请在主页连接并认证车辆。");
        } else if (!mz3) {
            tvCapability.setText("当前 SN=" + s.getName()
                    + "：本页仅允许 MZ3 30 / MZ3 30 闪骑（4LDA/4LDB），已禁用写入。");
        } else {
            tvCapability.setText("已连接 MZ3 30（SN " + s.getName()
                    + "）。仍请确认仪表 DIS 为 v2.37.8412 / RAW 95PROVC1；本应用不读取该版本。");
        }
        Ui.enableButton(btnLight, !loading && ready && mz3 && !flashing);
        Ui.enableButton(btnRestore, !loading && ready && mz3 && !flashing);

        if (s == null) {
            tvStatus.setText("请在主页先连接并认证车辆。");
            progress.setProgress(0);
            tvProgress.setText("");
            return;
        }
        tvStatus.setText(s.getMessage());
        int total = s.getDisTotal();
        int sent = s.getDisSent();
        if (flashing) {
            int pct = total > 0 ? Math.min(100, (int) ((long) sent * 100L / total)) : 0;
            progress.setProgress(pct);
            tvProgress.setText("DIS 已确认 " + sent + " / " + total + " 字节 (" + pct + "%)");
        } else {
            int pct = total > 0 && sent >= total ? 100 : 0;
            progress.setProgress(pct);
            tvProgress.setText(total > 0 ? "最近一次 DIS 写入：" + sent + " / " + total + " 字节" : "");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        handler.post(poller);
        if (!IntegrityGuard.isTrustedRun(this)) {
            Dialogs.alert(this, "完整性校验失败", "已拒绝进入仪表固件页。");
            finish();
        }
    }

    @Override
    protected void onPause() {
        resumed = false;
        handler.removeCallbacks(poller);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (isDisFlashing()) {
            Toast.makeText(this, "DIS 仪表写入中不能退出，请等待结束", Toast.LENGTH_LONG).show();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        resumed = false;
        handler.removeCallbacks(poller);
        super.onDestroy();
    }
}
