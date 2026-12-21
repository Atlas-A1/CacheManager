package com.app.cachemanager;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

public class MainActivity extends Activity {
    private static final int REQ_NOTIF = 91;
    private static final String EXTRA_OPEN_SETTINGS = "open_settings";
    private static final int MP = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WC = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Handler main;
    private ExecutorService bg;
    private volatile boolean destroyed;
    private OnBackInvokedCallback backCallback;

    // ---- state ----
    private Scanner.Snapshot snap;
    private final List<AppInfo> allApps = new ArrayList<AppInfo>();
    private List<AppInfo> shownApps = new ArrayList<AppInfo>();
    private final Set<String> selected = new LinkedHashSet<String>();
    private String query = "";
    private int sortMode = 0; // 0 = cache desc, 1 = name
    private boolean loading = false;
    private boolean pendingReload = false;
    private boolean rootGranted = true;
    private boolean firstResume = true;
    private boolean pendingWatchEnable = false;

    // ---- views ----
    private AppAdapter adapter;
    private ListView listView;
    private EditText searchBox;
    private ImageView refreshBtn;
    private TextView sortBtn;
    private TextView heroValue, heroPct, heroSub, legCache, legUsed, legFree;
    private RingGauge ringGauge;
    private StorageBar storageBar;
    private TextView statTotal, statSystem, statUser, statDisabled;
    private LinearLayout rootBanner;
    private TextView rootBannerSub;
    private TextView clearAllBtn, safeToggle;
    private LinearLayout newBanner;
    private TextView newBannerTitle, newBannerSub, newBannerSelect, newBannerDismiss;
    private TextView sectionTitle, selectAllBtn, emptyFooter;
    private LinearLayout bottomBar;
    private TextView bottomAction, bottomCancel;

    // ---- settings + cleaning ----
    private SettingsPanel settings;
    private CleanController cleaner;

    private final Runnable reloadRunnable = new Runnable() {
        @Override
        public void run() {
            reload(false);
        }
    };

    private final BroadcastReceiver dataReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            scheduleReload(700);
        }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            scheduleReload(1200);
        }
    };

    private final AppAdapter.RowListener rowListener = new AppAdapter.RowListener() {
        @Override
        public void onToggle(AppInfo a, boolean checked) {
            if (checked) selected.add(a.pkg);
            else selected.remove(a.pkg);
            updateBottomBar();
        }

        @Override
        public void onRowClick(AppInfo a) {
            showAppDialog(a);
        }

        @Override
        public void onRowLongClick(AppInfo a) {
            toggleSelection(a);
        }
    };

    private final SettingsPanel.Listener settingsListener = new SettingsPanel.Listener() {
        @Override
        public void onClose() {
            closeSettings();
        }

        @Override
        public void onLanguage(String code) {
            selectLanguage(code);
        }

        @Override
        public void onWatchToggle(boolean enable) {
            requestWatch(enable);
        }

        @Override
        public void onSafeToggle(boolean enabled) {
            Prefs.setSafeMode(MainActivity.this, enabled);
            updateSafeToggle();
        }
    };

    private final CleanController.Host cleanHost = new CleanController.Host() {
        @Override
        public void postUi(Runnable r) {
            MainActivity.this.postUi(r);
        }

        @Override
        public void postUiDelayed(final Runnable r, long delayMs) {
            if (main == null || destroyed) return;
            main.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (isAlive()) r.run();
                }
            }, delayMs);
        }

        @Override
        public void executeBg(Runnable r) {
            MainActivity.this.executeBg(r);
        }

        @Override
        public boolean isAlive() {
            return MainActivity.this.isAlive();
        }

        @Override
        public boolean hasSnapshot() {
            return snap != null;
        }

        @Override
        public long currentTotalCache() {
            return snap != null ? snap.totalCache : 0;
        }

        @Override
        public List<AppInfo> allApps() {
            return allApps;
        }

        @Override
        public Set<String> selected() {
            return selected;
        }

        @Override
        public String labelFor(String pkg) {
            return MainActivity.this.labelFor(pkg);
        }

        @Override
        public void onCleanApplied(Scanner.Snapshot after) {
            applySnapshot(after);
        }

        @Override
        public void onCleanRootLost(Scanner.Snapshot after) {
            rootGranted = false;
            rootBanner.setVisibility(View.VISIBLE);
            rootBannerSub.setText(getString(R.string.root_denied_msg,
                    after.error == null ? getString(R.string.err_root_denied) : after.error));
            updateSettingsState();
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Loc.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        destroyed = false;
        main = new Handler(Looper.getMainLooper());
        bg = Executors.newSingleThreadExecutor();
        if (Build.VERSION.SDK_INT >= 33) {
            backCallback = new OnBackInvokedCallback() {
                @Override
                public void onBackInvoked() {
                    handleBack();
                }
            };
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback);
        }
        PackageNotifier.createChannels(this);
        setContentView(buildUi());
        adapter = new AppAdapter(this, selected, rowListener);
        listView.setAdapter(adapter);

        IntentFilter df = new IntentFilter(PackageTracker.ACTION_PACKAGES_CHANGED);
        registerSafe(dataReceiver, df, false);
        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addDataScheme("package");
        registerSafe(pkgReceiver, pf, true);

        syncWatchState();
        updateSafeToggle();
        if (Prefs.isWatchEnabled(this)) {
            try {
                startForegroundService(new Intent(this, WatchService.class));
            } catch (Throwable ignored) {
            }
        }
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_OPEN_SETTINGS, false)) {
            getIntent().removeExtra(EXTRA_OPEN_SETTINGS);
            openSettings();
        }
        reload(true);
    }

    private void registerSafe(BroadcastReceiver r, IntentFilter f, boolean exported) {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(r, f, exported ? Context.RECEIVER_EXPORTED : Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(r, f);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstResume) {
            firstResume = false;
            return;
        }
        if (!loading && !isCleaning()) scheduleReload(250);
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (Build.VERSION.SDK_INT >= 33 && backCallback != null) {
            try {
                getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
            } catch (Throwable ignored) {
            }
        }
        try {
            unregisterReceiver(dataReceiver);
        } catch (Throwable ignored) {
        }
        try {
            unregisterReceiver(pkgReceiver);
        } catch (Throwable ignored) {
        }
        if (adapter != null) adapter.detach();
        if (main != null) main.removeCallbacksAndMessages(null);
        if (bg != null) bg.shutdownNow();
        super.onDestroy();
    }

    private void handleBack() {
        if (destroyed || isCleaning()) return;
        if (settings != null && settings.isOpen()) {
            closeSettings();
            return;
        }
        finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        handleBack();
    }

    // =====================================================================
    //  UI construction
    // =====================================================================

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(new AuroraDrawable(this));
        root.setLayoutDirection(Loc.isEnglish(this) ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setFitsSystemWindows(true);
        root.addView(content, new FrameLayout.LayoutParams(MP, MP));

        // ----- top bar: logo, title, settings and refresh in one row -----
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 2));

        LogoView logo = new LogoView(this);
        top.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColLp = new LinearLayout.LayoutParams(0, WC, 1f);
        titleColLp.setMarginStart(Ui.dp(this, 10));
        titleColLp.setMarginEnd(Ui.dp(this, 6));
        top.addView(titleCol, titleColLp);

        TextView title = Ui.text(this, getString(R.string.app_name), 16.5f, Ui.TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(title, new LinearLayout.LayoutParams(MP, WC));

        TextView subtitle = Ui.text(this, getString(R.string.subtitle), 10f, Ui.MUTED, false);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(subtitle, marginLp(MP, WC, Ui.dp(this, 1), 0, 0, 0));

        ImageView settingsBtn = Ui.iconButton(this, R.drawable.ic_settings, Ui.MUTED, 36, 18);
        settingsBtn.setContentDescription(getString(R.string.settings));
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings();
            }
        });
        top.addView(settingsBtn, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));

        refreshBtn = Ui.iconButton(this, R.drawable.ic_refresh, Ui.ACCENT, 36, 18);
        refreshBtn.setContentDescription(getString(R.string.refresh));
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!loading && !isCleaning()) reload(true);
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36));
        rlp.setMarginStart(Ui.dp(this, 6));
        top.addView(refreshBtn, rlp);
        content.addView(top, new LinearLayout.LayoutParams(MP, WC));

        // ----- search + sort in one row -----
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 6));

        searchBox = new EditText(this);
        searchBox.setHint(getString(R.string.search_hint));
        searchBox.setTextSize(14f);
        searchBox.setTextColor(Ui.TEXT);
        searchBox.setHintTextColor(Ui.MUTED);
        searchBox.setSingleLine(true);
        searchBox.setInputType(InputType.TYPE_CLASS_TEXT);
        searchBox.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchBox.setBackground(Ui.glassSoft(this, 16));
        searchBox.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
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
                query = s == null ? "" : s.toString();
                applyFilter();
            }
        });
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, WC, 1f));

        sortBtn = Ui.button(this, getString(R.string.sort_cache_short), 11f, Ui.ACCENT, Ui.CARD2, Ui.BORDER);
        sortBtn.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        sortBtn.setBackground(Ui.pill(this, Ui.CARD2, 0x332F4466));
        sortBtn.setSingleLine(true);
        Ui.tintCompound(sortBtn, R.drawable.ic_sort, Ui.ACCENT);
        updateSortButton();
        sortBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sortMode = 1 - sortMode;
                updateSortButton();
                applyFilter();
            }
        });
        LinearLayout.LayoutParams srp = new LinearLayout.LayoutParams(WC, WC);
        srp.setMarginStart(Ui.dp(this, 8));
        searchRow.addView(sortBtn, srp);
        content.addView(searchRow, new LinearLayout.LayoutParams(MP, WC));

        // ----- list -----
        FrameLayout listWrap = new FrameLayout(this);
        content.addView(listWrap, new LinearLayout.LayoutParams(MP, 0, 1f));

        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setSelector(new ColorDrawable(0x00000000));
        listView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        listView.setClipToPadding(false);
        listView.setPadding(0, 0, 0, Ui.dp(this, 10));
        listWrap.addView(listView, new FrameLayout.LayoutParams(MP, MP));

        emptyFooter = Ui.text(this, "", 13f, Ui.MUTED, false);
        emptyFooter.setGravity(Gravity.CENTER);
        emptyFooter.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 24));
        emptyFooter.setLineSpacing(0f, 1.3f);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 2));
        header.addView(buildHeroCard());
        rootBanner = buildRootBanner();
        header.addView(rootBanner);
        header.addView(buildClearButton());
        safeToggle = Ui.text(this, "", 10.5f, Ui.GREEN, true);
        safeToggle.setGravity(Gravity.CENTER);
        safeToggle.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        safeToggle.setLayoutParams(marginLp(MP, WC, Ui.dp(this, 6), 0, 0, 0));
        safeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setSafeMode(MainActivity.this, !Prefs.isSafeMode(MainActivity.this));
                updateSafeToggle();
            }
        });
        header.addView(safeToggle);
        newBanner = buildNewBanner();
        header.addView(newBanner);
        header.addView(buildStatsGrid());
        header.addView(buildSectionRow());

        listView.addHeaderView(header, null, false);
        listView.addFooterView(emptyFooter, null, false);

        // ----- bottom selection bar -----
        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setVisibility(View.GONE);
        bottomBar.setPadding(Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7), Ui.dp(this, 7));
        bottomBar.setBackground(Ui.glass(this, 22));
        bottomBar.setElevation(Ui.dp(this, 8));
        bottomAction = Ui.text(this, getString(R.string.clear_selected), 13.5f, 0xFFFFFFFF, true);
        bottomAction.setGravity(Gravity.CENTER);
        bottomAction.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
        bottomAction.setBackground(Ui.gradientRound(Ui.RED_BTN, Ui.RED_BTN_DARK, Ui.dp(this, 16)));
        Ui.tintCompound(bottomAction, R.drawable.ic_trash, 0xFFFFFFFF);
        bottomAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cleaner != null) cleaner.confirmClearSelected();
            }
        });
        bottomBar.addView(bottomAction, new LinearLayout.LayoutParams(0, WC, 1f));
        bottomCancel = Ui.button(this, getString(R.string.cancel), 12.5f, Ui.MUTED, Ui.CARD2, Ui.BORDER);
        bottomCancel.setPadding(Ui.dp(this, 16), Ui.dp(this, 13), Ui.dp(this, 16), Ui.dp(this, 13));
        bottomCancel.setBackground(Ui.pill(this, Ui.CARD2, 0x332F4466));
        bottomCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                clearSelection();
            }
        });
        LinearLayout.LayoutParams bclp = new LinearLayout.LayoutParams(WC, WC);
        bclp.setMarginStart(Ui.dp(this, 8));
        bottomBar.addView(bottomCancel, bclp);
        LinearLayout.LayoutParams bblp = new LinearLayout.LayoutParams(MP, WC);
        bblp.setMargins(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 10));
        content.addView(bottomBar, bblp);

        // ----- progress overlay + settings, layered above the main content -----
        settings = new SettingsPanel(this, settingsListener);
        root.addView(settings.view(), new FrameLayout.LayoutParams(MP, MP));
        cleaner = new CleanController(this, cleanHost);
        root.addView(cleaner.view(), new FrameLayout.LayoutParams(MP, MP));

        return root;
    }

    private void openSettings() {
        if (settings != null) settings.open(rootGranted);
    }

    private void closeSettings() {
        if (settings != null) settings.close();
    }

    private void updateSettingsState() {
        if (settings != null) settings.updateState(rootGranted);
    }

    private void selectLanguage(String code) {
        if (code.equals(Prefs.getLanguage(this))) return;
        Prefs.setLanguage(this, code);
        Intent i = getIntent();
        if (i != null) i.putExtra(EXTRA_OPEN_SETTINGS, true);
        recreate();
    }

    private LinearLayout.LayoutParams marginLp(int w, int h, int top, int start, int end, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        if (top != 0) p.topMargin = top;
        if (bottom != 0) p.bottomMargin = bottom;
        if (start != 0) p.setMarginStart(start);
        if (end != 0) p.setMarginEnd(end);
        return p;
    }

    private View buildHeroCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        card.setBackground(Ui.glass(this, 22));
        card.setElevation(Ui.dp(this, 2));
        card.setLayoutParams(marginLp(MP, WC, Ui.dp(this, 4), 0, 0, 0));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(row, new LinearLayout.LayoutParams(MP, WC));

        FrameLayout ringWrap = new FrameLayout(this);
        ringGauge = new RingGauge(this);
        FrameLayout.LayoutParams rgLp = new FrameLayout.LayoutParams(Ui.dp(this, 116), Ui.dp(this, 116));
        rgLp.gravity = Gravity.CENTER;
        ringWrap.addView(ringGauge, rgLp);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        heroValue = Ui.display(this, "—", 19f, Ui.GOLD);
        heroValue.setGravity(Gravity.CENTER);
        heroValue.setSingleLine(true);
        heroPct = Ui.text(this, getString(R.string.hero_center_pct, "—"), 8.5f, Ui.MUTED, false);
        heroPct.setGravity(Gravity.CENTER);
        heroPct.setSingleLine(true);
        center.addView(heroValue, new LinearLayout.LayoutParams(MP, WC));
        center.addView(heroPct, marginLp(MP, WC, Ui.dp(this, 1), 0, 0, 0));
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(MP, WC);
        cLp.gravity = Gravity.CENTER;
        cLp.setMargins(Ui.dp(this, 22), 0, Ui.dp(this, 22), 0);
        ringWrap.addView(center, cLp);
        row.addView(ringWrap, new LinearLayout.LayoutParams(Ui.dp(this, 116), Ui.dp(this, 116)));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, WC, 1f);
        ilp.setMarginStart(Ui.dp(this, 12));
        row.addView(info, ilp);

        info.addView(Ui.text(this, getString(R.string.hero_total), 11f, Ui.MUTED, false),
                new LinearLayout.LayoutParams(MP, WC));

        heroSub = Ui.text(this, getString(R.string.hero_loading), 10f, Ui.MUTED, false);
        heroSub.setMaxLines(2);
        info.addView(heroSub, marginLp(MP, WC, Ui.dp(this, 1), 0, 0, 0));

        storageBar = new StorageBar(this);
        info.addView(storageBar, marginLp(MP, Ui.dp(this, 7), Ui.dp(this, 8), 0, 0, 0));

        LinearLayout legend = new LinearLayout(this);
        legend.setOrientation(LinearLayout.VERTICAL);
        legCache = Ui.text(this, getString(R.string.legend_cache, "—"), 10f, Ui.MUTED, false);
        legUsed = Ui.text(this, getString(R.string.legend_used, "—", "—"), 10f, Ui.MUTED, false);
        legFree = Ui.text(this, getString(R.string.legend_free, "—"), 10f, Ui.MUTED, false);
        legCache.setSingleLine(true);
        legUsed.setSingleLine(true);
        legFree.setSingleLine(true);
        addLegend(legend, Ui.GOLD, legCache);
        addLegend(legend, Ui.ACCENT2, legUsed);
        addLegend(legend, 0xFF334155, legFree);
        info.addView(legend, marginLp(MP, WC, Ui.dp(this, 6), 0, 0, 0));
        return card;
    }

    private void addLegend(LinearLayout parent, int color, TextView label) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(Ui.circle(color));
        item.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 6), Ui.dp(this, 6)));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(WC, WC);
        tlp.setMarginStart(Ui.dp(this, 5));
        item.addView(label, tlp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MP, WC);
        lp.topMargin = Ui.dp(this, 3);
        parent.addView(item, lp);
    }

    private View buildStatsGrid() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        row.setLayoutParams(marginLp(MP, WC, Ui.dp(this, 8), 0, 0, 0));
        statTotal = addStatTile(row, getString(R.string.stat_total), Ui.GOLD, true);
        statSystem = addStatTile(row, getString(R.string.stat_system), Ui.BLUE, false);
        statUser = addStatTile(row, getString(R.string.stat_user), Ui.GREEN, false);
        statDisabled = addStatTile(row, getString(R.string.stat_disabled), Ui.RED, false);
        return row;
    }

    private TextView addStatTile(LinearLayout row, String label, int color, boolean first) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        tile.setBackground(Ui.glassSoft(this, 16));
        tile.setElevation(Ui.dp(this, 1));
        LinearLayout labelRow = new LinearLayout(this);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(Ui.circle(color));
        labelRow.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 5), Ui.dp(this, 5)));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(WC, WC);
        llp.setMarginStart(Ui.dp(this, 5));
        TextView labelView = Ui.text(this, label, 9.5f, Ui.MUTED, false);
        labelView.setMaxLines(2);
        labelView.setLineSpacing(0f, 1f);
        labelRow.addView(labelView, llp);
        tile.addView(labelRow, new LinearLayout.LayoutParams(MP, WC));
        TextView val = Ui.display(this, "—", 19f, color);
        val.setSingleLine(true);
        tile.addView(val, marginLp(WC, WC, Ui.dp(this, 2), 0, 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1f);
        if (!first) lp.setMarginStart(Ui.dp(this, 5));
        row.addView(tile, lp);
        return val;
    }

    private LinearLayout buildRootBanner() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(Ui.dp(this, 16), Ui.dp(this, 15), Ui.dp(this, 16), Ui.dp(this, 15));
        b.setBackground(Ui.glassDanger(this, 18));
        b.setLayoutParams(marginLp(MP, WC, Ui.dp(this, 12), 0, 0, 0));
        b.addView(Ui.text(this, getString(R.string.root_banner_title), 14f, Ui.RED, true));
        rootBannerSub = Ui.text(this, getString(R.string.root_banner_sub), 12f, Ui.TEXT, false);
        b.addView(rootBannerSub, marginLp(MP, WC, Ui.dp(this, 4), 0, 0, 0));
        TextView btn = Ui.button(this, getString(R.string.root_retry), 13f, Ui.TEXT, Ui.CARD2, Ui.BORDER);
        btn.setBackground(Ui.pill(this, Ui.CARD2, 0x552F4466));
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!loading && !isCleaning()) reload(true);
            }
        });
        b.addView(btn, marginLp(MP, WC, Ui.dp(this, 10), 0, 0, 0));
        b.setVisibility(View.GONE);
        return b;
    }

    private View buildClearButton() {
        clearAllBtn = new TextView(this);
        clearAllBtn.setText(getString(R.string.clear_all));
        clearAllBtn.setTextSize(14.5f);
        clearAllBtn.setTextColor(0xFFFFFFFF);
        clearAllBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        clearAllBtn.setGravity(Gravity.CENTER);
        clearAllBtn.setPadding(Ui.dp(this, 16), Ui.dp(this, 13), Ui.dp(this, 16), Ui.dp(this, 13));
        clearAllBtn.setBackground(Ui.gradientRound(Ui.RED_BTN, Ui.RED_BTN_DARK, Ui.dp(this, 18)));
        clearAllBtn.setElevation(Ui.dp(this, 4));
        Ui.tintCompound(clearAllBtn, R.drawable.ic_trash, 0xFFFFFFFF);
        clearAllBtn.setLayoutParams(marginLp(MP, WC, Ui.dp(this, 8), 0, 0, 0));
        clearAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cleaner != null) cleaner.confirmClearAll();
            }
        });
        return clearAllBtn;
    }

    private LinearLayout buildNewBanner() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        b.setBackground(Ui.glassSuccess(this, 18));
        b.setLayoutParams(marginLp(MP, WC, Ui.dp(this, 12), 0, 0, 0));
        newBannerTitle = Ui.text(this, getString(R.string.new_title), 14f, Ui.GREEN, true);
        b.addView(newBannerTitle);
        newBannerSub = Ui.text(this, "", 12f, Ui.TEXT, false);
        b.addView(newBannerSub, marginLp(MP, WC, Ui.dp(this, 4), 0, 0, 0));
        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        newBannerSelect = Ui.button(this, getString(R.string.new_select), 12f, Ui.GREEN, Ui.CARD2, Ui.BORDER);
        newBannerSelect.setPadding(Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9));
        newBannerSelect.setBackground(Ui.pill(this, Ui.CARD2, 0x5534D399));
        newBannerSelect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int c = 0;
                for (AppInfo a : allApps) {
                    if (a.isNew && selected.add(a.pkg)) c++;
                }
                if (adapter != null) adapter.notifyDataSetChanged();
                updateBottomBar();
                if (c > 0) Toast.makeText(MainActivity.this, getString(R.string.new_selected_toast, c), Toast.LENGTH_SHORT).show();
            }
        });
        newBannerDismiss = Ui.button(this, getString(R.string.new_dismiss), 12f, Ui.MUTED, Ui.CARD2, Ui.BORDER);
        newBannerDismiss.setPadding(Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9));
        newBannerDismiss.setBackground(Ui.pill(this, Ui.CARD2, 0x332F4466));
        newBannerDismiss.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissNewBadges();
            }
        });
        btns.addView(newBannerSelect, new LinearLayout.LayoutParams(0, WC, 1f));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, WC, 1f);
        dlp.setMarginStart(Ui.dp(this, 8));
        btns.addView(newBannerDismiss, dlp);
        b.addView(btns, marginLp(MP, WC, Ui.dp(this, 10), 0, 0, 0));
        b.setVisibility(View.GONE);
        return b;
    }

    private View buildSectionRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 5), Ui.dp(this, 10), 0, Ui.dp(this, 2));
        row.setLayoutParams(new LinearLayout.LayoutParams(MP, WC));
        sectionTitle = Ui.text(this, getString(R.string.section_apps), 14.5f, Ui.TEXT, true);
        row.addView(sectionTitle, new LinearLayout.LayoutParams(0, WC, 1f));
        selectAllBtn = Ui.text(this, getString(R.string.select_all), 11f, Ui.ACCENT, true);
        selectAllBtn.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        selectAllBtn.setBackground(Ui.pill(this, Ui.CARD2, 0x332F4466));
        Ui.tintCompound(selectAllBtn, R.drawable.ic_check, Ui.ACCENT);
        selectAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleSelectAll();
            }
        });
        row.addView(selectAllBtn, new LinearLayout.LayoutParams(WC, WC));
        return row;
    }

    private void updateSortButton() {
        if (sortBtn == null) return;
        sortBtn.setText(getString(sortMode == 1 ? R.string.sort_name_short : R.string.sort_cache_short));
        sortBtn.setContentDescription(getString(sortMode == 1 ? R.string.sort_name : R.string.sort_cache));
    }

    // =====================================================================
    //  Data loading
    // =====================================================================

    private boolean isAlive() {
        return !destroyed && !isFinishing() && !isDestroyed();
    }

    private boolean isCleaning() {
        return cleaner != null && cleaner.isCleaning();
    }

    /** Posts UI work to the main thread, dropping it if the activity is already gone. */
    private void postUi(final Runnable r) {
        if (main == null || destroyed) return;
        main.post(new Runnable() {
            @Override
            public void run() {
                if (isAlive()) r.run();
            }
        });
    }

    /** Runs background work unless the activity was destroyed or the executor is shut down. */
    private void executeBg(final Runnable r) {
        if (destroyed || bg == null || bg.isShutdown()) return;
        try {
            bg.execute(r);
        } catch (RejectedExecutionException ignored) {
        }
    }

    private void scheduleReload(long delayMs) {
        if (main == null || destroyed) return;
        main.removeCallbacks(reloadRunnable);
        main.postDelayed(reloadRunnable, delayMs);
    }

    private void reload(final boolean userInitiated) {
        if (destroyed || isCleaning()) return;
        if (loading) {
            pendingReload = true;
            return;
        }
        loading = true;
        if (userInitiated) {
            refreshBtn.animate().rotationBy(360f).setDuration(650L).start();
            refreshBtn.setAlpha(0.55f);
        }
        executeBg(new Runnable() {
            @Override
            public void run() {
                final Scanner.Snapshot s = Scanner.scan(getApplicationContext());
                postUi(new Runnable() {
                    @Override
                    public void run() {
                        loading = false;
                        refreshBtn.setAlpha(1f);
                        applySnapshot(s);
                        if (pendingReload) {
                            pendingReload = false;
                            reload(false);
                        }
                    }
                });
            }
        });
    }

    private void applySnapshot(Scanner.Snapshot s) {
        if (!s.rootOk) {
            rootGranted = false;
            rootBanner.setVisibility(View.VISIBLE);
            rootBannerSub.setText(getString(R.string.root_denied_msg,
                    s.error == null ? getString(R.string.err_root_denied) : s.error));
            if (allApps.isEmpty()) {
                heroValue.setText("—");
                heroPct.setText(getString(R.string.hero_center_pct, "—"));
                heroSub.setText(getString(R.string.hero_waiting_root));
                storageBar.setData(0, 0, 0);
                ringGauge.setData(0, 0, 0);
                statTotal.setText("—");
                statSystem.setText("—");
                statUser.setText("—");
                statDisabled.setText("—");
                sectionTitle.setText(getString(R.string.section_apps));
                adapter.setData(new ArrayList<AppInfo>(), 1);
                applyEmptyFooter();
            }
            updateSettingsState();
            updateBottomBar();
            return;
        }
        rootGranted = true;
        rootBanner.setVisibility(View.GONE);
        snap = s;
        allApps.clear();
        allApps.addAll(s.apps);
        Set<String> alive = new HashSet<String>();
        for (AppInfo a : allApps) alive.add(a.pkg);
        selected.retainAll(alive);
        updateSummary();
        applyFilter();
        updateSettingsState();
        updateBottomBar();
    }

    private void updateSummary() {
        if (snap == null) return;
        double p = snap.totalBytes > 0 ? snap.totalCache * 100.0 / snap.totalBytes : 0;
        heroValue.setText(Fmt.bytes(snap.totalCache));
        heroPct.setText(getString(R.string.hero_center_pct, Fmt.pct2(p)));
        heroSub.setText(getString(R.string.hero_share, Fmt.pct2(p), Fmt.bytes(snap.totalBytes)));
        long used = Math.max(0, snap.totalBytes - snap.freeBytes);
        long usedOther = Math.max(0, used - snap.totalCache);
        long free = Math.max(0, snap.freeBytes);
        storageBar.setData(snap.totalCache, usedOther, free);
        ringGauge.setData(snap.totalCache, usedOther, free);
        legCache.setText(getString(R.string.legend_cache, Fmt.bytes(snap.totalCache)));
        legUsed.setText(getString(R.string.legend_used, Fmt.bytes(used),
                Fmt.pct2(snap.totalBytes > 0 ? used * 100.0 / snap.totalBytes : 0)));
        legFree.setText(getString(R.string.legend_free, Fmt.bytes(free)));
        statTotal.setText(String.valueOf(snap.total));
        statSystem.setText(String.valueOf(snap.system));
        statUser.setText(String.valueOf(snap.user));
        statDisabled.setText(String.valueOf(snap.disabled));
        clearAllBtn.setText(snap.totalCache > 0
                ? getString(R.string.clear_all_with_size, Fmt.bytes(snap.totalCache))
                : getString(R.string.nothing_to_clear));
        clearAllBtn.setAlpha(snap.totalCache > 0 ? 1f : 0.55f);
        updateNewBanner();
    }

    private void updateNewBanner() {
        int n = snap == null ? 0 : snap.newCount;
        if (n <= 0) {
            newBanner.setVisibility(View.GONE);
            return;
        }
        newBanner.setVisibility(View.VISIBLE);
        newBannerTitle.setText(getString(R.string.new_title_n, n));
        StringBuilder sb = new StringBuilder();
        String sep = getString(R.string.new_list_sep);
        int shown = 0;
        for (AppInfo a : allApps) {
            if (!a.isNew) continue;
            if (shown > 0) sb.append(sep);
            sb.append(a.label);
            shown++;
            if (shown >= 4) {
                sb.append("…");
                break;
            }
        }
        newBannerSub.setText(getString(R.string.new_sub, sb.toString()));
    }

    private void applyFilter() {
        if (adapter == null) return;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<AppInfo> f = new ArrayList<AppInfo>();
        for (AppInfo a : allApps) {
            if (q.isEmpty() || a.label.toLowerCase(Locale.ROOT).contains(q) || a.pkg.toLowerCase(Locale.ROOT).contains(q)) {
                f.add(a);
            }
        }
        Comparator<AppInfo> byName = AppSort.byName();
        if (sortMode == 1) {
            Collections.sort(f, byName);
        } else {
            Collections.sort(f, new Comparator<AppInfo>() {
                @Override
                public int compare(AppInfo x, AppInfo y) {
                    int c = Long.compare(y.cache, x.cache);
                    return c != 0 ? c : byName.compare(x, y);
                }
            });
        }
        shownApps = f;
        long tc = snap == null ? 1 : Math.max(1, snap.totalCache);
        adapter.setData(f, tc);
        if (allApps.isEmpty()) {
            sectionTitle.setText(getString(R.string.section_apps));
        } else if (q.isEmpty()) {
            sectionTitle.setText(getString(R.string.section_apps_count, f.size()));
        } else {
            sectionTitle.setText(getString(R.string.section_search_count, f.size(), allApps.size()));
        }
        applyEmptyFooter();
        updateSelectAllLabel();
    }

    private void applyEmptyFooter() {
        if (emptyFooter == null) return;
        if (allApps.isEmpty()) {
            emptyFooter.setVisibility(View.VISIBLE);
            emptyFooter.setText(rootGranted
                    ? getString(R.string.empty_loading)
                    : getString(R.string.empty_root));
        } else if (shownApps.isEmpty()) {
            emptyFooter.setVisibility(View.VISIBLE);
            emptyFooter.setText(getString(R.string.empty_search));
        } else {
            emptyFooter.setVisibility(View.GONE);
        }
    }

    // =====================================================================
    //  Selection
    // =====================================================================

    private boolean isAllShownSelected() {
        if (shownApps.isEmpty()) return false;
        for (AppInfo a : shownApps) if (!selected.contains(a.pkg)) return false;
        return true;
    }

    private void updateSelectAllLabel() {
        if (selectAllBtn == null) return;
        selectAllBtn.setText(isAllShownSelected() ? getString(R.string.deselect_all) : getString(R.string.select_all));
    }

    private void toggleSelectAll() {
        if (shownApps.isEmpty()) return;
        if (isAllShownSelected()) {
            for (AppInfo a : shownApps) selected.remove(a.pkg);
        } else {
            for (AppInfo a : shownApps) selected.add(a.pkg);
        }
        adapter.notifyDataSetChanged();
        updateBottomBar();
    }

    private void toggleSelection(AppInfo a) {
        if (!selected.remove(a.pkg)) selected.add(a.pkg);
        adapter.notifyDataSetChanged();
        updateBottomBar();
    }

    private void clearSelection() {
        selected.clear();
        adapter.notifyDataSetChanged();
        updateBottomBar();
    }

    private void updateBottomBar() {
        if (bottomBar == null) return;
        int n = selected.size();
        if (n == 0) {
            bottomBar.setVisibility(View.GONE);
        } else {
            bottomBar.setVisibility(View.VISIBLE);
            long bytes = 0;
            for (AppInfo a : allApps) if (selected.contains(a.pkg)) bytes += a.cache;
            bottomAction.setText(getString(R.string.clear_selected_n, n, Fmt.bytes(bytes)));
        }
        updateSelectAllLabel();
    }

    // =====================================================================
    //  Row dialog
    // =====================================================================

    private void showAppDialog(final AppInfo a) {
        final List<String> labels = new ArrayList<String>();
        final List<Integer> ids = new ArrayList<Integer>();
        labels.add(getString(R.string.dialog_clear_app, Fmt.bytes(a.cache)));
        ids.add(0);
        labels.add(getString(selected.contains(a.pkg) ? R.string.dialog_deselect_app : R.string.dialog_select_app));
        ids.add(1);
        labels.add(getString(R.string.dialog_app_info));
        ids.add(2);
        if (a.isNew) {
            labels.add(getString(R.string.dialog_hide_new));
            ids.add(3);
        }
        new AlertDialog.Builder(this)
                .setTitle(a.label)
                .setItems(labels.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        int id = ids.get(which);
                        if (id == 0) {
                            if (cleaner != null) cleaner.confirmSingleClear(a);
                        }
                        else if (id == 1) toggleSelection(a);
                        else if (id == 2) openAppInfo(a);
                        else if (id == 3) {
                            Prefs.dismissNewOne(MainActivity.this, a.pkg);
                            if (a.isNew) {
                                a.isNew = false;
                                if (snap != null) snap.newCount = Math.max(0, snap.newCount - 1);
                            }
                            updateNewBanner();
                            adapter.notifyDataSetChanged();
                        }
                    }
                })
                .setNegativeButton(getString(R.string.close), null)
                .show();
    }

    private void openAppInfo(AppInfo a) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + a.pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, getString(R.string.toast_app_info_failed), Toast.LENGTH_SHORT).show();
        }
    }

    private String labelFor(String pkg) {
        if (pkg == null) return "";
        for (AppInfo a : allApps) if (pkg.equals(a.pkg)) return a.label;
        return pkg;
    }

    // =====================================================================
    //  Live monitoring + settings toggles
    // =====================================================================

    private void syncWatchState() {
        if (settings != null) settings.syncWatch(Prefs.isWatchEnabled(this));
    }

    /** Called when the user toggles the monitoring checkbox in settings. */
    private void requestWatch(boolean enable) {
        boolean current = Prefs.isWatchEnabled(this);
        if (enable == current) {
            syncWatchState();
            return;
        }
        if (enable && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pendingWatchEnable = true;
            if (settings != null) settings.syncWatch(false);
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            return;
        }
        applyWatch(enable);
    }

    private void applyWatch(boolean enable) {
        if (enable) {
            Prefs.setWatchEnabled(this, true);
            try {
                startForegroundService(new Intent(this, WatchService.class));
            } catch (Throwable t) {
                Toast.makeText(this, getString(R.string.watch_toast_failed), Toast.LENGTH_SHORT).show();
            }
            syncWatchState();
            Toast.makeText(this, getString(R.string.watch_toast_on), Toast.LENGTH_SHORT).show();
        } else {
            Prefs.setWatchEnabled(this, false);
            try {
                stopService(new Intent(this, WatchService.class));
            } catch (Throwable ignored) {
            }
            syncWatchState();
            Toast.makeText(this, getString(R.string.watch_toast_off), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF) {
            boolean granted = grantResults != null && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            boolean want = pendingWatchEnable;
            pendingWatchEnable = false;
            if (granted && want) {
                applyWatch(true);
            } else {
                if (want) Toast.makeText(this, getString(R.string.watch_toast_perm_denied), Toast.LENGTH_SHORT).show();
                syncWatchState();
            }
        }
    }

    private void updateSafeToggle() {
        boolean safe = Prefs.isSafeMode(this);
        if (safe) {
            safeToggle.setText(getString(R.string.safe_on, CleanEngine.SAFE_SET.size()));
            safeToggle.setTextColor(Ui.GREEN);
            safeToggle.setBackground(Ui.glassSuccess(this, 14));
            Ui.tintCompound(safeToggle, R.drawable.ic_shield, Ui.GREEN);
        } else {
            safeToggle.setText(getString(R.string.safe_off));
            safeToggle.setTextColor(Ui.GOLD);
            safeToggle.setBackground(Ui.glassGold(this, 14));
            Ui.tintCompound(safeToggle, R.drawable.ic_shield, Ui.GOLD);
        }
        if (settings != null) settings.syncSafe(safe);
    }

    private void dismissNewBadges() {
        Prefs.dismissNew(this);
        for (AppInfo a : allApps) a.isNew = false;
        if (snap != null) snap.newCount = 0;
        updateNewBanner();
        adapter.notifyDataSetChanged();
    }
}
