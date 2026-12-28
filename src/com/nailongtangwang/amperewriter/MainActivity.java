package com.nailongtangwang.amperewriter;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.nailongtangwang.amperewriter.ble.CurrentRegister;
import com.nailongtangwang.amperewriter.ble.BleLog;
import com.nailongtangwang.amperewriter.ble.GattTransport;
import com.nailongtangwang.amperewriter.ble.MainTimer;
import com.nailongtangwang.amperewriter.ble.SessionHolder;
import com.nailongtangwang.amperewriter.ble.VehicleSession;
import com.nailongtangwang.amperewriter.data.AppMeta;
import com.nailongtangwang.amperewriter.data.KeyVault;
import com.nailongtangwang.amperewriter.data.SettingsStore;
import com.nailongtangwang.amperewriter.data.VehicleModel;
import com.nailongtangwang.amperewriter.security.IntegrityGuard;
import com.nailongtangwang.amperewriter.ui.Dialogs;
import com.nailongtangwang.amperewriter.ui.Ui;

import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;





public final class MainActivity extends Activity implements VehicleSession.Callback {
    private static final int REQUEST_BLE_PERMISSIONS = 7101;
    private static final int SCAN_MILLIS = 12000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, BluetoothDevice> seenDevices = new LinkedHashMap<>();
    private final Set<String> loggedScanAddresses = new HashSet<>();

    private SettingsStore settings;
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner leScanner;
    private boolean scanning;
    private boolean destroyed;
    private boolean syncingBar;
    private boolean pendingScanAfterPermission;

    private VehicleSession session;
    private BluetoothDevice lastDevice;
    private String lastName;
    private Integer targetAmps;

    private TextView tvStatus;
    private TextView tvConnectionBadge;
    private TextView tvModel;
    private TextView tvKeyNote;
    private TextView tvVoltage;
    private TextView tvBattery;
    private TextView tvCurrent;
    private TextView tvTargetCurrent;
    private TextView tvSliderValue;
    private TextView tvSliderRange;
    private TextView tvDeviceHint;
    private LinearLayout deviceList;
    private TextView btnScan;
    private TextView btnReconnect;
    private TextView btnDisconnect;
    private TextView btnRefresh;
    private TextView btnApplyCurrent;
    private TextView tvNitroCtl;
    private TextView tvNitroX1;
    private TextView tvNitroX2;
    private TextView btnReadNitro;
    private TextView btnNitroX1On;
    private TextView btnNitroX2On;
    private TextView btnNitroX1Off;
    private TextView btnNitroX2Off;
    private SeekBar currentBar;
    private ValueAnimator currentValueAnimator;
    private int displayedTargetAmps = -1;
    private String lastSessionMessage;

    private final Runnable scanTimeout = () -> stopScan(true);

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            handler.post(() -> {
                if (!scanning || destroyed) return;
                try {
                    BluetoothDevice device = result.getDevice();
                    if (device == null) return;
                    String name = result.getScanRecord() == null ? null : result.getScanRecord().getDeviceName();
                    if (name == null) name = device.getName();
                    String address = device.getAddress();
                    if (address == null) return;
                    if (loggedScanAddresses.add(address)) {
                        BleLog.add("SCAN_HIT", "candidate=" + (name != null && name.length() == 14)
                                + "; " + BleLog.describeScan(result));
                    }
                    if (name == null || name.length() != 14) return;
                    if (seenDevices.containsKey(address)) return;
                    seenDevices.put(address, device);
                    showDeviceRow(device, name);
                    tvStatus.setText("发现 " + seenDevices.size() + " 辆车辆 · 点击序列号连接");
                } catch (SecurityException e) {
                    BleLog.add("SCAN_FAILED", "SecurityException: " + e.getMessage());
                    stopScan(false);
                    tvStatus.setText("请重新授予蓝牙权限");
                }
            });
        }

        @Override
        public void onScanFailed(int errorCode) {
            handler.post(() -> {
                if (!scanning || destroyed) return;
                BleLog.add("SCAN_FAILED", "errorCode=" + errorCode);
                stopScan(false);
                tvStatus.setText("蓝牙扫描失败 (" + errorCode + ")，请稍后重试");
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!IntegrityGuard.isTrustedRun(this)) {
            showIntegrityFailure();
            return;
        }
        BleLog.init(this);
        BleLog.add("INTEGRITY", "signerSha256=" + IntegrityGuard.EXPECTED_SIGNER_SHA256
                + "; package=" + IntegrityGuard.EXPECTED_PACKAGE + "; verify=OK");
        BleLog.add("APP_START", "version=" + AppMeta.VERSION_NAME + " (" + AppMeta.VERSION_CODE
                + "); androidSdk=" + Build.VERSION.SDK_INT);
        Ui.styleActivityWindow(this);
        settings = new SettingsStore(this);
        buildUi();
        BluetoothManager manager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        bluetoothAdapter = manager == null ? null : manager.getAdapter();
        renderModelAndKey();
        renderSession();
    }

    private void showIntegrityFailure() {
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.header(this, "完整性校验失败", "INTEGRITY CHECK FAILED", 24f),
                Ui.matchWrap());
        TextView message = Ui.text(this,
                "这个 APK 的签名证书、包名或运行环境未通过本应用的完整性校验，可能是被重新打包、修改或附加了调试器。"
                        + "为避免读取到不可信的代码和蓝牙数据，应用已停止运行。\n\n"
                        + "请从可信来源重新安装正式签名的九号控制器调试。",
                13f, Ui.SOFT_TEXT, true);
        message.setLineSpacing(Ui.dp(this, 3), 1.15f);
        root.addView(message, Ui.withTop(Ui.matchWrap(), this, 20));
        setContentView(root);
    }

    private void buildUi() {
        LinearLayout content = Ui.screen(this);

        LinearLayout header = Ui.header(this, "九号控制器调试", "CURRENT LIMIT  /  LIQUID GLASS", 19.5f);
        content.addView(header, Ui.matchWrap());

        LinearLayout actions = Ui.row(this);
        TextView logButton = Ui.compact(Ui.button(this, "蓝牙日志", Ui.QUIET));
        logButton.setOnClickListener(v -> startActivity(new Intent(this, BleLogActivity.class)));
        actions.addView(logButton, Ui.weightWrap(1f));
        TextView settingsButton = Ui.compact(Ui.button(this, "设置", Ui.SECONDARY));
        LinearLayout.LayoutParams settingsLp = Ui.weightWrap(1f);
        settingsLp.leftMargin = Ui.dp(this, 7);
        actions.addView(settingsButton, settingsLp);
        settingsButton.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        TextView aboutButton = Ui.compact(Ui.button(this, "关于", Ui.SECONDARY));
        LinearLayout.LayoutParams aboutLp = Ui.weightWrap(1f);
        aboutLp.leftMargin = Ui.dp(this, 7);
        actions.addView(aboutButton, aboutLp);
        aboutButton.setOnClickListener(v -> startActivity(new Intent(this, AboutActivity.class)));
        content.addView(actions, Ui.withTop(Ui.matchWrap(), this, 11));

        
        LinearLayout connect = Ui.card(this);
        LinearLayout connectTitle = Ui.row(this);
        connectTitle.addView(Ui.text(this, "车辆连接", 15.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvConnectionBadge = Ui.badge(this, "未连接", Ui.MUTED);
        connectTitle.addView(tvConnectionBadge);
        connect.addView(connectTitle);
        TextView connectEn = Ui.text(this, "CONNECTION  /  BLE ENC2", 9.5f, Ui.MUTED, true);
        connectEn.setLetterSpacing(0.12f);
        connect.addView(connectEn, Ui.withTop(Ui.wrapWrap(), this, 5));
        connect.addView(Ui.divider(this, 12, 11));

        LinearLayout modelRow = Ui.row(this);
        modelRow.addView(Ui.text(this, "车型档案", 12f, Ui.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tvModel = Ui.badge(this, settings.getModel().label, Ui.ACCENT);
        modelRow.addView(tvModel);
        modelRow.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        connect.addView(modelRow);
        tvKeyNote = Ui.text(this, "", 10.5f, Ui.DIM);
        connect.addView(tvKeyNote, Ui.withTop(Ui.matchWrap(), this, 8));

        LinearLayout connectButtons = Ui.row(this);
        btnScan = Ui.button(this, "扫描车辆", Ui.PRIMARY);
        connectButtons.addView(btnScan, Ui.weightWrap(1f));
        btnReconnect = Ui.button(this, "重新连接", Ui.SECONDARY);
        LinearLayout.LayoutParams reconnectLp = Ui.weightWrap(1f);
        reconnectLp.leftMargin = Ui.dp(this, 7);
        connectButtons.addView(btnReconnect, reconnectLp);
        btnDisconnect = Ui.button(this, "断开", Ui.QUIET);
        LinearLayout.LayoutParams disconnectLp = Ui.weightWrap(0.8f);
        disconnectLp.leftMargin = Ui.dp(this, 7);
        connectButtons.addView(btnDisconnect, disconnectLp);
        connect.addView(connectButtons, Ui.withTop(Ui.matchWrap(), this, 13));

        tvStatus = Ui.text(this, "扫描车辆并选择 14 位序列号开始连接", 12f, Ui.SOFT_TEXT);
        tvStatus.setLineSpacing(Ui.dp(this, 2), 1.08f);
        connect.addView(tvStatus, Ui.withTop(Ui.matchWrap(), this, 12));

        deviceList = Ui.column(this);
        tvDeviceHint = Ui.text(this, "扫描后将在此列出车辆序列号", 11f, Ui.DIM);
        deviceList.addView(tvDeviceHint);
        connect.addView(deviceList, Ui.withTop(Ui.matchWrap(), this, 10));
        content.addView(connect, Ui.withTop(Ui.matchWrap(), this, 23));

        
        LinearLayout live = Ui.card(this);
        LinearLayout liveTitle = Ui.row(this);
        liveTitle.addView(Ui.text(this, "实时读取", 15.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        liveTitle.addView(Ui.badge(this, "只读", Ui.MUTED));
        live.addView(liveTitle);
        TextView liveEn = Ui.text(this, "LIVE TELEMETRY  /  QUICK READ", 9.5f, Ui.MUTED, true);
        liveEn.setLetterSpacing(0.12f);
        live.addView(liveEn, Ui.withTop(Ui.wrapWrap(), this, 5));
        live.addView(Ui.divider(this, 12, 12));

        LinearLayout metrics = Ui.row(this);
        metrics.setGravity(Gravity.CENTER_VERTICAL);
        tvVoltage = addMetric(metrics, "系统电压", "— V", 0f, 1f);
        tvBattery = addMetric(metrics, "仪表电量", "— %", 8f, 1f);
        tvCurrent = addMetric(metrics, "电流上限", "— A", 8f, 1f);
        live.addView(metrics, Ui.matchWrap());

        btnRefresh = Ui.button(this, "刷新读数", Ui.SECONDARY);
        live.addView(btnRefresh, Ui.withTop(Ui.matchWrap(), this, 13));
        content.addView(live, Ui.withTop(Ui.matchWrap(), this, 12));

        
        LinearLayout current = Ui.card(this);
        LinearLayout currentTitle = Ui.row(this);
        currentTitle.addView(Ui.text(this, "控制器电流上限", 15.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        currentTitle.addView(Ui.badge(this, "写后回读", Ui.WARN));
        current.addView(currentTitle);
        TextView currentEn = Ui.text(this, "CONTROLLER CURRENT LIMIT  /  0xA6", 9.5f, Ui.MUTED, true);
        currentEn.setLetterSpacing(0.12f);
        current.addView(currentEn, Ui.withTop(Ui.wrapWrap(), this, 5));
        current.addView(Ui.divider(this, 12, 12));

        LinearLayout valueRow = Ui.row(this);
        LinearLayout valueLabels = Ui.column(this);
        valueLabels.addView(Ui.text(this, "目标值", 10.5f, Ui.MUTED));
        tvTargetCurrent = Ui.text(this, "— A", 30f, Ui.ACCENT, true);
        tvTargetCurrent.setLetterSpacing(-0.03f);
        valueLabels.addView(tvTargetCurrent, Ui.withTop(Ui.wrapWrap(), this, 4));
        valueRow.addView(valueLabels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView valueHint = Ui.text(this, "仅调整目标值\n确认后才会发送", 10.5f, Ui.DIM);
        valueHint.setGravity(Gravity.RIGHT);
        valueHint.setLineSpacing(Ui.dp(this, 2), 1f);
        valueRow.addView(valueHint);
        current.addView(valueRow);

        currentBar = Ui.seek(this);
        currentBar.setEnabled(false);
        current.addView(currentBar, Ui.withTop(Ui.matchWrap(), this, 11));
        tvSliderValue = Ui.text(this, "当前选择  — A", 17f, Ui.LIME, true);
        tvSliderValue.setGravity(Gravity.CENTER);
        current.addView(tvSliderValue, Ui.withTop(Ui.matchWrap(), this, 2));
        tvSliderRange = Ui.text(this, "范围 40–85 A", 10.5f, Ui.DIM);
        current.addView(tvSliderRange, Ui.withTop(Ui.matchWrap(), this, 2));

        btnApplyCurrent = Ui.button(this, "写入并回读", Ui.PRIMARY);
        current.addView(btnApplyCurrent, Ui.withTop(Ui.matchWrap(), this, 14));
        TextView currentNote = Ui.text(this,
                "写入前会确认并显示旧值 → 新值。写入后重新读取同一寄存器；回读不一致时会明确提示，不会把 ACK 当作成功。",
                10.5f, Ui.DIM);
        currentNote.setLineSpacing(Ui.dp(this, 2), 1.05f);
        current.addView(currentNote, Ui.withTop(Ui.matchWrap(), this, 11));
        content.addView(current, Ui.withTop(Ui.matchWrap(), this, 12));

        
        LinearLayout nitro = Ui.card(this);
        LinearLayout nitroTitle = Ui.row(this);
        nitroTitle.addView(Ui.text(this, "赛道氮气（官方 Mz3）", 15.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nitroTitle.addView(Ui.badge(this, "写前确认 · 写后回读", Ui.WARN));
        nitro.addView(nitroTitle);
        TextView nitroEn = Ui.text(this, "NITRO  /  GEAR X1·X2  /  LIGHT EFFECT  /  FL-APL", 9.5f, Ui.MUTED, true);
        nitroEn.setLetterSpacing(0.06f);
        nitro.addView(nitroEn, Ui.withTop(Ui.wrapWrap(), this, 5));
        nitro.addView(Ui.divider(this, 12, 12));
        TextView nitroNote = Ui.text(this,
                "适用于 Mz3 30 / Mz3 30 闪骑（官方 Mz3 系列共用动态配置）。"
                        + "仪表氮气模式=rCTLBool bit13；玩家模式氮气加速=rGearData1/2 的 32 字节 gear 块 offset 28；"
                        + "氮气灯效请使用 设置 → 仪表氮气灯效 / DIS 恢复。"
                        + "需要车辆蓝牙连接并完成认证，且仅在封闭赛道/授权场地使用。",
                10.5f, Ui.DIM);
        nitroNote.setLineSpacing(Ui.dp(this, 2), 1.05f);
        nitro.addView(nitroNote, Ui.withTop(Ui.matchWrap(), this, 8));

        tvNitroCtl = addNitroState(nitro, "仪表氮气模式");
        tvNitroX1 = addNitroState(nitro, "玩家模式 X1 · 氮气加速");
        tvNitroX2 = addNitroState(nitro, "玩家模式 X2 · 氮气加速");

        btnReadNitro = Ui.button(this, "读取当前氮气状态", Ui.SECONDARY);
        nitro.addView(btnReadNitro, Ui.withTop(Ui.matchWrap(), this, 12));

        LinearLayout nitroOnRow = Ui.row(this);
        btnNitroX1On = Ui.button(this, "一键开启 X1", Ui.PRIMARY);
        btnNitroX1On.setTag("nitro");
        nitroOnRow.addView(btnNitroX1On, Ui.weightWrap(1f));
        btnNitroX2On = Ui.button(this, "一键开启 X2", Ui.PRIMARY);
        LinearLayout.LayoutParams nitroX2OnLp = Ui.weightWrap(1f);
        nitroX2OnLp.leftMargin = Ui.dp(this, 7);
        nitroOnRow.addView(btnNitroX2On, nitroX2OnLp);
        nitro.addView(nitroOnRow, Ui.withTop(Ui.matchWrap(), this, 8));

        LinearLayout nitroOffRow = Ui.row(this);
        btnNitroX1Off = Ui.button(this, "关闭 X1 氮气", Ui.QUIET);
        nitroOffRow.addView(btnNitroX1Off, Ui.weightWrap(1f));
        btnNitroX2Off = Ui.button(this, "关闭 X2 氮气", Ui.QUIET);
        LinearLayout.LayoutParams nitroX2OffLp = Ui.weightWrap(1f);
        nitroX2OffLp.leftMargin = Ui.dp(this, 7);
        nitroOffRow.addView(btnNitroX2Off, nitroX2OffLp);
        nitro.addView(nitroOffRow, Ui.withTop(Ui.matchWrap(), this, 8));

        TextView nitroFooter = Ui.text(this,
                "“一键开启” = 仪表氮气模式置位 → 选定的玩家模式 X1/X2 氮气加速置 1；"
                        + "每一步写入后都回读同一字段。任何一步未确认会立即停止并提示，不会把 ACK 当作成功。",
                10.5f, Ui.DIM);
        nitroFooter.setLineSpacing(Ui.dp(this, 2), 1.05f);
        nitro.addView(nitroFooter, Ui.withTop(Ui.matchWrap(), this, 11));
        content.addView(nitro, Ui.withTop(Ui.matchWrap(), this, 12));

        TextView footer = Ui.text(this,
                "仅用于本人或已获明确授权的车辆调试。更改控制器参数可能导致过热、损坏或失控；请先确认车型、固件、电池与线束的额定值。",
                10f, Ui.DIM);
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(Ui.dp(this, 2), 1.08f);
        content.addView(footer, Ui.withTop(Ui.matchWrap(), this, 18));

        btnScan.setOnClickListener(v -> scanRequested());
        btnReconnect.setOnClickListener(v -> {
            if (lastDevice != null && session == null) connectTo(lastDevice, lastName);
        });
        btnDisconnect.setOnClickListener(v -> {
            if (session != null) session.close("已断开连接");
        });
        btnRefresh.setOnClickListener(v -> {
            if (session != null && session.isReady()) {
                BleLog.add("ACTION", "refresh telemetry requested");
                session.refreshAll();
            }
        });
        btnApplyCurrent.setOnClickListener(v -> confirmCurrentWrite());
        btnReadNitro.setOnClickListener(v -> {
            if (session != null && session.isReady() && !session.isNitroBusy()) {
                BleLog.add("ACTION", "nitro state read requested; model=" + settings.getModel().label);
                session.readNitroState();
            }
        });
        btnNitroX1On.setOnClickListener(v -> confirmNitroTrack(1, true));
        btnNitroX2On.setOnClickListener(v -> confirmNitroTrack(2, true));
        btnNitroX1Off.setOnClickListener(v -> confirmNitroTrack(1, false));
        btnNitroX2Off.setOnClickListener(v -> confirmNitroTrack(2, false));
        currentBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (syncingBar) return;
                targetAmps = 40 + progress;
                setCurrentDisplays(targetAmps, true);
                refreshApplyState();
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private TextView addNitroState(LinearLayout parent, String label) {
        LinearLayout row = Ui.row(this);
        row.addView(Ui.text(this, label, 12f, Ui.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView value = Ui.text(this, "未读取", 12f, Ui.DIM, true);
        row.addView(value);
        parent.addView(row, Ui.withTop(Ui.matchWrap(), this, 8));
        return value;
    }

    private TextView addMetric(LinearLayout parent, String label, String initial, float leftMarginDp, float weight) {
        LinearLayout tile = Ui.tile(this);
        tile.addView(Ui.text(this, label, 10.5f, Ui.MUTED));
        TextView value = Ui.text(this, initial, 18f, Ui.TEXT, true);
        value.setLetterSpacing(-0.02f);
        tile.addView(value, Ui.withTop(Ui.wrapWrap(), this, 7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        lp.leftMargin = Ui.dp(this, leftMarginDp);
        parent.addView(tile, lp);
        return value;
    }

    private void renderModelAndKey() {
        VehicleModel model = settings.getModel();
        tvModel.setText(model.label);
        if (KeyVault.has()) {
            tvKeyNote.setText("自定义密钥已载入本次运行 · 不会保存到本机");
        } else {
            tvKeyNote.setText("未设置自定义密钥 · 连接时请在 60 秒内按车端配对键");
        }
    }

    private void renderSession() {
        VehicleSession active = session;
        if (active == null) {
            tvConnectionBadge.setText("未连接");
            tvConnectionBadge.setTextColor(Ui.MUTED);
            tvVoltage.setText("— V");
            tvBattery.setText("— %");
            tvCurrent.setText("— A");
            cancelCurrentValueAnimation();
            displayedTargetAmps = -1;
            tvTargetCurrent.setText("— A");
            tvSliderValue.setText("当前选择  — A");
            tvSliderRange.setText("范围 40–85 A");
            syncingBar = true;
            currentBar.setEnabled(false);
            syncingBar = false;
            targetAmps = null;
            Ui.enableButton(btnRefresh, false);
            Ui.enableButton(btnApplyCurrent, false);
            Ui.enableButton(btnDisconnect, false);
            Ui.enableButton(btnScan, !scanning);
            Ui.enableButton(btnReconnect, lastDevice != null && !scanning);
            renderNitroState(null);
            return;
        }

        boolean ready = active.isReady();
        tvStatus.setText(active.getMessage());
        if (ready) {
            tvConnectionBadge.setText("已连接");
            tvConnectionBadge.setTextColor(Ui.ACCENT);
        } else if (active.getMessage().contains("配对键")) {
            tvConnectionBadge.setText("等待按键");
            tvConnectionBadge.setTextColor(Ui.WARN);
        } else {
            tvConnectionBadge.setText("连接中");
            tvConnectionBadge.setTextColor(Ui.WARN);
        }

        tvVoltage.setText(formatVoltage(active.getVolts()));
        tvBattery.setText(formatBattery(active.getBattery()));
        tvCurrent.setText(active.getAmps() == null ? "— A" : active.getAmps() + " A");

        Ui.enableButton(btnScan, false);
        Ui.enableButton(btnReconnect, false);
        Ui.enableButton(btnDisconnect, true);
        Ui.enableButton(btnRefresh, ready);
        renderNitroState(active);
        Ui.enableButton(btnReadNitro, ready);
        Ui.enableButton(btnNitroX1On, ready);
        Ui.enableButton(btnNitroX2On, ready);
        Ui.enableButton(btnNitroX1Off, ready);
        Ui.enableButton(btnNitroX2Off, ready);
        if (ready) updateCurrentEditor(active);
        else {
            targetAmps = null;
            cancelCurrentValueAnimation();
            displayedTargetAmps = -1;
            tvTargetCurrent.setText("— A");
            tvSliderValue.setText("当前选择  — A");
            syncingBar = true;
            currentBar.setEnabled(false);
            syncingBar = false;
            Ui.enableButton(btnApplyCurrent, false);
        }
    }

    private void renderNitroState(VehicleSession active) {
        if (active == null) {
            setNitroValue(tvNitroCtl, null);
            setNitroValue(tvNitroX1, null);
            setNitroValue(tvNitroX2, null);
            Ui.enableButton(btnReadNitro, false);
            Ui.enableButton(btnNitroX1On, false);
            Ui.enableButton(btnNitroX2On, false);
            Ui.enableButton(btnNitroX1Off, false);
            Ui.enableButton(btnNitroX2Off, false);
            return;
        }
        setNitroValue(tvNitroCtl, active.getNitroCtlOn());
        setNitroValue(tvNitroX1, active.getNitroGearOn(1));
        setNitroValue(tvNitroX2, active.getNitroGearOn(2));
    }

    private static void setNitroValue(TextView view, Boolean on) {
        if (view == null) return;
        if (on == null) {
            view.setText("未读取");
            view.setTextColor(Ui.DIM);
        } else {
            view.setText(on ? "已开启" : "已关闭");
            view.setTextColor(on ? Ui.LIME : Ui.MUTED);
        }
    }

    private void updateCurrentEditor(VehicleSession active) {
        Integer amps = active.getAmps();
        int allowedMax = settings.isHighCurrentEnabled()
                ? CurrentRegister.BASIC_MAX : CurrentRegister.VERIFIED_MAX;
        syncingBar = true;
        currentBar.setMax(allowedMax - CurrentRegister.VERIFIED_MIN);
        tvSliderRange.setText("范围 40–" + allowedMax + " A"
                + (allowedMax == CurrentRegister.BASIC_MAX ? " · 高级范围已开启" : " · 公开验证区间"));
        if (amps == null) {
            targetAmps = null;
            cancelCurrentValueAnimation();
            displayedTargetAmps = -1;
            tvTargetCurrent.setText("— A");
            tvSliderValue.setText("当前选择  — A");
            currentBar.setEnabled(false);
            syncingBar = false;
            Ui.enableButton(btnApplyCurrent, false);
            return;
        }
        currentBar.setEnabled(true);
        targetAmps = amps;
        int progress = SettingsStore.clamp(amps, CurrentRegister.VERIFIED_MIN, allowedMax)
                - CurrentRegister.VERIFIED_MIN;
        currentBar.setProgress(progress);
        setCurrentDisplays(amps, false);
        syncingBar = false;
        refreshApplyState();
    }

    private void cancelCurrentValueAnimation() {
        if (currentValueAnimator != null) {
            currentValueAnimator.cancel();
            currentValueAnimator = null;
        }
    }

    private void setCurrentDisplays(int amps, boolean animate) {
        cancelCurrentValueAnimation();
        if (!animate || displayedTargetAmps < 0 || displayedTargetAmps == amps) {
            updateCurrentDisplays(amps);
            return;
        }
        ValueAnimator animator = ValueAnimator.ofInt(displayedTargetAmps, amps);
        animator.setDuration(160L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> updateCurrentDisplays((Integer) a.getAnimatedValue()));
        currentValueAnimator = animator;
        animator.start();
        tvSliderValue.animate().cancel();
        tvSliderValue.setScaleX(1.07f);
        tvSliderValue.setScaleY(1.07f);
        tvSliderValue.animate().scaleX(1f).scaleY(1f).setDuration(190L).start();
    }

    private void updateCurrentDisplays(int amps) {
        displayedTargetAmps = amps;
        tvTargetCurrent.setText(amps + " A");
        tvSliderValue.setText("当前选择  " + amps + " A");
    }

    private void refreshApplyState() {
        VehicleSession active = session;
        int allowedMax = settings.isHighCurrentEnabled()
                ? CurrentRegister.BASIC_MAX : CurrentRegister.VERIFIED_MAX;
        boolean can = active != null && active.isReady() && targetAmps != null
                && active.getAmps() != null && targetAmps != active.getAmps()
                && targetAmps >= CurrentRegister.VERIFIED_MIN && targetAmps <= allowedMax;
        Ui.enableButton(btnApplyCurrent, can);
        if (active != null && active.isReady() && active.getAmps() != null
                && active.getAmps() > allowedMax) {
            tvSliderRange.setText("当前读数高于已启用上限 " + allowedMax + " A · 可在设置中开启高级范围");
        }
    }

    private static String formatVoltage(Integer raw) {
        if (raw == null || raw <= 0 || raw > 20000) return "— V";
        return String.format(Locale.US, "%.2f V", raw / 100.0);
    }

    private static String formatBattery(Integer raw) {
        if (raw == null || raw < 0 || raw > 100) return "— %";
        return raw + " %";
    }

    private void scanRequested() {
        if (session != null) return;
        if (!hasBlePermissions()) {
            BleLog.add("PERMISSIONS", "requesting BLUETOOTH_SCAN + BLUETOOTH_CONNECT (or location on old Android)");
            pendingScanAfterPermission = true;
            requestBlePermissions();
            return;
        }
        startScan();
    }

    private boolean hasBlePermissions() {
        if (Build.VERSION.SDK_INT >= 31) {
            return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                    && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
        }
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestBlePermissions() {
        if (Build.VERSION.SDK_INT >= 31) {
            requestPermissions(new String[] {
                    Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT
            }, REQUEST_BLE_PERMISSIONS);
        } else {
            requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_BLE_PERMISSIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_BLE_PERMISSIONS) return;
        boolean allGranted = grantResults.length > 0;
        for (int result : grantResults) {
            if (result != PackageManager.PERMISSION_GRANTED) allGranted = false;
        }
        BleLog.add("PERMISSIONS", allGranted ? "granted by user" : "denied by user");
        if (allGranted && pendingScanAfterPermission) {
            pendingScanAfterPermission = false;
            startScan();
        } else if (!allGranted) {
            pendingScanAfterPermission = false;
            tvStatus.setText("需要蓝牙权限才能扫描车辆。可在系统设置中授予“附近的设备”权限。");
        }
    }

    private void startScan() {
        if (destroyed || session != null) return;
        if (bluetoothAdapter == null) {
            BleLog.add("SCAN_FAILED", "no BluetoothAdapter");
            tvStatus.setText("此设备不支持蓝牙，无法连接车辆");
            return;
        }
        if (!bluetoothAdapter.isEnabled()) {
            BleLog.add("SCAN_FAILED", "Bluetooth is disabled");
            tvStatus.setText("请先开启系统蓝牙，再点击“扫描车辆”");
            return;
        }
        if (Build.VERSION.SDK_INT < 31) {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            boolean enabled = lm != null && (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                    || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER));
            if (!enabled) {
                BleLog.add("SCAN_FAILED", "location services disabled on Android < 12");
                tvStatus.setText("Android 11 及以下扫描需要开启系统定位，请打开定位后再试");
                return;
            }
        }
        try {
            leScanner = bluetoothAdapter.getBluetoothLeScanner();
        } catch (SecurityException e) {
            BleLog.add("SCAN_FAILED", "getBluetoothLeScanner: " + e.getMessage());
            tvStatus.setText("请授予蓝牙权限后再试");
            return;
        }
        if (leScanner == null) {
            BleLog.add("SCAN_FAILED", "getBluetoothLeScanner returned null");
            tvStatus.setText("蓝牙扫描不可用，请确认系统蓝牙已开启");
            return;
        }
        stopScan(false);
        seenDevices.clear();
        loggedScanAddresses.clear();
        deviceList.removeAllViews();
        tvDeviceHint = Ui.text(this, "扫描中… 请靠近并唤醒车辆", 11f, Ui.DIM);
        deviceList.addView(tvDeviceHint);
        scanning = true;
        BleLog.add("SCAN_START", "durationMs=" + SCAN_MILLIS + "; mode=LOW_LATENCY; filter=none");
        tvStatus.setText("正在扫描车辆 · 12 秒");
        renderSession();
        try {
            leScanner.startScan(null,
                    new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                    scanCallback);
            handler.postDelayed(scanTimeout, SCAN_MILLIS);
        } catch (SecurityException e) {
            BleLog.add("SCAN_FAILED", "startScan SecurityException: " + e.getMessage());
            stopScan(false);
            tvStatus.setText("请授予蓝牙权限后再试");
        } catch (IllegalStateException e) {
            BleLog.add("SCAN_FAILED", "startScan IllegalStateException: " + e.getMessage());
            stopScan(false);
            tvStatus.setText("无法开始扫描，请确认系统蓝牙已开启");
        }
    }

    private void stopScan(boolean updateText) {
        handler.removeCallbacks(scanTimeout);
        if (!scanning) return;
        scanning = false;
        BleLog.add("SCAN_STOP", "visibleVehicles=" + seenDevices.size()
                + "; loggedHits=" + loggedScanAddresses.size());
        try {
            if (leScanner != null) leScanner.stopScan(scanCallback);
        } catch (Exception ignored) {
        }
        leScanner = null;
        if (!destroyed) {
            if (updateText) {
                tvStatus.setText(seenDevices.isEmpty()
                        ? "扫描结束，未发现车辆。请确认车辆已唤醒并在附近后重试"
                        : "发现 " + seenDevices.size() + " 辆车辆 · 点击序列号连接");
            }
            renderSession();
        }
    }

    private void showDeviceRow(BluetoothDevice device, String name) {
        if (tvDeviceHint != null && deviceList.indexOfChild(tvDeviceHint) >= 0) {
            deviceList.removeView(tvDeviceHint);
        }
        LinearLayout row = Ui.tile(this);
        
        
        
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = Ui.matchWrap();
        rowLp.topMargin = Ui.dp(this, 8);
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout labels = Ui.column(this);
        TextView sn = Ui.text(this, name, 14f, Ui.TEXT, true);
        sn.setTypeface(Typeface.MONOSPACE);
        labels.addView(sn);
        String address = device.getAddress() == null ? "" : device.getAddress();
        labels.addView(Ui.text(this, "BLE  ·  " + address, 9.5f, Ui.DIM),
                Ui.withTop(Ui.wrapWrap(), this, 5));
        row.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView connectLabel = Ui.text(this, "连接  →", 12f, Ui.ACCENT, true);
        connectLabel.setPadding(Ui.dp(this, 10), 0, 0, 0);
        row.addView(connectLabel);
        row.setOnClickListener(v -> connectTo(device, name));
        deviceList.addView(row, rowLp);
        row.setAlpha(0f);
        row.setTranslationY(Ui.dp(this, 8));
        row.animate().alpha(1f).translationY(0f).setDuration(220L)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    private void connectTo(BluetoothDevice device, String name) {
        if (session != null || device == null || name == null) return;
        stopScan(false);
        lastDevice = device;
        lastName = name;
        lastSessionMessage = null;
        BleLog.add("CONNECT_REQUEST", "name=" + name + "; address="
                + (device.getAddress() == null ? "?" : device.getAddress()) + "; transport=LE");
        deviceList.removeAllViews();
        GattTransport transport = new GattTransport(this, device);
        VehicleSession created = new VehicleSession(name, KeyVault.getBytes(),
                transport, new MainTimer(), this);
        session = created;
        SessionHolder.set(created);
        renderSession();
        created.connect();
    }

    private void confirmCurrentWrite() {
        if (!IntegrityGuard.isTrustedRun(this)) {
            if (session != null) session.close("完整性校验失败");
            showIntegrityFailure();
            return;
        }
        VehicleSession active = session;
        if (active == null || !active.isReady() || targetAmps == null || active.getAmps() == null) return;
        final int oldValue = active.getAmps();
        final int newValue = targetAmps;
        if (newValue == oldValue) return;
        int allowedMax = settings.isHighCurrentEnabled()
                ? CurrentRegister.BASIC_MAX : CurrentRegister.VERIFIED_MAX;
        if (newValue > allowedMax) {
            tvStatus.setText("当前上限超出已启用范围，请先到设置中确认");
            return;
        }
        BleLog.add("ACTION", "write confirmation requested; old=" + oldValue
                + "; target=" + newValue + "; model=" + settings.getModel().label);
        String message = "车型档案：" + settings.getModel().label
                + "\n\n控制器电流上限\n" + oldValue + " A  →  " + newValue + " A"
                + "\n\n发送后会重新读取同一寄存器并比较回读值；ACK 不算成功。";
        if (newValue > CurrentRegister.VERIFIED_MAX) {
            message += "\n\n86–120 A 不属于公开项目验证区间。请确认电池、线束与控制器能够承受后再继续。";
            Dialogs.confirmChecked(this, "确认写入高电流上限", message, "写入并回读", true,
                    "我已核对电池、线束及控制器的额定值，并了解热风险", () -> {
                        if (session != null) {
                            BleLog.add("ACTION", "confirmed write; old=" + oldValue
                                    + "; target=" + newValue);
                            session.applyCurrent(newValue);
                        }
                    });
        } else {
            Dialogs.confirm(this, "确认写入控制器", message, "写入并回读", true, () -> {
                if (session != null) {
                    BleLog.add("ACTION", "confirmed write; old=" + oldValue
                            + "; target=" + newValue);
                    session.applyCurrent(newValue);
                }
            });
        }
    }

    private void confirmNitroTrack(int mode, boolean on) {
        if (!IntegrityGuard.isTrustedRun(this)) {
            if (session != null) session.close("完整性校验失败");
            showIntegrityFailure();
            return;
        }
        VehicleSession active = session;
        if (active == null || !active.isReady() || active.isNitroBusy()) return;
        BleLog.add("ACTION", "nitro confirm requested; mode=X" + mode + "; on=" + on
                + "; model=" + settings.getModel().label);
        String message = "车型档案：" + settings.getModel().label
                + "\n\n将" + (on ? "开启" : "关闭") + "官方 Mz3 氮气设置："
                + "\n• 仪表氮气模式（DIS）：rCTLBool bit13（0x2000）"
                + (on ? " 置 1" : " 清 0")
                + "\n• 玩家模式 X" + mode + " 氮气加速：rGearData" + mode
                + " offset 28–29 " + (on ? "→ 01 00" : "→ 00 00")
                + "\n• 氮气灯效（紫灯爆闪，FL-APL）："
                + (on ? "08000800" : "08000000")
                + "\n\n流程：先读旧值 → 按需写入 → 每一步回读同一字段。"
                + "回读不一致会立即停止并提示。"
                + "\n需要官方 App 能力开关可见且车辆已蓝牙连接；仅限本人车辆、封闭赛道/授权场地使用。";
        Dialogs.confirmChecked(this, "确认写入赛道氮气设置", message, "写入并回读", true,
                "我确认这是本人车辆、仅供封闭赛道使用，并已核对仪表氮气、玩家模式与灯光效果", () -> {
                    VehicleSession current = session;
                    if (current != null && current.isReady() && !current.isNitroBusy()) {
                        BleLog.add("ACTION", "nitro confirmed; mode=X" + mode + "; on=" + on);
                        current.applyTrackNitro(mode, on);
                    }
                });
    }

    @Override
    public void onSessionUpdate(VehicleSession updated) {
        if (destroyed || updated != session) return;
        String message = updated.getMessage();
        if (message != null && !message.equals(lastSessionMessage)) {
            lastSessionMessage = message;
            BleLog.add("SESSION", message);
        }
        runOnUiThread(() -> {
            if (!destroyed && updated == session) renderSession();
        });
    }

    @Override
    public void onSessionClosed(String message) {
        BleLog.add("SESSION_CLOSED", message == null ? "" : message);
        lastSessionMessage = null;
        runOnUiThread(() -> {
            if (destroyed) return;
            if (session != null) SessionHolder.clear(session);
            session = null;
            tvStatus.setText(message);
            renderSession();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!IntegrityGuard.isTrustedRun(this)) {
            if (session != null) session.close("完整性校验失败");
            showIntegrityFailure();
            return;
        }
        renderModelAndKey();
        if (session != null && session.isReady()) updateCurrentEditor(session);
        renderSession();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        cancelCurrentValueAnimation();
        handler.removeCallbacks(scanTimeout);
        if (scanning) {
            scanning = false;
            try {
                if (leScanner != null) leScanner.stopScan(scanCallback);
            } catch (Exception ignored) {
            }
            leScanner = null;
        }
        VehicleSession old = session;
        SessionHolder.clear(old);
        session = null;
        if (old != null) old.close("已断开连接");
        super.onDestroy();
    }
}
