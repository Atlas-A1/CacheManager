package com.app.cachemanager;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

/**
 * Builds the dashboard view tree (top bar, hero gauge, banners, stats grid,
 * list container and selection bar) and reports user actions through {@link Listener}.
 * State, filtering and selection logic stay in the activity.
 */
final class DashboardBuilder {
    interface Listener {
        void onSettingsClick();

        void onRefreshClick();

        void onSearchChanged(String query);

        void onSortClick();

        void onSafeToggleClick();

        void onClearAllClick();

        void onRootRetryClick();

        void onNewSelectClick();

        void onNewDismissClick();

        void onSelectAllClick();

        void onClearSelectedClick();

        void onCancelSelectionClick();
    }

    static final class Views {
        FrameLayout root;
        FrameLayout listWrap;
        ListView listView;
        View listHeader;
        View sectionRow;
        SplitPane split;
        LinearLayout selectedPane;
        LinearLayout selectedHeader;
        TextView selectedTitle;
        ListView selectedList;
        EditText searchBox;
        ImageView refreshBtn;
        TextView sortBtn;
        TextView heroValue, heroPct, heroSub, legCache, legUsed, legFree;
        RingGauge ringGauge;
        StorageBar storageBar;
        TextView statTotal, statSystem, statUser, statDisabled;
        LinearLayout rootBanner;
        TextView rootBannerSub;
        TextView clearAllBtn, safeToggle;
        LinearLayout newBanner;
        TextView newBannerTitle, newBannerSub, newBannerSelect, newBannerDismiss;
        TextView sectionTitle, selectAllBtn, emptyFooter;
        LinearLayout bottomBar;
        TextView bottomAction, bottomCancel;
    }

    private static final int MP = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WC = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Activity activity;
    private final Listener listener;
    private final Views views = new Views();

    DashboardBuilder(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
    }

    Views build() {
        FrameLayout root = new FrameLayout(activity);
        views.root = root;
        root.setBackground(new AuroraDrawable(activity));
        root.setLayoutDirection(Loc.isEnglish(activity) ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setFitsSystemWindows(true);
        root.addView(content, new FrameLayout.LayoutParams(MP, MP));

        // ----- top bar: logo, title, settings and refresh in one row -----
        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 10), Ui.dp(activity, 16), Ui.dp(activity, 2));

        LogoView logo = new LogoView(activity);
        top.addView(logo, new LinearLayout.LayoutParams(Ui.dp(activity, 34), Ui.dp(activity, 34)));

        LinearLayout titleCol = new LinearLayout(activity);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColLp = new LinearLayout.LayoutParams(0, WC, 1f);
        titleColLp.setMarginStart(Ui.dp(activity, 10));
        titleColLp.setMarginEnd(Ui.dp(activity, 6));
        top.addView(titleCol, titleColLp);

        TextView title = Ui.text(activity, activity.getString(R.string.app_name), 16.5f, Ui.TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(title, new LinearLayout.LayoutParams(MP, WC));

        TextView subtitle = Ui.text(activity, activity.getString(R.string.subtitle), 10f, Ui.MUTED, false);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(subtitle, marginLp(MP, WC, Ui.dp(activity, 1), 0, 0, 0));

        ImageView settingsBtn = Ui.iconButton(activity, R.drawable.ic_settings, Ui.MUTED, 36, 18);
        settingsBtn.setContentDescription(activity.getString(R.string.settings));
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onSettingsClick();
            }
        });
        top.addView(settingsBtn, new LinearLayout.LayoutParams(Ui.dp(activity, 36), Ui.dp(activity, 36)));

        ImageView refreshBtn = Ui.iconButton(activity, R.drawable.ic_refresh, Ui.ACCENT, 36, 18);
        views.refreshBtn = refreshBtn;
        refreshBtn.setContentDescription(activity.getString(R.string.refresh));
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onRefreshClick();
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(activity, 36), Ui.dp(activity, 36));
        rlp.setMarginStart(Ui.dp(activity, 6));
        top.addView(refreshBtn, rlp);
        content.addView(top, new LinearLayout.LayoutParams(MP, WC));

        // ----- search + sort in one row -----
        LinearLayout searchRow = new LinearLayout(activity);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 8), Ui.dp(activity, 16), Ui.dp(activity, 6));

        EditText searchBox = new EditText(activity);
        views.searchBox = searchBox;
        searchBox.setHint(activity.getString(R.string.search_hint));
        searchBox.setTextSize(14f);
        searchBox.setTextColor(Ui.TEXT);
        searchBox.setHintTextColor(Ui.MUTED);
        searchBox.setSingleLine(true);
        searchBox.setInputType(InputType.TYPE_CLASS_TEXT);
        searchBox.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchBox.setBackground(Ui.glassSoft(activity, 16));
        searchBox.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 10), Ui.dp(activity, 12), Ui.dp(activity, 10));
        Ui.tintCompound(searchBox, R.drawable.ic_search, Ui.MUTED);
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                listener.onSearchChanged(s == null ? "" : s.toString());
            }
        });
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, WC, 1f));

        TextView sortBtn = Ui.button(activity, activity.getString(R.string.sort_cache_short), 11f, Ui.ACCENT, Ui.CARD2, Ui.BORDER);
        views.sortBtn = sortBtn;
        sortBtn.setContentDescription(activity.getString(R.string.sort_cache));
        sortBtn.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 9), Ui.dp(activity, 10), Ui.dp(activity, 9));
        sortBtn.setBackground(Ui.pill(activity, Ui.CARD2, 0x332F4466));
        sortBtn.setSingleLine(true);
        Ui.tintCompound(sortBtn, R.drawable.ic_sort, Ui.ACCENT);
        sortBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onSortClick();
            }
        });
        LinearLayout.LayoutParams srp = new LinearLayout.LayoutParams(WC, WC);
        srp.setMarginStart(Ui.dp(activity, 8));
        searchRow.addView(sortBtn, srp);
        content.addView(searchRow, new LinearLayout.LayoutParams(MP, WC));

        // ----- list -----
        FrameLayout listWrap = new FrameLayout(activity);
        views.listWrap = listWrap;
        content.addView(listWrap, new LinearLayout.LayoutParams(MP, 0, 1f));

        ListView listView = new ListView(activity);
        views.listView = listView;
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setSelector(new ColorDrawable(0x00000000));
        listView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        listView.setClipToPadding(false);
        listView.setPadding(0, 0, 0, Ui.dp(activity, 10));
        listWrap.addView(listView, new FrameLayout.LayoutParams(MP, MP));

        TextView emptyFooter = Ui.text(activity, "", 13f, Ui.MUTED, false);
        views.emptyFooter = emptyFooter;
        emptyFooter.setGravity(Gravity.CENTER);
        emptyFooter.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 14), Ui.dp(activity, 20), Ui.dp(activity, 24));
        emptyFooter.setLineSpacing(0f, 1.3f);

        LinearLayout header = new LinearLayout(activity);
        views.listHeader = header;
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 6), Ui.dp(activity, 12), Ui.dp(activity, 2));
        header.addView(buildHeroCard());
        LinearLayout rootBanner = buildRootBanner();
        views.rootBanner = rootBanner;
        header.addView(rootBanner);
        header.addView(buildClearButton());
        TextView safeToggle = Ui.text(activity, "", 10.5f, Ui.GREEN, true);
        views.safeToggle = safeToggle;
        safeToggle.setGravity(Gravity.CENTER);
        safeToggle.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 7), Ui.dp(activity, 10), Ui.dp(activity, 7));
        safeToggle.setLayoutParams(marginLp(MP, WC, Ui.dp(activity, 6), 0, 0, 0));
        safeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onSafeToggleClick();
            }
        });
        header.addView(safeToggle);
        LinearLayout newBanner = buildNewBanner();
        views.newBanner = newBanner;
        header.addView(newBanner);
        header.addView(buildStatsGrid());
        header.addView(buildSectionRow());

        listView.addHeaderView(header, null, false);
        listView.addFooterView(emptyFooter, null, false);

        // ----- selected apps pane (overlay on the end half when selection exists) -----
        LinearLayout selectedPane = new LinearLayout(activity);
        views.selectedPane = selectedPane;
        selectedPane.setOrientation(LinearLayout.VERTICAL);
        selectedPane.setBackgroundColor(Ui.BG);
        selectedPane.setClickable(true);
        selectedPane.setVisibility(View.GONE);

        LinearLayout selectedHeader = new LinearLayout(activity);
        views.selectedHeader = selectedHeader;
        selectedHeader.setOrientation(LinearLayout.HORIZONTAL);
        selectedHeader.setGravity(Gravity.CENTER_VERTICAL);
        selectedHeader.setPaddingRelative(Ui.dp(activity, 5), Ui.dp(activity, 10),
                Ui.dp(activity, 12), Ui.dp(activity, 2));
        TextView selectedTitle = Ui.text(activity, "", 14.5f, Ui.ACCENT, true);
        views.selectedTitle = selectedTitle;
        selectedTitle.setSingleLine(true);
        selectedTitle.setEllipsize(TextUtils.TruncateAt.END);
        selectedHeader.addView(selectedTitle, new LinearLayout.LayoutParams(0, WC, 1f));
        selectedPane.addView(selectedHeader, new LinearLayout.LayoutParams(MP, WC));

        ListView selectedList = new ListView(activity);
        views.selectedList = selectedList;
        selectedList.setDivider(null);
        selectedList.setDividerHeight(0);
        selectedList.setSelector(new ColorDrawable(0x00000000));
        selectedList.setOverScrollMode(View.OVER_SCROLL_NEVER);
        selectedList.setClipToPadding(false);
        selectedList.setPadding(0, Ui.dp(activity, 2), 0, Ui.dp(activity, 10));
        selectedPane.addView(selectedList, new LinearLayout.LayoutParams(MP, 0, 1f));

        listWrap.addView(selectedPane, new FrameLayout.LayoutParams(0, 0, Gravity.END | Gravity.TOP));

        // ----- bottom selection bar -----
        LinearLayout bottomBar = new LinearLayout(activity);
        views.bottomBar = bottomBar;
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setVisibility(View.GONE);
        bottomBar.setPadding(Ui.dp(activity, 7), Ui.dp(activity, 7), Ui.dp(activity, 7), Ui.dp(activity, 7));
        bottomBar.setBackground(Ui.glass(activity, 22));
        bottomBar.setElevation(Ui.dp(activity, 8));
        TextView bottomAction = Ui.text(activity, activity.getString(R.string.clear_selected), 13.5f, 0xFFFFFFFF, true);
        views.bottomAction = bottomAction;
        bottomAction.setGravity(Gravity.CENTER);
        bottomAction.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 13), Ui.dp(activity, 14), Ui.dp(activity, 13));
        bottomAction.setBackground(Ui.gradientRound(Ui.RED_BTN, Ui.RED_BTN_DARK, Ui.dp(activity, 16)));
        Ui.tintCompound(bottomAction, R.drawable.ic_trash, 0xFFFFFFFF);
        bottomAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onClearSelectedClick();
            }
        });
        bottomBar.addView(bottomAction, new LinearLayout.LayoutParams(0, WC, 1f));
        TextView bottomCancel = Ui.button(activity, activity.getString(R.string.cancel), 12.5f, Ui.MUTED, Ui.CARD2, Ui.BORDER);
        views.bottomCancel = bottomCancel;
        bottomCancel.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 13), Ui.dp(activity, 16), Ui.dp(activity, 13));
        bottomCancel.setBackground(Ui.pill(activity, Ui.CARD2, 0x332F4466));
        bottomCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onCancelSelectionClick();
            }
        });
        LinearLayout.LayoutParams bclp = new LinearLayout.LayoutParams(WC, WC);
        bclp.setMarginStart(Ui.dp(activity, 8));
        bottomBar.addView(bottomCancel, bclp);
        LinearLayout.LayoutParams bblp = new LinearLayout.LayoutParams(MP, WC);
        bblp.setMargins(Ui.dp(activity, 14), 0, Ui.dp(activity, 14), Ui.dp(activity, 10));
        content.addView(bottomBar, bblp);

        views.split = new SplitPane(activity, listWrap, listView, header, views.sectionRow,
                selectedPane, selectedHeader, emptyFooter);
        return views;
    }

    private View buildHeroCard() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(activity, 12), Ui.dp(activity, 12), Ui.dp(activity, 12), Ui.dp(activity, 12));
        card.setBackground(Ui.glass(activity, 22));
        card.setElevation(Ui.dp(activity, 2));
        card.setLayoutParams(marginLp(MP, WC, Ui.dp(activity, 4), 0, 0, 0));

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(row, new LinearLayout.LayoutParams(MP, WC));

        FrameLayout ringWrap = new FrameLayout(activity);
        RingGauge ringGauge = new RingGauge(activity);
        views.ringGauge = ringGauge;
        FrameLayout.LayoutParams rgLp = new FrameLayout.LayoutParams(Ui.dp(activity, 116), Ui.dp(activity, 116));
        rgLp.gravity = Gravity.CENTER;
        ringWrap.addView(ringGauge, rgLp);

        LinearLayout center = new LinearLayout(activity);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        TextView heroValue = Ui.display(activity, "—", 19f, Ui.GOLD);
        views.heroValue = heroValue;
        heroValue.setGravity(Gravity.CENTER);
        heroValue.setSingleLine(true);
        TextView heroPct = Ui.text(activity, activity.getString(R.string.hero_center_pct, "—"), 8.5f, Ui.MUTED, false);
        views.heroPct = heroPct;
        heroPct.setGravity(Gravity.CENTER);
        heroPct.setSingleLine(true);
        center.addView(heroValue, new LinearLayout.LayoutParams(MP, WC));
        center.addView(heroPct, marginLp(MP, WC, Ui.dp(activity, 1), 0, 0, 0));
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(MP, WC);
        cLp.gravity = Gravity.CENTER;
        cLp.setMargins(Ui.dp(activity, 22), 0, Ui.dp(activity, 22), 0);
        ringWrap.addView(center, cLp);
        row.addView(ringWrap, new LinearLayout.LayoutParams(Ui.dp(activity, 116), Ui.dp(activity, 116)));

        LinearLayout info = new LinearLayout(activity);
        info.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, WC, 1f);
        ilp.setMarginStart(Ui.dp(activity, 12));
        row.addView(info, ilp);

        info.addView(Ui.text(activity, activity.getString(R.string.hero_total), 11f, Ui.MUTED, false),
                new LinearLayout.LayoutParams(MP, WC));

        TextView heroSub = Ui.text(activity, activity.getString(R.string.hero_loading), 10f, Ui.MUTED, false);
        views.heroSub = heroSub;
        heroSub.setMaxLines(2);
        info.addView(heroSub, marginLp(MP, WC, Ui.dp(activity, 1), 0, 0, 0));

        StorageBar storageBar = new StorageBar(activity);
        views.storageBar = storageBar;
        info.addView(storageBar, marginLp(MP, Ui.dp(activity, 7), Ui.dp(activity, 8), 0, 0, 0));

        LinearLayout legend = new LinearLayout(activity);
        legend.setOrientation(LinearLayout.VERTICAL);
        TextView legCache = Ui.text(activity, activity.getString(R.string.legend_cache, "—"), 10f, Ui.MUTED, false);
        TextView legUsed = Ui.text(activity, activity.getString(R.string.legend_used, "—", "—"), 10f, Ui.MUTED, false);
        TextView legFree = Ui.text(activity, activity.getString(R.string.legend_free, "—"), 10f, Ui.MUTED, false);
        views.legCache = legCache;
        views.legUsed = legUsed;
        views.legFree = legFree;
        legCache.setSingleLine(true);
        legUsed.setSingleLine(true);
        legFree.setSingleLine(true);
        addLegend(legend, Ui.GOLD, legCache);
        addLegend(legend, Ui.ACCENT2, legUsed);
        addLegend(legend, 0xFF334155, legFree);
        info.addView(legend, marginLp(MP, WC, Ui.dp(activity, 6), 0, 0, 0));
        return card;
    }

    private void addLegend(LinearLayout parent, int color, TextView label) {
        LinearLayout item = new LinearLayout(activity);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(activity);
        dot.setBackground(Ui.circle(color));
        item.addView(dot, new LinearLayout.LayoutParams(Ui.dp(activity, 6), Ui.dp(activity, 6)));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(WC, WC);
        tlp.setMarginStart(Ui.dp(activity, 5));
        item.addView(label, tlp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MP, WC);
        lp.topMargin = Ui.dp(activity, 3);
        parent.addView(item, lp);
    }

    private View buildStatsGrid() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        row.setLayoutParams(marginLp(MP, WC, Ui.dp(activity, 8), 0, 0, 0));
        views.statTotal = addStatTile(row, activity.getString(R.string.stat_total), Ui.GOLD, true);
        views.statSystem = addStatTile(row, activity.getString(R.string.stat_system), Ui.BLUE, false);
        views.statUser = addStatTile(row, activity.getString(R.string.stat_user), Ui.GREEN, false);
        views.statDisabled = addStatTile(row, activity.getString(R.string.stat_disabled), Ui.RED, false);
        return row;
    }

    private TextView addStatTile(LinearLayout row, String label, int color, boolean first) {
        LinearLayout tile = new LinearLayout(activity);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 6), Ui.dp(activity, 8), Ui.dp(activity, 6));
        tile.setBackground(Ui.glassSoft(activity, 16));
        tile.setElevation(Ui.dp(activity, 1));
        LinearLayout labelRow = new LinearLayout(activity);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(activity);
        dot.setBackground(Ui.circle(color));
        labelRow.addView(dot, new LinearLayout.LayoutParams(Ui.dp(activity, 5), Ui.dp(activity, 5)));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(WC, WC);
        llp.setMarginStart(Ui.dp(activity, 5));
        TextView labelView = Ui.text(activity, label, 9.5f, Ui.MUTED, false);
        labelView.setMaxLines(2);
        labelView.setLineSpacing(0f, 1f);
        labelRow.addView(labelView, llp);
        tile.addView(labelRow, new LinearLayout.LayoutParams(MP, WC));
        TextView val = Ui.display(activity, "—", 19f, color);
        val.setSingleLine(true);
        tile.addView(val, marginLp(WC, WC, Ui.dp(activity, 2), 0, 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(activity, 54), 1f);
        if (!first) lp.setMarginStart(Ui.dp(activity, 5));
        row.addView(tile, lp);
        return val;
    }

    private LinearLayout buildRootBanner() {
        LinearLayout b = new LinearLayout(activity);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 15), Ui.dp(activity, 16), Ui.dp(activity, 15));
        b.setBackground(Ui.glassDanger(activity, 18));
        b.setLayoutParams(marginLp(MP, WC, Ui.dp(activity, 12), 0, 0, 0));
        b.addView(Ui.text(activity, activity.getString(R.string.root_banner_title), 14f, Ui.RED, true));
        TextView rootBannerSub = Ui.text(activity, activity.getString(R.string.root_banner_sub), 12f, Ui.TEXT, false);
        views.rootBannerSub = rootBannerSub;
        b.addView(rootBannerSub, marginLp(MP, WC, Ui.dp(activity, 4), 0, 0, 0));
        TextView btn = Ui.button(activity, activity.getString(R.string.root_retry), 13f, Ui.TEXT, Ui.CARD2, Ui.BORDER);
        btn.setBackground(Ui.pill(activity, Ui.CARD2, 0x552F4466));
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onRootRetryClick();
            }
        });
        b.addView(btn, marginLp(MP, WC, Ui.dp(activity, 10), 0, 0, 0));
        b.setVisibility(View.GONE);
        return b;
    }

    private View buildClearButton() {
        TextView clearAllBtn = new TextView(activity);
        views.clearAllBtn = clearAllBtn;
        clearAllBtn.setText(activity.getString(R.string.clear_all));
        clearAllBtn.setTextSize(14.5f);
        clearAllBtn.setTextColor(0xFFFFFFFF);
        clearAllBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        clearAllBtn.setGravity(Gravity.CENTER);
        clearAllBtn.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 13), Ui.dp(activity, 16), Ui.dp(activity, 13));
        clearAllBtn.setBackground(Ui.gradientRound(Ui.RED_BTN, Ui.RED_BTN_DARK, Ui.dp(activity, 18)));
        clearAllBtn.setElevation(Ui.dp(activity, 4));
        Ui.tintCompound(clearAllBtn, R.drawable.ic_trash, 0xFFFFFFFF);
        clearAllBtn.setLayoutParams(marginLp(MP, WC, Ui.dp(activity, 8), 0, 0, 0));
        clearAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onClearAllClick();
            }
        });
        return clearAllBtn;
    }

    private LinearLayout buildNewBanner() {
        LinearLayout b = new LinearLayout(activity);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 14), Ui.dp(activity, 16), Ui.dp(activity, 14));
        b.setBackground(Ui.glassSuccess(activity, 18));
        b.setLayoutParams(marginLp(MP, WC, Ui.dp(activity, 12), 0, 0, 0));
        TextView newBannerTitle = Ui.text(activity, activity.getString(R.string.new_title), 14f, Ui.GREEN, true);
        views.newBannerTitle = newBannerTitle;
        b.addView(newBannerTitle);
        TextView newBannerSub = Ui.text(activity, "", 12f, Ui.TEXT, false);
        views.newBannerSub = newBannerSub;
        b.addView(newBannerSub, marginLp(MP, WC, Ui.dp(activity, 4), 0, 0, 0));
        LinearLayout btns = new LinearLayout(activity);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        TextView newBannerSelect = Ui.button(activity, activity.getString(R.string.new_select), 12f, Ui.GREEN, Ui.CARD2, Ui.BORDER);
        views.newBannerSelect = newBannerSelect;
        newBannerSelect.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 9), Ui.dp(activity, 8), Ui.dp(activity, 9));
        newBannerSelect.setBackground(Ui.pill(activity, Ui.CARD2, 0x5534D399));
        newBannerSelect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onNewSelectClick();
            }
        });
        TextView newBannerDismiss = Ui.button(activity, activity.getString(R.string.new_dismiss), 12f, Ui.MUTED, Ui.CARD2, Ui.BORDER);
        views.newBannerDismiss = newBannerDismiss;
        newBannerDismiss.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 9), Ui.dp(activity, 8), Ui.dp(activity, 9));
        newBannerDismiss.setBackground(Ui.pill(activity, Ui.CARD2, 0x332F4466));
        newBannerDismiss.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onNewDismissClick();
            }
        });
        btns.addView(newBannerSelect, new LinearLayout.LayoutParams(0, WC, 1f));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, WC, 1f);
        dlp.setMarginStart(Ui.dp(activity, 8));
        btns.addView(newBannerDismiss, dlp);
        b.addView(btns, marginLp(MP, WC, Ui.dp(activity, 10), 0, 0, 0));
        b.setVisibility(View.GONE);
        return b;
    }

    private View buildSectionRow() {
        LinearLayout row = new LinearLayout(activity);
        views.sectionRow = row;
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(Ui.dp(activity, 5), Ui.dp(activity, 10), 0, Ui.dp(activity, 2));
        row.setLayoutParams(new LinearLayout.LayoutParams(MP, WC));
        TextView sectionTitle = Ui.text(activity, activity.getString(R.string.section_apps), 14.5f, Ui.TEXT, true);
        views.sectionTitle = sectionTitle;
        sectionTitle.setSingleLine(true);
        sectionTitle.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(sectionTitle, new LinearLayout.LayoutParams(0, WC, 1f));
        TextView selectAllBtn = Ui.text(activity, activity.getString(R.string.select_all), 11f, Ui.ACCENT, true);
        views.selectAllBtn = selectAllBtn;
        selectAllBtn.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 7), Ui.dp(activity, 10), Ui.dp(activity, 7));
        selectAllBtn.setBackground(Ui.pill(activity, Ui.CARD2, 0x332F4466));
        Ui.tintCompound(selectAllBtn, R.drawable.ic_check, Ui.ACCENT);
        selectAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onSelectAllClick();
            }
        });
        row.addView(selectAllBtn, new LinearLayout.LayoutParams(WC, WC));
        return row;
    }

    private static LinearLayout.LayoutParams marginLp(int w, int h, int top, int start, int end, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        if (top != 0) p.topMargin = top;
        if (bottom != 0) p.bottomMargin = bottom;
        if (start != 0) p.setMarginStart(start);
        if (end != 0) p.setMarginEnd(end);
        return p;
    }
}
