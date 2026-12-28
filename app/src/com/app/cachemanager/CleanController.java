package com.app.cachemanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Owns the cache-clearing flow: confirmation dialogs, progress overlay, background
 * cleanup, post-clean rescan and the final report. Activity state stays behind {@link Host}.
 */
final class CleanController {
    interface Host {
        void postUi(Runnable r);

        void postUiDelayed(Runnable r, long delayMs);

        void executeBg(Runnable r);

        boolean isAlive();

        boolean hasSnapshot();

        long currentTotalCache();

        List<AppInfo> allApps();

        Set<String> selected();

        String labelFor(String pkg);

        void onCleanApplied(Scanner.Snapshot after);

        void onCleanRootLost(Scanner.Snapshot after);
    }

    private static final int MP = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WC = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Activity activity;
    private final Host host;
    private final FrameLayout overlay;
    private final TextView overlayTitle, overlayDetail, overlayNote;
    private final ProgressBar overlayProgress;

    private boolean cleaning = false;

    CleanController(Activity activity, Host host) {
        this.activity = activity;
        this.host = host;
        this.overlay = new FrameLayout(activity);
        this.overlayTitle = Ui.text(activity, activity.getString(R.string.clean_title), 18.5f, Ui.TEXT, true);
        this.overlayDetail = Ui.text(activity, "", 13f, Ui.ACCENT, true);
        this.overlayProgress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        this.overlayNote = Ui.text(activity, activity.getString(R.string.clean_note), 11f, Ui.MUTED, false);
        buildOverlay();
    }

    View view() {
        return overlay;
    }

    boolean isCleaning() {
        return cleaning;
    }

    private void buildOverlay() {
        overlay.setBackgroundColor(0xE605080F);
        overlay.setElevation(Ui.dp(activity, 40));
        overlay.setClickable(true);
        overlay.setVisibility(View.GONE);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(activity, 22), Ui.dp(activity, 22), Ui.dp(activity, 22), Ui.dp(activity, 22));
        card.setBackground(Ui.glass(activity, 24));
        card.setElevation(Ui.dp(activity, 10));
        card.addView(overlayTitle);
        overlayDetail.setSingleLine(true);
        overlayDetail.setPadding(0, 0, 0, 0);
        card.addView(overlayDetail, marginLp(MP, WC, 8, 0, 0, 0));
        overlayProgress.setMax(1000);
        overlayProgress.setMinimumHeight(Ui.dp(activity, 6));
        overlayProgress.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        overlayProgress.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.CARD3));
        card.addView(overlayProgress, marginLp(MP, Ui.dp(activity, 6), Ui.dp(activity, 16), 0, 0, 0));
        card.addView(overlayNote, marginLp(MP, WC, 6, 0, 0, 0));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(MP, WC);
        clp.gravity = Gravity.CENTER;
        clp.setMargins(Ui.dp(activity, 28), 0, Ui.dp(activity, 28), 0);
        overlay.addView(card, clp);
    }

    void confirmClearAll() {
        if (cleaning || !host.hasSnapshot() || host.allApps().isEmpty()) return;
        boolean safe = Prefs.isSafeMode(activity);
        List<AppInfo> targets = new ArrayList<AppInfo>(host.allApps());
        int[] skipped = {0};
        final List<String> pkgs = CleanEngine.filterSafe(activity, targets, safe, skipped);
        final long bytes = sumCacheFor(targets, pkgs);
        if (pkgs.isEmpty() || bytes <= 0) {
            Toast.makeText(activity, activity.getString(R.string.toast_no_cache), Toast.LENGTH_SHORT).show();
            return;
        }
        String safeLine = safe
                ? activity.getString(R.string.confirm_safe_skipped, skipped[0])
                : activity.getString(R.string.confirm_safe_off);
        String msg = activity.getString(R.string.confirm_all_msg, pkgs.size(), Fmt.bytes(bytes), safeLine);
        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.confirm_all_title))
                .setMessage(msg)
                .setNegativeButton(activity.getString(R.string.cancel), null)
                .setPositiveButton(activity.getString(R.string.confirm_positive), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startClean(pkgs, bytes, activity.getString(R.string.scope_all));
                    }
                })
                .show();
        styleDialog(dlg);
    }

    void confirmClearSelected() {
        if (cleaning || host.selected().isEmpty()) return;
        List<AppInfo> targets = new ArrayList<AppInfo>();
        for (AppInfo a : host.allApps()) if (host.selected().contains(a.pkg)) targets.add(a);
        boolean safe = Prefs.isSafeMode(activity);
        int[] skipped = {0};
        final List<String> pkgs = CleanEngine.filterSafe(activity, targets, safe, skipped);
        final long bytes = sumCacheFor(targets, pkgs);
        if (pkgs.isEmpty()) {
            Toast.makeText(activity, activity.getString(R.string.toast_nothing_selected_clearable), Toast.LENGTH_SHORT).show();
            return;
        }
        String safeLine = (safe && skipped[0] > 0)
                ? activity.getString(R.string.confirm_selected_safe_skipped, skipped[0])
                : "";
        String msg = activity.getString(R.string.confirm_selected_msg, pkgs.size(), Fmt.bytes(bytes), safeLine);
        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.confirm_selected_title))
                .setMessage(msg)
                .setNegativeButton(activity.getString(R.string.cancel), null)
                .setPositiveButton(activity.getString(R.string.confirm_positive), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startClean(pkgs, bytes, activity.getString(R.string.scope_selected));
                    }
                })
                .show();
        styleDialog(dlg);
    }

    void confirmSingleClear(final AppInfo a) {
        if (cleaning) return;
        final List<String> pkgs = new ArrayList<String>();
        if (CleanRules.isValidPackage(a.pkg)) pkgs.add(a.pkg);
        if (pkgs.isEmpty()) return;
        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.confirm_single_title, a.label))
                .setMessage(activity.getString(R.string.confirm_single_msg, Fmt.bytes(a.cache)))
                .setNegativeButton(activity.getString(R.string.cancel), null)
                .setPositiveButton(activity.getString(R.string.confirm_positive), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startClean(pkgs, a.cache, activity.getString(R.string.scope_single));
                    }
                })
                .show();
        styleDialog(dlg);
    }

    private long sumCacheFor(List<AppInfo> targets, List<String> pkgs) {
        Set<String> set = new HashSet<String>(pkgs);
        long bytes = 0;
        for (AppInfo a : targets) {
            if (set.contains(a.pkg)) bytes += a.cache;
        }
        return bytes;
    }

    private void styleDialog(AlertDialog dlg) {
        try {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Ui.RED);
            dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Ui.MUTED);
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(Ui.GOLD);
        } catch (Throwable ignored) {
        }
    }

    private void startClean(final List<String> pkgs, final long expectedBytes, final String scopeLabel) {
        if (cleaning) return;
        cleaning = true;
        final long beforeTotal = host.currentTotalCache();
        overlayTitle.setText(activity.getString(R.string.clean_title));
        overlayDetail.setText(Fmt.ltr("0 / " + pkgs.size()));
        overlayProgress.setProgress(0);
        overlayNote.setText(activity.getString(R.string.clean_note));
        overlay.setVisibility(View.VISIBLE);
        CleanEngine.clearAsync(activity, pkgs, new CleanEngine.ProgressListener() {
            @Override
            public void onStart(final int total) {
                host.postUi(new Runnable() {
                    @Override
                    public void run() {
                        overlayDetail.setText(Fmt.ltr("0 / " + total));
                    }
                });
            }

            @Override
            public void onProgress(final int done, final int total, final String pkg) {
                host.postUi(new Runnable() {
                    @Override
                    public void run() {
                        overlayProgress.setProgress(total > 0 ? (int) (done * 1000L / total) : 0);
                        String lbl = host.labelFor(pkg);
                        overlayDetail.setText(Fmt.ltr(done + " / " + total) + (lbl.isEmpty() ? "" : " • " + lbl));
                    }
                });
            }
        }, new CleanEngine.DoneListener() {
            @Override
            public void onDone(final CleanEngine.Outcome o) {
                host.postUi(new Runnable() {
                    @Override
                    public void run() {
                        overlayTitle.setText(activity.getString(R.string.clean_refreshing_title));
                        overlayDetail.setText(activity.getString(R.string.clean_refreshing_detail));
                        overlayProgress.setProgress(1000);
                        overlayNote.setText(activity.getString(R.string.clean_moments));
                        host.postUiDelayed(new Runnable() {
                            @Override
                            public void run() {
                                if (!host.isAlive()) return;
                                host.executeBg(new Runnable() {
                                    @Override
                                    public void run() {
                                        final Scanner.Snapshot after = Scanner.scan(activity.getApplicationContext());
                                        host.postUi(new Runnable() {
                                            @Override
                                            public void run() {
                                                cleaning = false;
                                                overlay.setVisibility(View.GONE);
                                                finishClean(o, after, beforeTotal, expectedBytes, scopeLabel);
                                            }
                                        });
                                    }
                                });
                            }
                        }, 900);
                    }
                });
            }
        });
    }

    private void finishClean(CleanEngine.Outcome o, Scanner.Snapshot after, long beforeTotal, long expectedBytes, String scopeLabel) {
        if (after.rootOk) {
            host.onCleanApplied(after);
        } else {
            host.onCleanRootLost(after);
        }
        long freed = expectedBytes;
        if (after.rootOk) {
            long diff = beforeTotal - after.totalCache;
            if (diff > 0) freed = diff;
        }
        StringBuilder m = new StringBuilder();
        if (o.ok || o.completed > 0) {
            m.append(activity.getString(R.string.done_msg, o.completed, o.total, scopeLabel, Fmt.bytes(freed),
                    String.format(Locale.US, "%.1f", o.elapsedMs / 1000.0)));
            if (!o.ok) {
                String warn = o.errorRes != 0 ? activity.getString(o.errorRes) : activity.getString(R.string.incomplete_error);
                m.append(activity.getString(R.string.done_warn_suffix, warn));
            }
        } else {
            String err = o.errorRes != 0 ? activity.getString(o.errorRes) : activity.getString(R.string.unknown_error);
            m.append(activity.getString(R.string.done_failed_msg, err));
        }
        new AlertDialog.Builder(activity)
                .setTitle(activity.getString(o.ok ? R.string.done_title_ok : R.string.done_title_warn))
                .setMessage(m.toString())
                .setPositiveButton(activity.getString(R.string.ok), null)
                .show();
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
