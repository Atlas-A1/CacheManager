package com.app.cachemanager;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

/**
 * Keeps the "selected apps" pane pinned to the end half of the list area.
 * When the list header is visible the pane starts right under the section header;
 * once the header scrolls away the pane sticks to the top of the list viewport.
 */
final class SplitPane {
    interface Listener {
        void onSplitLayout(boolean active, int insetPx);
    }

    private final Activity activity;
    private final FrameLayout host;
    private final ListView mainList;
    private final View listHeader;
    private final View sectionRow;
    private final LinearLayout pane;
    private final LinearLayout paneHeader;
    private final TextView emptyFooter;
    private Listener listener;
    private boolean active;
    private int insetPx;
    private boolean hasInset;
    private int appliedPadEnd = -1;
    private int appliedHeaderMin = -1;

    SplitPane(Activity activity, FrameLayout host, ListView mainList, View listHeader, View sectionRow,
              LinearLayout pane, LinearLayout paneHeader, TextView emptyFooter) {
        this.activity = activity;
        this.host = host;
        this.mainList = mainList;
        this.listHeader = listHeader;
        this.sectionRow = sectionRow;
        this.pane = pane;
        this.paneHeader = paneHeader;
        this.emptyFooter = emptyFooter;

        mainList.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {
            }

            @Override
            public void onScroll(AbsListView view, int firstVisibleItem, int visibleItemCount, int totalItemCount) {
                if (active) refresh();
            }
        });
        host.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                    refresh();
                }
            }
        });
    }

    void setListener(Listener l) {
        listener = l;
    }

    boolean isActive() {
        return active;
    }

    void setActive(boolean value) {
        if (active != value) {
            active = value;
            pane.setVisibility(active ? View.VISIBLE : View.GONE);
            applyEndPadding(-1);
        }
        refresh();
    }

    void refresh() {
        int w = host.getWidth();
        int h = host.getHeight();
        if (w <= 0 || h <= 0) return;
        int half = w / 2;
        int dp12 = Ui.dp(activity, 12);

        if (!active) {
            applyEndPadding(0);
            if (!hasInset || insetPx != 0) {
                hasInset = true;
                insetPx = 0;
                if (listener != null) listener.onSplitLayout(false, 0);
            }
            return;
        }

        int top = 0;
        if (listHeader != null && sectionRow != null && listHeader.getHeight() > 0) {
            top = listHeader.getTop() + sectionRow.getTop();
        }
        if (top < 0) top = 0;
        if (top > h) top = h;
        int paneHeight = h - top;

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pane.getLayoutParams();
        if (lp.width != half || lp.height != paneHeight || lp.topMargin != top) {
            lp.width = half;
            lp.height = paneHeight;
            lp.topMargin = top;
            lp.gravity = Gravity.END | Gravity.TOP;
            pane.setLayoutParams(lp);
        }

        int sectionH = sectionRow != null ? sectionRow.getHeight() : 0;
        if (sectionH > 0 && appliedHeaderMin != sectionH) {
            appliedHeaderMin = sectionH;
            paneHeader.setMinimumHeight(sectionH);
        }

        // Leave the full-width header content inside the start half of the list.
        applyEndPadding(Math.max(0, half - dp12));

        if (!hasInset || insetPx != half) {
            hasInset = true;
            insetPx = half;
            if (listener != null) listener.onSplitLayout(true, half);
        }
    }

    private void applyEndPadding(int endPad) {
        if (appliedPadEnd == endPad) return;
        appliedPadEnd = endPad;
        int dp5 = Ui.dp(activity, 5);
        int dp10 = Ui.dp(activity, 10);
        int dp2 = Ui.dp(activity, 2);
        if (sectionRow != null) sectionRow.setPaddingRelative(dp5, dp10, Math.max(0, endPad), dp2);
        if (emptyFooter != null) {
            if (endPad > 0) {
                emptyFooter.setPaddingRelative(Ui.dp(activity, 8), Ui.dp(activity, 14),
                        endPad + Ui.dp(activity, 20), Ui.dp(activity, 24));
            } else {
                emptyFooter.setPaddingRelative(Ui.dp(activity, 20), Ui.dp(activity, 14),
                        Ui.dp(activity, 20), Ui.dp(activity, 24));
            }
        }
    }
}
