package com.nailongtangwang.amperewriter;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nailongtangwang.amperewriter.data.AppMeta;
import com.nailongtangwang.amperewriter.ui.Ui;


public final class AboutActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.styleActivityWindow(this);
        buildUi();
    }

    private void buildUi() {
        LinearLayout content = Ui.screen(this);

        LinearLayout top = Ui.row(this);
        TextView back = Ui.compact(Ui.button(this, "‹ 返回", Ui.QUIET));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(Ui.badge(this, "ABOUT", Ui.MUTED));
        content.addView(top, Ui.matchWrap());

        content.addView(Ui.header(this, "关于", "PROFILE  /  TRACK EDITION"),
                Ui.withTop(Ui.matchWrap(), this, 16));

        
        LinearLayout profile = Ui.card(this);
        profile.setPadding(Ui.dp(this, 19), Ui.dp(this, 21), Ui.dp(this, 19), Ui.dp(this, 21));
        LinearLayout identity = Ui.column(this);
        float nameSize = AppMeta.PROFILE_NAME.length() > 12 ? 20f : 24f;
        TextView name = Ui.text(this, AppMeta.PROFILE_NAME, nameSize, Ui.TEXT, true);
        name.setMaxLines(2);
        name.setLetterSpacing(-0.02f);
        identity.addView(name);
        identity.addView(Ui.text(this, "ID  ·  " + AppMeta.PROFILE_ID, 12.5f, Ui.ACCENT, true),
                Ui.withTop(Ui.wrapWrap(), this, 7));
        TextView today = Ui.text(this, "今天  ·  " + AppMeta.DATE, 11.5f, Ui.MUTED, true);
        today.setLetterSpacing(0.04f);
        identity.addView(today, Ui.withTop(Ui.wrapWrap(), this, 12));
        TextView buildBadge = Ui.badge(this, "TRACK BUILD", Ui.LIME);
        identity.addView(buildBadge, Ui.withTop(Ui.wrapWrap(), this, 12));
        profile.addView(identity);
        content.addView(profile, Ui.withTop(Ui.matchWrap(), this, 21));

        
        TextView appLabel = Ui.sectionLabel(this, "应用信息", "APPLICATION");
        content.addView(appLabel, Ui.withTop(Ui.matchWrap(), this, 21));
        LinearLayout appInfo = Ui.card(this);
        appInfo.setPadding(Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 4));
        addInfoRow(appInfo, "日期", AppMeta.DATE, false);
        addInfoRow(appInfo, "包名", AppMeta.PACKAGE_NAME, true);
        addInfoRow(appInfo, "版本", AppMeta.VERSION_NAME + " (" + AppMeta.VERSION_CODE + ")", false);
        addInfoRow(appInfo, "编译时间", AppMeta.BUILD_TIME, false);
        addInfoRow(appInfo, "平台", AppMeta.PLATFORM, false);
        addInfoRow(appInfo, "开发者", AppMeta.DEVELOPER, false, true);
        content.addView(appInfo, Ui.withTop(Ui.matchWrap(), this, 9));

        
        TextView legalLabel = Ui.sectionLabel(this, "使用说明", "NOTICE");
        content.addView(legalLabel, Ui.withTop(Ui.matchWrap(), this, 19));
        LinearLayout legal = Ui.card(this);
        addNoticeLine(legal, "只需蓝牙权限", "应用不申请联网、存储、电话、悬浮窗或安装包权限。");
        addNoticeLine(legal, "仅限授权车辆", "请在本人所有或已获明确授权的车辆上使用，并遵守所在场地规定。");
        addNoticeLine(legal, "写入有风险", "控制器参数修改可能导致过热、损坏或失控；视频中的改版固件参数仅作演示，请勿照搬。");
        content.addView(legal, Ui.withTop(Ui.matchWrap(), this, 9));

        TextView footer = Ui.text(this,
                "奶龙糖王 [不吃香菜原装版] · 独立调试构建 · 与九号公司无任何关联",
                10.5f, Ui.DIM);
        footer.setGravity(Gravity.CENTER);
        content.addView(footer, Ui.withTop(Ui.matchWrap(), this, 19));
    }

    private void addInfoRow(LinearLayout parent, String label, String value, boolean mono) {
        addInfoRow(parent, label, value, mono, false);
    }

    private void addInfoRow(LinearLayout parent, String label, String value, boolean mono, boolean last) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        row.addView(Ui.text(this, label, 12f, Ui.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView tv = Ui.text(this, value, 12f, Ui.TEXT, true);
        if (mono) tv.setTypeface(Typeface.MONOSPACE);
        tv.setGravity(Gravity.RIGHT);
        row.addView(tv);
        parent.addView(row, Ui.matchWrap());
        if (!last) parent.addView(Ui.divider(this, 0, 0));
    }

    private void addNoticeLine(LinearLayout parent, String heading, String body) {
        if (parent.getChildCount() > 0) parent.addView(Ui.divider(this, 0, 0));
        TextView h = Ui.text(this, heading, 12.5f, Ui.SOFT_TEXT, true);
        parent.addView(h, Ui.withTop(Ui.matchWrap(), this, 13));
        TextView b = Ui.text(this, body, 11.5f, Ui.MUTED);
        b.setLineSpacing(Ui.dp(this, 2), 1.08f);
        parent.addView(b, Ui.withTop(Ui.matchWrap(), this, 5));
    }
}
