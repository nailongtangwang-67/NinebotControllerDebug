package com.nailongtangwang.amperewriter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nailongtangwang.amperewriter.ble.BleLog;
import com.nailongtangwang.amperewriter.data.AppMeta;
import com.nailongtangwang.amperewriter.security.IntegrityGuard;
import com.nailongtangwang.amperewriter.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;


public final class BleLogActivity extends Activity {
    private static final String[] FILTER_VALUES = {"ALL", "SCAN", "GATT", "DATA", "SESSION"};
    private static final String[] FILTER_LABELS = {"全部", "扫描", "GATT", "数据", "会话"};

    private TextView tvSummary;
    private TextView tvLog;
    private TextView tvExportStatus;
    private TextView btnShare;
    private TextView[] filterButtons;
    private String filter = "ALL";
    private String lastExportUri;
    private String lastExportName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!IntegrityGuard.isTrustedRun(this)) {
            Toast.makeText(this, "完整性校验失败，日志页面已关闭", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        Ui.styleActivityWindow(this);
        BleLog.init(this);
        buildUi();
        refreshLog();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!IntegrityGuard.isTrustedRun(this)) {
            finish();
            return;
        }
        refreshLog();
    }

    private void buildUi() {
        LinearLayout content = Ui.screen(this);

        LinearLayout top = Ui.row(this);
        TextView back = Ui.compact(Ui.button(this, "‹ 返回", Ui.QUIET));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(Ui.badge(this, "BLE LOG", Ui.MUTED));
        content.addView(top, Ui.matchWrap());

        content.addView(Ui.header(this, "蓝牙日志", "DIAGNOSTIC  /  RAW GATT + SESSION"),
                Ui.withTop(Ui.matchWrap(), this, 16));
        TextView intro = Ui.text(this,
                "记录扫描广播、GATT 服务/特征、CCCD、原始 TX/RX 十六进制、认证与写入会话状态。"
                        + "日志在应用私有目录以 AES-256-GCM 加密保存最近 4000 条；导出 JSON 包含全部。",
                11.5f, Ui.SOFT_TEXT);
        intro.setLineSpacing(Ui.dp(this, 2), 1.08f);
        content.addView(intro, Ui.withTop(Ui.matchWrap(), this, 12));

        LinearLayout controls = Ui.card(this);
        tvSummary = Ui.text(this, "读取日志中…", 12f, Ui.ACCENT, true);
        controls.addView(tvSummary);
        controls.addView(Ui.divider(this, 11, 8));

        LinearLayout row1 = Ui.row(this);
        TextView refresh = Ui.button(this, "刷新", Ui.SECONDARY);
        refresh.setOnClickListener(v -> refreshLog());
        row1.addView(refresh, Ui.weightWrap(1f));
        TextView export = Ui.button(this, "导出 JSON", Ui.PRIMARY);
        LinearLayout.LayoutParams exportLp = Ui.weightWrap(1f);
        exportLp.leftMargin = Ui.dp(this, 8);
        export.setOnClickListener(v -> exportLog());
        row1.addView(export, exportLp);
        controls.addView(row1, Ui.matchWrap());

        LinearLayout row2 = Ui.row(this);
        btnShare = Ui.button(this, "分享最近导出", Ui.SECONDARY);
        btnShare.setOnClickListener(v -> shareLastExport());
        Ui.enableButton(btnShare, false);
        row2.addView(btnShare, Ui.weightWrap(1.2f));
        TextView clear = Ui.button(this, "清空日志", Ui.QUIET);
        LinearLayout.LayoutParams clearLp = Ui.weightWrap(1f);
        clearLp.leftMargin = Ui.dp(this, 8);
        clear.setOnClickListener(v -> confirmClear());
        row2.addView(clear, clearLp);
        controls.addView(row2, Ui.withTop(Ui.matchWrap(), this, 8));

        tvExportStatus = Ui.text(this, "导出位置：下载/NinebotBleLogs", 10.5f, Ui.DIM);
        controls.addView(tvExportStatus, Ui.withTop(Ui.matchWrap(), this, 10));
        TextView privacy = Ui.text(this,
                "日志包含车辆序列号、BLE 地址和原始数据；仅用于调试，请勿公开发布。",
                10.5f, Ui.DIM);
        privacy.setLineSpacing(Ui.dp(this, 2), 1.05f);
        controls.addView(privacy, Ui.withTop(Ui.matchWrap(), this, 5));
        content.addView(controls, Ui.withTop(Ui.matchWrap(), this, 12));

        LinearLayout filters = Ui.row(this);
        filterButtons = new TextView[FILTER_LABELS.length];
        for (int i = 0; i < FILTER_LABELS.length; i++) {
            final String value = FILTER_VALUES[i];
            TextView button = Ui.compact(Ui.button(this, FILTER_LABELS[i], Ui.QUIET));
            button.setTextSize(11f);
            button.setOnClickListener(v -> selectFilter(value));
            LinearLayout.LayoutParams lp = Ui.weightWrap(1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            filters.addView(button, lp);
            filterButtons[i] = button;
        }
        content.addView(filters, Ui.withTop(Ui.matchWrap(), this, 12));

        LinearLayout logCard = Ui.card(this);
        tvLog = Ui.text(this, "暂无日志", 10.5f, Ui.SOFT_TEXT);
        tvLog.setTypeface(Typeface.MONOSPACE);
        tvLog.setLineSpacing(Ui.dp(this, 2), 1.08f);
        tvLog.setTextIsSelectable(true);
        logCard.addView(tvLog, Ui.matchWrap());
        content.addView(logCard, Ui.withTop(Ui.matchWrap(), this, 10));

        selectFilter("ALL");
    }

    private void selectFilter(String value) {
        filter = value;
        for (int i = 0; i < FILTER_VALUES.length; i++) {
            boolean selected = value.equals(FILTER_VALUES[i]);
            filterButtons[i].setTextColor(selected ? Ui.ACCENT : Ui.SOFT_TEXT);
            filterButtons[i].setTypeface(selected ? Ui.medium() : Ui.regular());
        }
        refreshLog();
    }

    private boolean matches(BleLog.Entry entry) {
        if ("ALL".equals(filter)) return true;
        String t = entry.type == null ? "" : entry.type;
        switch (filter) {
            case "SCAN":
                return t.startsWith("SCAN") || t.startsWith("PERMISSION");
            case "GATT":
                return t.startsWith("GATT") || t.startsWith("MTU") || t.startsWith("SERVICE")
                        || t.startsWith("CHARACTERISTIC") || t.startsWith("DESCRIPTOR")
                        || t.startsWith("CCCD") || t.startsWith("DISCOVER");
            case "DATA":
                return t.equals("TX") || t.equals("RX") || t.equals("TX_RESULT")
                        || t.equals("RX_PLAIN");
            case "SESSION":
                return t.startsWith("SESSION") || t.startsWith("ACTION") || t.startsWith("APP")
                        || t.startsWith("LOG");
            default:
                return true;
        }
    }

    private void refreshLog() {
        List<BleLog.Entry> all = BleLog.snapshot();
        List<BleLog.Entry> visible = new ArrayList<>();
        for (BleLog.Entry e : all) {
            if (matches(e)) visible.add(e);
        }
        StringBuilder summary = new StringBuilder();
        summary.append("共 ").append(all.size()).append(" 条 · 当前显示 ").append(visible.size()).append(" 条");
        if (BleLog.droppedCount() > 0) {
            summary.append(" · 已滚动丢弃 ").append(BleLog.droppedCount()).append(" 条早期日志");
        }
        if (BleLog.corruptCount() > 0) {
            summary.append(" · 无法解密 ").append(BleLog.corruptCount()).append(" 行");
        }
        tvSummary.setText(summary.toString());

        int limit = 600;
        int start = Math.max(0, visible.size() - limit);
        StringBuilder sb = new StringBuilder();
        if (start > 0) {
            sb.append("仅显示最后 ").append(visible.size() - start)
                    .append(" 条；导出 JSON 包含全部 ").append(all.size()).append(" 条。\n\n");
        }
        if (visible.isEmpty()) {
            sb.append("当前筛选暂无日志。返回主页发起扫描或连接后会记录。\n");
        } else {
            for (int i = start; i < visible.size(); i++) {
                sb.append(visible.get(i).toDisplayLine()).append('\n');
            }
        }
        tvLog.setText(sb.toString());
        if (lastExportName != null) {
            tvExportStatus.setText("最近导出：" + lastExportName + " · 下载/NinebotBleLogs");
        }
    }

    private void exportLog() {
        try {
            List<BleLog.Entry> all = BleLog.snapshot();
            JSONObject root = new JSONObject();
            root.put("schema", "ninebot-ble-log-v1");
            root.put("appLabel", "九号控制器调试");
            root.put("appVersion", AppMeta.VERSION_NAME);
            root.put("appVersionCode", AppMeta.VERSION_CODE);
            root.put("package", getPackageName());
            root.put("exportedAt", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US)
                    .format(new Date()));
            root.put("androidSdk", Build.VERSION.SDK_INT);
            root.put("deviceManufacturer", Build.MANUFACTURER);
            root.put("deviceModel", Build.MODEL);
            root.put("totalEvents", all.size());
            root.put("droppedEvents", BleLog.droppedCount());
            root.put("hashAlgorithm", "SHA-256");
            root.put("hashChainStart", "GENESIS");
            root.put("signerSha256", IntegrityGuard.EXPECTED_SIGNER_SHA256);
            root.put("logStorageEncryption", "AES-256-GCM");
            root.put("note", "Raw BLE diagnostic log. Contains vehicle serials and BLE addresses.");
            JSONArray events = new JSONArray();
            String chain = "GENESIS";
            for (BleLog.Entry e : all) {
                JSONObject item = new JSONObject();
                item.put("seq", e.seq);
                item.put("elapsedMs", e.elapsedMs);
                item.put("time", e.time);
                item.put("type", e.type);
                item.put("message", e.message);
                String material = chain + "\n" + e.seq + "|" + e.elapsedMs + "|"
                        + e.time + "|" + e.type + "|" + e.message;
                chain = IntegrityGuard.sha256Hex(material.getBytes(StandardCharsets.UTF_8));
                item.put("sha256Chain", chain);
                events.put(item);
            }
            root.put("events", events);
            root.put("sha256Chain", chain);
            byte[] bytes = root.toString(2).getBytes(StandardCharsets.UTF_8);
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String filename = "ninebot_ble_log_" + stamp + ".json";
            String location;
            Uri uri = null;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, filename);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                values.put(MediaStore.Downloads.RELATIVE_PATH,
                        Environment.DIRECTORY_DOWNLOADS + "/NinebotBleLogs");
                values.put(MediaStore.Downloads.IS_PENDING, 1);
                uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) throw new IllegalStateException("MediaStore insert returned null");
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) throw new IllegalStateException("openOutputStream returned null");
                try {
                    os.write(bytes);
                    os.flush();
                } finally {
                    os.close();
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.Downloads.IS_PENDING, 0);
                getContentResolver().update(uri, done, null, null);
                location = "下载/NinebotBleLogs/" + filename;
            } else {
                File base = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (base == null) base = getFilesDir();
                File dir = new File(base, "NinebotBleLogs");
                if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cannot create log dir");
                File out = new File(dir, filename);
                FileOutputStream os = new FileOutputStream(out);
                try {
                    os.write(bytes);
                    os.flush();
                } finally {
                    os.close();
                }
                location = out.getAbsolutePath();
            }
            lastExportUri = uri == null ? null : uri.toString();
            lastExportName = filename;
            Ui.enableButton(btnShare, uri != null);
            tvExportStatus.setText("最近导出：" + filename + " · " + location);
            tvExportStatus.append(" · sha256 " + IntegrityGuard.sha256Hex(bytes).substring(0, 16) + "…");
            BleLog.add("LOG_EXPORT", "file=" + filename + "; events=" + all.size() + "; bytes=" + bytes.length);
            Toast.makeText(this, "已导出 " + filename, Toast.LENGTH_LONG).show();
            refreshLog();
        } catch (Exception e) {
            BleLog.add("LOG_ERROR", "export failed: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            Toast.makeText(this, "导出失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            refreshLog();
        }
    }

    private void shareLastExport() {
        if (lastExportUri == null) {
            Toast.makeText(this, "请先导出日志", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/json");
            send.putExtra(Intent.EXTRA_STREAM, Uri.parse(lastExportUri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "分享蓝牙日志"));
        } catch (Exception e) {
            Toast.makeText(this, "分享失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("清空蓝牙日志")
                .setMessage("将删除应用内保存的全部蓝牙诊断日志，此操作不可撤销。")
                .setPositiveButton("清空", (dialog, which) -> {
                    BleLog.clear();
                    lastExportUri = null;
                    lastExportName = null;
                    Ui.enableButton(btnShare, false);
                    tvExportStatus.setText("导出位置：下载/NinebotBleLogs");
                    refreshLog();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
