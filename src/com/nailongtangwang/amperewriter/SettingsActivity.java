package com.nailongtangwang.amperewriter;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.nailongtangwang.amperewriter.data.KeyVault;
import com.nailongtangwang.amperewriter.data.SettingsStore;
import com.nailongtangwang.amperewriter.data.VehicleModel;
import com.nailongtangwang.amperewriter.ui.Dialogs;
import com.nailongtangwang.amperewriter.ui.Ui;





public final class SettingsActivity extends Activity {
    private SettingsStore settings;
    private TextView[] modelButtons;
    private TextView tvModelHint;

    private CheckBox cbHigh;
    private EditText etKey;
    private TextView tvKeyStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.styleActivityWindow(this);
        settings = new SettingsStore(this);
        buildUi();
        renderModel();
        renderKeyStatus();
    }

    private void buildUi() {
        LinearLayout content = Ui.screen(this);

        LinearLayout top = Ui.row(this);
        TextView back = Ui.compact(Ui.button(this, "‹ 返回", Ui.QUIET));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(Ui.badge(this, "SETTINGS", Ui.MUTED));
        content.addView(top, Ui.matchWrap());

        LinearLayout header = Ui.header(this, "设置", "MODEL  /  CONTROL DATA  /  SAFETY");
        content.addView(header, Ui.withTop(Ui.matchWrap(), this, 16));

        
        LinearLayout modelCard = Ui.card(this);
        modelCard.addView(cardTitle("车型档案", "VEHICLE PROFILE"));
        modelCard.addView(Ui.divider(this, 12, 12));
        LinearLayout modelRow = Ui.row(this);
        modelButtons = new TextView[VehicleModel.values().length];
        for (int i = 0; i < modelButtons.length; i++) {
            VehicleModel model = VehicleModel.values()[i];
            TextView button = Ui.button(this, model.label, Ui.SECONDARY);
            button.setTag(model);
            button.setOnClickListener(v -> selectModel((VehicleModel) v.getTag()));
            LinearLayout.LayoutParams lp = Ui.weightWrap(1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 8);
            modelRow.addView(button, lp);
            modelButtons[i] = button;
        }
        modelCard.addView(modelRow);
        tvModelHint = Ui.text(this, "", 11f, Ui.MUTED);
        tvModelHint.setLineSpacing(Ui.dp(this, 2), 1.06f);
        modelCard.addView(tvModelHint, Ui.withTop(Ui.matchWrap(), this, 11));
        content.addView(modelCard, Ui.withTop(Ui.matchWrap(), this, 20));

        
        LinearLayout flashCard = Ui.card(this);
        LinearLayout flashTitle = Ui.row(this);
        flashTitle.addView(Ui.text(this, "控制器固件", 15.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        flashTitle.addView(Ui.badge(this, "高危", Ui.WARN));
        flashCard.addView(flashTitle);
        TextView flashEn = Ui.text(this, "CONTROLLER FLASH  /  CUSTOM BIN  /  USE AT YOUR OWN RISK", 9.5f, Ui.MUTED, true);
        flashEn.setLetterSpacing(0.12f);
        flashCard.addView(flashEn, Ui.withTop(Ui.wrapWrap(), this, 5));
        flashCard.addView(Ui.divider(this, 12, 11));
        TextView flashNote = Ui.text(this,
                "可导入自定义 .bin，按官方 IAP 流程二次确认后写入电机控制器。未确认固件可能变砖；仅限本人车辆/封闭赛道，未实车验证。",
                11.5f, Ui.SOFT_TEXT);
        flashNote.setLineSpacing(Ui.dp(this, 2), 1.08f);
        flashCard.addView(flashNote);
        TextView flashEntry = Ui.button(this, "进入控制器刷写（高危）", Ui.DANGER_BUTTON);
        flashEntry.setOnClickListener(v -> startActivity(new Intent(this, FlashActivity.class)));
        flashCard.addView(flashEntry, Ui.withTop(Ui.matchWrap(), this, 12));
        content.addView(flashCard, Ui.withTop(Ui.matchWrap(), this, 12));

        
        LinearLayout dashCard = Ui.card(this);
        LinearLayout dashTitle = Ui.row(this);
        dashTitle.addView(Ui.text(this, "仪表氮气灯效 / DIS 恢复", 15.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        dashTitle.addView(Ui.badge(this, "实验", Ui.WARN));
        dashCard.addView(dashTitle);
        TextView dashEn = Ui.text(this, "DASHBOARD LIGHT  /  DIS IAP  /  EXPERIMENTAL", 9.5f, Ui.MUTED, true);
        dashEn.setLetterSpacing(0.12f);
        dashCard.addView(dashEn, Ui.withTop(Ui.wrapWrap(), this, 5));
        dashCard.addView(Ui.divider(this, 12, 11));
        TextView dashNote = Ui.text(this,
                "MZ3 30 专用：写入峰值90%功率触发的氮气灯效仪表固件，或 NinebotDebug 的 DIS 原厂恢复。"
                        + "灯效底包来自 NinebotDebug PR #181，MZ3 30 未实车验证；仅限封闭场地，务必保留恢复路径。",
                11.5f, Ui.SOFT_TEXT);
        dashNote.setLineSpacing(Ui.dp(this, 2), 1.08f);
        dashCard.addView(dashNote);
        TextView dashEntry = Ui.button(this, "进入仪表灯效 / DIS 恢复", Ui.DANGER_BUTTON);
        dashEntry.setOnClickListener(v -> startActivity(new Intent(this, DashboardFirmwareActivity.class)));
        dashCard.addView(dashEntry, Ui.withTop(Ui.matchWrap(), this, 12));
        content.addView(dashCard, Ui.withTop(Ui.matchWrap(), this, 12));

        
        LinearLayout safetyCard = Ui.card(this);
        safetyCard.addView(cardTitle("电流写入安全范围", "CURRENT ENVELOPE"));
        safetyCard.addView(Ui.divider(this, 12, 12));
        TextView rangeA = Ui.text(this, "公开验证区间    40–85 A", 12f, Ui.ACCENT, true);
        safetyCard.addView(rangeA);
        safetyCard.addView(Ui.text(this, "RideCurrent 参考项目仅验证了 40–85 A 的界面可选范围；这仍不代表每辆车都支持整个区间。",
                11f, Ui.MUTED), Ui.withTop(Ui.matchWrap(), this, 5));
        safetyCard.addView(Ui.divider(this, 11, 2));
        cbHigh = Ui.check(this, "允许在主页选择 86–120 A 目标值");
        cbHigh.setChecked(settings.isHighCurrentEnabled());
        cbHigh.setOnCheckedChangeListener((button, checked) -> {
            if (checked && !settings.isHighCurrentEnabled()) {
                button.setChecked(false);
                Dialogs.confirmChecked(this, "开启高电流范围", 
                        "86–120 A 不属于 RideCurrent 的公开验证区间，沿用旧版界面范围不代表车辆、电池或线束支持。\n\n开启后，每次写入仍会显示确认页，并在发送后重新读取核对。",
                        "我已了解，开启", true,
                        "我已核对电池、线束和控制器的额定值，并了解热风险", () -> {
                            settings.setHighCurrentEnabled(true);
                            cbHigh.setChecked(true);
                        });
            } else if (!checked) {
                settings.setHighCurrentEnabled(false);
            }
        });
        safetyCard.addView(cbHigh, Ui.withTop(Ui.matchWrap(), this, 2));
        safetyCard.addView(Ui.text(this,
                "原厂控制器写入存在热失控、控制器或线束损坏的风险。仅在你有权调试的车辆上使用；写入后务必回读并以实车状态确认。",
                11f, Ui.MUTED), Ui.withTop(Ui.matchWrap(), this, 4));
        content.addView(safetyCard, Ui.withTop(Ui.matchWrap(), this, 12));

        
        LinearLayout keyCard = Ui.card(this);
        LinearLayout keyTitle = Ui.row(this);
        keyTitle.addView(Ui.text(this, "配对密钥（可选）", 15.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        keyTitle.addView(Ui.badge(this, "仅内存", Ui.MUTED));
        keyCard.addView(keyTitle);
        TextView keyEn = Ui.text(this, "NINEBOT ENC2  /  SESSION KEY", 9.5f, Ui.MUTED, true);
        keyEn.setLetterSpacing(0.12f);
        keyCard.addView(keyEn, Ui.withTop(Ui.wrapWrap(), this, 5));
        keyCard.addView(Ui.divider(this, 12, 11));
        TextView keyHelp = Ui.text(this,
                "留空：连接时在 60 秒内按车端配对键。\n填入 32 或 64 位十六进制字符：下次连接使用自定义密钥。",
                11.5f, Ui.SOFT_TEXT);
        keyHelp.setLineSpacing(Ui.dp(this, 2), 1.08f);
        keyCard.addView(keyHelp);
        etKey = Ui.input(this, "输入 32 或 64 位十六进制密钥");
        etKey.setSaveEnabled(false);
        etKey.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        keyCard.addView(etKey, Ui.withTop(Ui.matchWrap(), this, 11));
        LinearLayout keyButtons = Ui.row(this);
        TextView useKey = Ui.button(this, "载入密钥", Ui.SECONDARY);
        useKey.setOnClickListener(v -> {
            String value = etKey.getText().toString().trim();
            if (KeyVault.set(value)) {
                etKey.setText("");
                renderKeyStatus();
                Toast.makeText(this, "已载入本次运行的配对密钥", Toast.LENGTH_SHORT).show();
            } else {
                tvKeyStatus.setText("格式不符：需要 32 或 64 位十六进制字符（0–9、a–f）");
                tvKeyStatus.setTextColor(Ui.DANGER);
            }
        });
        keyButtons.addView(useKey, Ui.weightWrap(1f));
        TextView clearKey = Ui.button(this, "清除", Ui.QUIET);
        LinearLayout.LayoutParams clearLp = Ui.weightWrap(1f);
        clearLp.leftMargin = Ui.dp(this, 8);
        clearKey.setOnClickListener(v -> {
            KeyVault.clear();
            etKey.setText("");
            renderKeyStatus();
        });
        keyButtons.addView(clearKey, clearLp);
        keyCard.addView(keyButtons, Ui.withTop(Ui.matchWrap(), this, 11));
        tvKeyStatus = Ui.text(this, "", 11f, Ui.MUTED);
        tvKeyStatus.setLineSpacing(Ui.dp(this, 2), 1.05f);
        keyCard.addView(tvKeyStatus, Ui.withTop(Ui.matchWrap(), this, 10));
        keyCard.addView(Ui.text(this,
                "密钥不会写入 SharedPreferences 或日志；退出应用进程后清除，需要时重新输入。",
                10.5f, Ui.DIM), Ui.withTop(Ui.matchWrap(), this, 5));
        content.addView(keyCard, Ui.withTop(Ui.matchWrap(), this, 12));

        TextView footer = Ui.text(this,
                "协议参考：RideCurrent（Apache-2.0）· NinebotDebug（MIT）。仅可写公开的控制器电流寄存器 0xA6；所有写入都先确认并回读核对。",
                10f, Ui.DIM);
        footer.setLineSpacing(Ui.dp(this, 2), 1.08f);
        content.addView(footer, Ui.withTop(Ui.matchWrap(), this, 16));
    }

    private LinearLayout cardTitle(String title, String english) {
        LinearLayout titleRow = Ui.row(this);
        titleRow.addView(Ui.text(this, title, 15.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView en = Ui.text(this, english, 9.5f, Ui.MUTED, true);
        en.setLetterSpacing(0.10f);
        titleRow.addView(en);
        return titleRow;
    }

    private void selectModel(VehicleModel model) {
        settings.setModel(model);
        renderModel();
    }

    private void renderModel() {
        VehicleModel selected = settings.getModel();
        for (TextView button : modelButtons) {
            VehicleModel model = (VehicleModel) button.getTag();
            boolean active = model == selected;
            button.setTextColor(active ? Color.rgb(12, 32, 27) : Ui.TEXT);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(Ui.dp(this, 999));
            bg.setColor(active ? Ui.ACCENT : 0x22FFFFFF);
            if (!active) bg.setStroke(Math.max(1, Ui.dp(this, 1)), 0x46FFFFFF);
            button.setBackground(bg);
        }
        tvModelHint.setText(selected.hint
                + "。车型只用于本机档案与写入前确认；连接时会核对所选 14 位序列号，不能代替控制器固件兼容性校验。");
    }

    private void renderKeyStatus() {
        boolean has = KeyVault.has();
        tvKeyStatus.setText(has
                ? "已载入自定义密钥 · 仅本次运行有效"
                : "尚未载入 · 连接时将使用车端按键配对");
        tvKeyStatus.setTextColor(has ? Ui.ACCENT : Ui.MUTED);
    }
}
