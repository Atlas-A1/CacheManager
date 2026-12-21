package com.app.cachemanager;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Self-contained settings screen: language, live monitoring, safe mode and about.
 *
 * <p>Owns its view hierarchy and checked-state syncing; the activity only handles the
 * resulting actions (language change, watch toggle, safe-mode toggle, back).</p>
 */
final class SettingsPanel {
    interface Listener {
        void onClose();

        void onLanguage(String code);

        void onWatchToggle(boolean enable);

        void onSafeToggle(boolean enabled);
    }

    private static final int MP = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WC = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Activity activity;
    private final Listener listener;
    private final FrameLayout root;

    private LinearLayout langArRow, langEnRow;
    private TextView langArCheck, langEnCheck;
    private CheckBox watchCheck, safeCheck;
    private TextView rootValue;

    private boolean syncing = false;
    private boolean open = false;

    SettingsPanel(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        this.root = build();
    }

    View view() {
        return root;
    }

    boolean isOpen() {
        return open;
    }

    void open(boolean rootGranted) {
        updateState(rootGranted);
        Object tag = root.getTag();
        if (tag instanceof ScrollView) ((ScrollView) tag).scrollTo(0, 0);
        open = true;
        root.setVisibility(View.VISIBLE);
    }

    void close() {
        open = false;
        root.setVisibility(View.GONE);
    }

    void updateState(boolean rootGranted) {
        boolean ar = !Loc.isEnglish(activity);
        styleLanguageRow(langArRow, langArCheck, ar);
        styleLanguageRow(langEnRow, langEnCheck, !ar);
        syncCheck(safeCheck, Prefs.isSafeMode(activity));
        syncCheck(watchCheck, Prefs.isWatchEnabled(activity));
        if (rootValue != null) {
            rootValue.setText(rootGranted ? activity.getString(R.string.settings_root_ok) : activity.getString(R.string.settings_root_no));
            rootValue.setTextColor(rootGranted ? Ui.GREEN : Ui.RED);
        }
    }

    void syncWatch(boolean enabled) {
        syncCheck(watchCheck, enabled);
    }

    void syncSafe(boolean enabled) {
        syncCheck(safeCheck, enabled);
    }

    private FrameLayout build() {
        FrameLayout wrap = new FrameLayout(activity);
        wrap.setBackgroundColor(Ui.BG);
        wrap.setElevation(Ui.dp(activity, 20));
        wrap.setClickable(true);
        wrap.setVisibility(View.GONE);

        View aurora = new View(activity);
        aurora.setBackground(new AuroraDrawable(activity));
        wrap.addView(aurora, new FrameLayout.LayoutParams(MP, MP));

        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setFitsSystemWindows(true);
        wrap.addView(col, new FrameLayout.LayoutParams(MP, MP));

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12), Ui.dp(activity, 16), Ui.dp(activity, 8));
        ImageView back = Ui.iconButton(activity, R.drawable.ic_back, Ui.TEXT, 40, 20);
        back.setContentDescription(activity.getString(R.string.back));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onClose();
            }
        });
        header.addView(back, new LinearLayout.LayoutParams(Ui.dp(activity, 40), Ui.dp(activity, 40)));
        TextView title = Ui.text(activity, activity.getString(R.string.settings_title), 21f, Ui.TEXT, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, WC, 1f);
        tlp.setMarginStart(Ui.dp(activity, 12));
        header.addView(title, tlp);
        col.addView(header, new LinearLayout.LayoutParams(MP, WC));

        ScrollView sv = new ScrollView(activity);
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 6), Ui.dp(activity, 14), Ui.dp(activity, 24));
        sv.addView(body, new ScrollView.LayoutParams(MP, WC));
        col.addView(sv, new LinearLayout.LayoutParams(MP, 0, 1f));

        // ----- language card -----
        LinearLayout langCard = settingsCard();
        langCard.addView(Ui.text(activity, activity.getString(R.string.settings_language_section), 15f, Ui.TEXT, true));
        langCard.addView(Ui.text(activity, activity.getString(R.string.settings_language_desc), 12f, Ui.MUTED, false),
                marginLp(MP, WC, Ui.dp(activity, 2), 0, 0, Ui.dp(activity, 10)));
        langArRow = buildLanguageRow(Loc.AR, activity.getString(R.string.lang_arabic),
                activity.getString(R.string.lang_arabic_desc), true);
        langCard.addView(langArRow, new LinearLayout.LayoutParams(MP, WC));
        langEnRow = buildLanguageRow(Loc.EN, activity.getString(R.string.lang_english),
                activity.getString(R.string.lang_english_desc), false);
        langCard.addView(langEnRow, marginLp(MP, WC, Ui.dp(activity, 8), 0, 0, 0));
        body.addView(langCard);

        // ----- clearing & monitoring card -----
        LinearLayout behaviorCard = settingsCard();
        behaviorCard.addView(Ui.text(activity, activity.getString(R.string.settings_behavior_section), 15f, Ui.TEXT, true));
        watchCheck = new CheckBox(activity);
        watchCheck.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (syncing) return;
                listener.onWatchToggle(isChecked);
            }
        });
        LinearLayout watchRow = buildToggleRow(activity.getString(R.string.settings_watch_title),
                activity.getString(R.string.settings_watch_desc), watchCheck);
        behaviorCard.addView(watchRow, marginLp(MP, WC, Ui.dp(activity, 10), 0, 0, 0));

        safeCheck = new CheckBox(activity);
        safeCheck.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (syncing) return;
                listener.onSafeToggle(isChecked);
            }
        });
        LinearLayout safeRow = buildToggleRow(activity.getString(R.string.settings_safe_title),
                activity.getString(R.string.settings_safe_desc, CleanEngine.SAFE_SET.size()), safeCheck);
        behaviorCard.addView(safeRow, marginLp(MP, WC, Ui.dp(activity, 8), 0, 0, 0));
        body.addView(behaviorCard);

        // ----- about card -----
        LinearLayout aboutCard = settingsCard();
        aboutCard.addView(Ui.text(activity, activity.getString(R.string.settings_about_section), 15f, Ui.TEXT, true));
        String version = "";
        try {
            version = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (Throwable ignored) {
        }
        if (version == null) version = "";
        aboutCard.addView(buildInfoRow(activity.getString(R.string.settings_version), version, Ui.TEXT),
                marginLp(MP, WC, Ui.dp(activity, 6), 0, 0, 0));
        aboutCard.addView(buildInfoRow(activity.getString(R.string.settings_package), activity.getPackageName(), Ui.TEXT));
        LinearLayout rootRow = buildInfoRow(activity.getString(R.string.settings_root_status), "", Ui.GREEN);
        rootValue = (TextView) rootRow.getChildAt(1);
        aboutCard.addView(rootRow);
        aboutCard.addView(Ui.text(activity, activity.getString(R.string.settings_about_desc), 12f, Ui.MUTED, false),
                marginLp(MP, WC, Ui.dp(activity, 10), 0, 0, 0));
        body.addView(aboutCard);

        wrap.setTag(sv);
        return wrap;
    }

    private LinearLayout settingsCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 16), Ui.dp(activity, 16), Ui.dp(activity, 16));
        card.setBackground(Ui.glass(activity, 20));
        card.setLayoutParams(marginLp(MP, WC, Ui.dp(activity, 12), 0, 0, 0));
        return card;
    }

    private LinearLayout buildLanguageRow(final String code, String name, String desc, boolean arabicRow) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 11), Ui.dp(activity, 12), Ui.dp(activity, 11));
        row.setBackground(Ui.glassSoft(activity, 14));

        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        int align = Loc.isEnglish(activity) ? Gravity.LEFT : Gravity.RIGHT;
        TextView langName = Ui.text(activity, name, 15f, Ui.TEXT, true);
        langName.setGravity(align);
        TextView langDesc = Ui.text(activity, desc, 12f, Ui.MUTED, false);
        langDesc.setGravity(align);
        col.addView(langName);
        col.addView(langDesc, marginLp(WC, WC, Ui.dp(activity, 2), 0, 0, 0));
        row.addView(col, new LinearLayout.LayoutParams(0, WC, 1f));

        TextView check = Ui.text(activity, "○", 19f, Ui.MUTED, true);
        if (arabicRow) langArCheck = check;
        else langEnCheck = check;
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(WC, WC);
        clp.setMarginStart(Ui.dp(activity, 10));
        row.addView(check, clp);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onLanguage(code);
            }
        });
        return row;
    }

    private LinearLayout buildToggleRow(String title, String desc, final CheckBox check) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 10), Ui.dp(activity, 12), Ui.dp(activity, 10));
        row.setBackground(Ui.glassSoft(activity, 14));

        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(activity, title, 14f, Ui.TEXT, true));
        col.addView(Ui.text(activity, desc, 12f, Ui.MUTED, false),
                marginLp(WC, WC, Ui.dp(activity, 2), 0, 0, 0));
        row.addView(col, new LinearLayout.LayoutParams(0, WC, 1f));

        check.setButtonTintList(ColorStateList.valueOf(Ui.ACCENT));
        check.setClickable(false);
        check.setFocusable(false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(WC, WC);
        clp.setMarginStart(Ui.dp(activity, 10));
        row.addView(check, clp);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                check.setChecked(!check.isChecked());
            }
        });
        return row;
    }

    private LinearLayout buildInfoRow(String label, String value, int valueColor) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(activity, 7), 0, Ui.dp(activity, 7));
        row.addView(Ui.text(activity, label, 13f, Ui.MUTED, false), new LinearLayout.LayoutParams(0, WC, 1f));
        TextView v = Ui.text(activity, value, 12f, valueColor, true);
        v.setGravity(Gravity.END);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(WC, WC);
        vlp.setMarginStart(Ui.dp(activity, 10));
        row.addView(v, vlp);
        return row;
    }

    private void syncCheck(CheckBox cb, boolean checked) {
        if (cb == null || cb.isChecked() == checked) return;
        syncing = true;
        cb.setChecked(checked);
        syncing = false;
    }

    private void styleLanguageRow(LinearLayout row, TextView check, boolean selected) {
        if (row == null || check == null) return;
        if (selected) {
            row.setBackground(Ui.glassSelected(activity, 14));
            check.setText("●");
            check.setTextColor(Ui.ACCENT);
        } else {
            row.setBackground(Ui.glassSoft(activity, 14));
            check.setText("○");
            check.setTextColor(Ui.MUTED);
        }
    }

    private LinearLayout.LayoutParams marginLp(int w, int h, int top, int start, int end, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        if (top != 0) p.topMargin = top;
        if (bottom != 0) p.bottomMargin = bottom;
        if (start != 0) p.setMarginStart(start);
        if (end != 0) p.setMarginEnd(end);
        return p;
    }
}
