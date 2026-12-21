package com.app.cachemanager;

import android.app.Activity;
import android.view.View;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Owns the app list state (loaded apps, filtered view, selection, search query and
 * sort mode) and keeps the list adapter, section header, empty footer and selection
 * bar in sync. Activity-level data loading stays in the host.
 */
final class AppListController {
    interface Host {
        boolean rootGranted();

        long totalCache();

        void onRowClick(AppInfo a);
    }

    private final Activity activity;
    private final Host host;
    private final DashboardBuilder.Views views;
    private final List<AppInfo> allApps = new ArrayList<AppInfo>();
    private List<AppInfo> shownApps = new ArrayList<AppInfo>();
    private final Set<String> selected = new LinkedHashSet<String>();
    private String query = "";
    private int sortMode = 0; // 0 = cache desc, 1 = name
    private final AppAdapter adapter;

    AppListController(Activity activity, DashboardBuilder.Views views, final Host host) {
        this.activity = activity;
        this.host = host;
        this.views = views;
        this.adapter = new AppAdapter(activity, selected, new AppAdapter.RowListener() {
            @Override
            public void onToggle(AppInfo a, boolean checked) {
                if (checked) selected.add(a.pkg);
                else selected.remove(a.pkg);
                updateBottomBar();
            }

            @Override
            public void onRowClick(AppInfo a) {
                host.onRowClick(a);
            }

            @Override
            public void onRowLongClick(AppInfo a) {
                toggleSelection(a);
            }
        });
        views.listView.setAdapter(adapter);
    }

    boolean isEmpty() {
        return allApps.isEmpty();
    }

    List<AppInfo> allApps() {
        return allApps;
    }

    Set<String> selected() {
        return selected;
    }

    boolean isSelected(String pkg) {
        return selected.contains(pkg);
    }

    String labelFor(String pkg) {
        if (pkg == null) return "";
        for (AppInfo a : allApps) if (pkg.equals(a.pkg)) return a.label;
        return pkg;
    }

    void setApps(List<AppInfo> apps) {
        allApps.clear();
        if (apps != null) allApps.addAll(apps);
        Set<String> alive = new HashSet<String>();
        for (AppInfo a : allApps) alive.add(a.pkg);
        selected.retainAll(alive);
        applyFilter();
        updateBottomBar();
    }

    void clearApps() {
        allApps.clear();
        shownApps = new ArrayList<AppInfo>();
        selected.clear();
        adapter.setData(new ArrayList<AppInfo>(), 1);
        views.sectionTitle.setText(activity.getString(R.string.section_apps));
        applyEmptyFooter();
        updateBottomBar();
    }

    void setQuery(String q) {
        query = q == null ? "" : q;
        applyFilter();
    }

    void toggleSort() {
        sortMode = 1 - sortMode;
        updateSortButton();
        applyFilter();
    }

    void toggleSelectAll() {
        if (shownApps.isEmpty()) return;
        if (isAllShownSelected()) {
            for (AppInfo a : shownApps) selected.remove(a.pkg);
        } else {
            for (AppInfo a : shownApps) selected.add(a.pkg);
        }
        adapter.notifyDataSetChanged();
        updateBottomBar();
    }

    void toggleSelection(AppInfo a) {
        if (!selected.remove(a.pkg)) selected.add(a.pkg);
        adapter.notifyDataSetChanged();
        updateBottomBar();
    }

    void clearSelection() {
        selected.clear();
        adapter.notifyDataSetChanged();
        updateBottomBar();
    }

    void selectNewApps() {
        int c = 0;
        for (AppInfo a : allApps) {
            if (a.isNew && selected.add(a.pkg)) c++;
        }
        adapter.notifyDataSetChanged();
        updateBottomBar();
        if (c > 0) {
            Toast.makeText(activity, activity.getString(R.string.new_selected_toast, c), Toast.LENGTH_SHORT).show();
        }
    }

    void notifyChanged() {
        adapter.notifyDataSetChanged();
    }

    void updateBottomBar() {
        if (views.bottomBar == null) return;
        int n = selected.size();
        if (n == 0) {
            views.bottomBar.setVisibility(View.GONE);
        } else {
            views.bottomBar.setVisibility(View.VISIBLE);
            long bytes = 0;
            for (AppInfo a : allApps) if (selected.contains(a.pkg)) bytes += a.cache;
            views.bottomAction.setText(activity.getString(R.string.clear_selected_n, n, Fmt.bytes(bytes)));
        }
        updateSelectAllLabel();
    }

    void detach() {
        adapter.detach();
    }

    private void applyFilter() {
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
        adapter.setData(f, Math.max(1, host.totalCache()));
        if (allApps.isEmpty()) {
            views.sectionTitle.setText(activity.getString(R.string.section_apps));
        } else if (q.isEmpty()) {
            views.sectionTitle.setText(activity.getString(R.string.section_apps_count, f.size()));
        } else {
            views.sectionTitle.setText(activity.getString(R.string.section_search_count, f.size(), allApps.size()));
        }
        applyEmptyFooter();
        updateSelectAllLabel();
    }

    private void applyEmptyFooter() {
        if (views.emptyFooter == null) return;
        if (allApps.isEmpty()) {
            views.emptyFooter.setVisibility(View.VISIBLE);
            views.emptyFooter.setText(activity.getString(
                    host.rootGranted() ? R.string.empty_loading : R.string.empty_root));
        } else if (shownApps.isEmpty()) {
            views.emptyFooter.setVisibility(View.VISIBLE);
            views.emptyFooter.setText(activity.getString(R.string.empty_search));
        } else {
            views.emptyFooter.setVisibility(View.GONE);
        }
    }

    private boolean isAllShownSelected() {
        if (shownApps.isEmpty()) return false;
        for (AppInfo a : shownApps) if (!selected.contains(a.pkg)) return false;
        return true;
    }

    private void updateSelectAllLabel() {
        if (views.selectAllBtn == null) return;
        views.selectAllBtn.setText(activity.getString(
                isAllShownSelected() ? R.string.deselect_all : R.string.select_all));
    }

    private void updateSortButton() {
        if (views.sortBtn == null) return;
        views.sortBtn.setText(activity.getString(
                sortMode == 1 ? R.string.sort_name_short : R.string.sort_cache_short));
        views.sortBtn.setContentDescription(activity.getString(
                sortMode == 1 ? R.string.sort_name : R.string.sort_cache));
    }
}
