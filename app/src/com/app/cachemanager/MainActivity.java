package com.app.cachemanager;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import android.widget.FrameLayout;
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
    private DashboardBuilder.Views views;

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

    private final DashboardBuilder.Listener dashboardListener = new DashboardBuilder.Listener() {
        @Override
        public void onSettingsClick() {
            openSettings();
        }

        @Override
        public void onRefreshClick() {
            if (!loading && !isCleaning()) reload(true);
        }

        @Override
        public void onSearchChanged(String q) {
            query = q;
            applyFilter();
        }

        @Override
        public void onSortClick() {
            sortMode = 1 - sortMode;
            updateSortButton();
            applyFilter();
        }

        @Override
        public void onSafeToggleClick() {
            Prefs.setSafeMode(MainActivity.this, !Prefs.isSafeMode(MainActivity.this));
            updateSafeToggle();
        }

        @Override
        public void onClearAllClick() {
            if (cleaner != null) cleaner.confirmClearAll();
        }

        @Override
        public void onRootRetryClick() {
            if (!loading && !isCleaning()) reload(true);
        }

        @Override
        public void onNewSelectClick() {
            selectNewApps();
        }

        @Override
        public void onNewDismissClick() {
            dismissNewBadges();
        }

        @Override
        public void onSelectAllClick() {
            toggleSelectAll();
        }

        @Override
        public void onClearSelectedClick() {
            if (cleaner != null) cleaner.confirmClearSelected();
        }

        @Override
        public void onCancelSelectionClick() {
            clearSelection();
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
            views.rootBanner.setVisibility(View.VISIBLE);
            views.rootBannerSub.setText(getString(R.string.root_denied_msg,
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
        views = new DashboardBuilder(this, dashboardListener).build();
        setContentView(views.root);
        settings = new SettingsPanel(this, settingsListener);
        views.root.addView(settings.view(), new FrameLayout.LayoutParams(MP, MP));
        cleaner = new CleanController(this, cleanHost);
        views.root.addView(cleaner.view(), new FrameLayout.LayoutParams(MP, MP));
        adapter = new AppAdapter(this, selected, rowListener);
        views.listView.setAdapter(adapter);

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

    private void updateSortButton() {
        if (views == null || views.sortBtn == null) return;
        views.sortBtn.setText(getString(sortMode == 1 ? R.string.sort_name_short : R.string.sort_cache_short));
        views.sortBtn.setContentDescription(getString(sortMode == 1 ? R.string.sort_name : R.string.sort_cache));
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
            views.refreshBtn.animate().rotationBy(360f).setDuration(650L).start();
            views.refreshBtn.setAlpha(0.55f);
        }
        executeBg(new Runnable() {
            @Override
            public void run() {
                final Scanner.Snapshot s = Scanner.scan(getApplicationContext());
                postUi(new Runnable() {
                    @Override
                    public void run() {
                        loading = false;
                        views.refreshBtn.setAlpha(1f);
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
            views.rootBanner.setVisibility(View.VISIBLE);
            views.rootBannerSub.setText(getString(R.string.root_denied_msg,
                    s.error == null ? getString(R.string.err_root_denied) : s.error));
            if (allApps.isEmpty()) {
                views.heroValue.setText("—");
                views.heroPct.setText(getString(R.string.hero_center_pct, "—"));
                views.heroSub.setText(getString(R.string.hero_waiting_root));
                views.storageBar.setData(0, 0, 0);
                views.ringGauge.setData(0, 0, 0);
                views.statTotal.setText("—");
                views.statSystem.setText("—");
                views.statUser.setText("—");
                views.statDisabled.setText("—");
                views.sectionTitle.setText(getString(R.string.section_apps));
                adapter.setData(new ArrayList<AppInfo>(), 1);
                applyEmptyFooter();
            }
            updateSettingsState();
            updateBottomBar();
            return;
        }
        rootGranted = true;
        views.rootBanner.setVisibility(View.GONE);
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
        views.heroValue.setText(Fmt.bytes(snap.totalCache));
        views.heroPct.setText(getString(R.string.hero_center_pct, Fmt.pct2(p)));
        views.heroSub.setText(getString(R.string.hero_share, Fmt.pct2(p), Fmt.bytes(snap.totalBytes)));
        long used = Math.max(0, snap.totalBytes - snap.freeBytes);
        long usedOther = Math.max(0, used - snap.totalCache);
        long free = Math.max(0, snap.freeBytes);
        views.storageBar.setData(snap.totalCache, usedOther, free);
        views.ringGauge.setData(snap.totalCache, usedOther, free);
        views.legCache.setText(getString(R.string.legend_cache, Fmt.bytes(snap.totalCache)));
        views.legUsed.setText(getString(R.string.legend_used, Fmt.bytes(used),
                Fmt.pct2(snap.totalBytes > 0 ? used * 100.0 / snap.totalBytes : 0)));
        views.legFree.setText(getString(R.string.legend_free, Fmt.bytes(free)));
        views.statTotal.setText(String.valueOf(snap.total));
        views.statSystem.setText(String.valueOf(snap.system));
        views.statUser.setText(String.valueOf(snap.user));
        views.statDisabled.setText(String.valueOf(snap.disabled));
        views.clearAllBtn.setText(snap.totalCache > 0
                ? getString(R.string.clear_all_with_size, Fmt.bytes(snap.totalCache))
                : getString(R.string.nothing_to_clear));
        views.clearAllBtn.setAlpha(snap.totalCache > 0 ? 1f : 0.55f);
        updateNewBanner();
    }

    private void updateNewBanner() {
        int n = snap == null ? 0 : snap.newCount;
        if (n <= 0) {
            views.newBanner.setVisibility(View.GONE);
            return;
        }
        views.newBanner.setVisibility(View.VISIBLE);
        views.newBannerTitle.setText(getString(R.string.new_title_n, n));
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
        views.newBannerSub.setText(getString(R.string.new_sub, sb.toString()));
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
            views.sectionTitle.setText(getString(R.string.section_apps));
        } else if (q.isEmpty()) {
            views.sectionTitle.setText(getString(R.string.section_apps_count, f.size()));
        } else {
            views.sectionTitle.setText(getString(R.string.section_search_count, f.size(), allApps.size()));
        }
        applyEmptyFooter();
        updateSelectAllLabel();
    }

    private void applyEmptyFooter() {
        if (views.emptyFooter == null) return;
        if (allApps.isEmpty()) {
            views.emptyFooter.setVisibility(View.VISIBLE);
            views.emptyFooter.setText(rootGranted
                    ? getString(R.string.empty_loading)
                    : getString(R.string.empty_root));
        } else if (shownApps.isEmpty()) {
            views.emptyFooter.setVisibility(View.VISIBLE);
            views.emptyFooter.setText(getString(R.string.empty_search));
        } else {
            views.emptyFooter.setVisibility(View.GONE);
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
        if (views.selectAllBtn == null) return;
        views.selectAllBtn.setText(isAllShownSelected() ? getString(R.string.deselect_all) : getString(R.string.select_all));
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
        if (views.bottomBar == null) return;
        int n = selected.size();
        if (n == 0) {
            views.bottomBar.setVisibility(View.GONE);
        } else {
            views.bottomBar.setVisibility(View.VISIBLE);
            long bytes = 0;
            for (AppInfo a : allApps) if (selected.contains(a.pkg)) bytes += a.cache;
            views.bottomAction.setText(getString(R.string.clear_selected_n, n, Fmt.bytes(bytes)));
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
            views.safeToggle.setText(getString(R.string.safe_on, CleanEngine.SAFE_SET.size()));
            views.safeToggle.setTextColor(Ui.GREEN);
            views.safeToggle.setBackground(Ui.glassSuccess(this, 14));
            Ui.tintCompound(views.safeToggle, R.drawable.ic_shield, Ui.GREEN);
        } else {
            views.safeToggle.setText(getString(R.string.safe_off));
            views.safeToggle.setTextColor(Ui.GOLD);
            views.safeToggle.setBackground(Ui.glassGold(this, 14));
            Ui.tintCompound(views.safeToggle, R.drawable.ic_shield, Ui.GOLD);
        }
        if (settings != null) settings.syncSafe(safe);
    }

    private void selectNewApps() {
        int c = 0;
        for (AppInfo a : allApps) {
            if (a.isNew && selected.add(a.pkg)) c++;
        }
        if (adapter != null) adapter.notifyDataSetChanged();
        updateBottomBar();
        if (c > 0) Toast.makeText(this, getString(R.string.new_selected_toast, c), Toast.LENGTH_SHORT).show();
    }

    private void dismissNewBadges() {
        Prefs.dismissNew(this);
        for (AppInfo a : allApps) a.isNew = false;
        if (snap != null) snap.newCount = 0;
        updateNewBanner();
        adapter.notifyDataSetChanged();
    }
}
