package com.app.cachemanager;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class AppAdapter extends BaseAdapter {
    interface RowListener {
        void onToggle(AppInfo a, boolean checked);

        void onRowClick(AppInfo a);

        void onRowLongClick(AppInfo a);
    }

    private static final class Holder {
        View root;
        LinearLayout card;
        CheckBox check;
        ImageView icon;
        TextView name;
        TextView badge;
        TextView pkg;
        TextView size;
        TextView pct;
        ShareBar share;
    }

    private final Context ctx;
    private final Set<String> selected;
    private final RowListener listener;
    private final List<AppInfo> items = new ArrayList<AppInfo>();
    private long totalCache = 1;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean notifyScheduled;

    AppAdapter(Context c, Set<String> selected, RowListener l) {
        this.ctx = c;
        this.selected = selected;
        this.listener = l;
        IconLoader.setListener(new Runnable() {
            @Override
            public void run() {
                if (notifyScheduled) return;
                notifyScheduled = true;
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        notifyScheduled = false;
                        notifyDataSetChanged();
                    }
                }, 140);
            }
        });
    }

    void setData(List<AppInfo> data, long totalCache) {
        items.clear();
        if (data != null) items.addAll(data);
        this.totalCache = Math.max(1, totalCache);
        notifyDataSetChanged();
    }

    void detach() {
        IconLoader.setListener(null);
        main.removeCallbacksAndMessages(null);
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public AppInfo getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        final AppInfo item = items.get(position);
        Holder h;
        if (convertView == null) {
            h = buildHolder();
            convertView = h.root;
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }
        bind(h, item);
        return convertView;
    }

    private Holder buildHolder() {
        final Holder h = new Holder();
        FrameLayout outer = new FrameLayout(ctx);
        outer.setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 4), Ui.dp(ctx, 12), Ui.dp(ctx, 4));

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.glass(ctx, 18));
        card.setElevation(Ui.dp(ctx, 1));
        outer.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(ctx, 6), Ui.dp(ctx, 10), Ui.dp(ctx, 12), Ui.dp(ctx, 8));
        card.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        CheckBox cb = new CheckBox(ctx);
        cb.setButtonTintList(ColorStateList.valueOf(Ui.ACCENT));
        cb.setGravity(Gravity.CENTER);
        row.addView(cb, new LinearLayout.LayoutParams(Ui.dp(ctx, 40), Ui.dp(ctx, 44)));

        ImageView icon = new ImageView(ctx);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(ctx, 46), Ui.dp(ctx, 46));
        ilp.setMarginEnd(Ui.dp(ctx, 10));
        row.addView(icon, ilp);

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout nameRow = new LinearLayout(ctx);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = Ui.text(ctx, "", 15f, Ui.TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        nameRow.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = Ui.text(ctx, ctx.getString(R.string.badge_new), 10f, Ui.GREEN, true);
        badge.setPadding(Ui.dp(ctx, 7), Ui.dp(ctx, 2), Ui.dp(ctx, 7), Ui.dp(ctx, 2));
        badge.setBackground(Ui.pill(ctx, Ui.GREEN_BG, Ui.GREEN_BORDER));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMarginStart(Ui.dp(ctx, 6));
        nameRow.addView(badge, blp);
        col.addView(nameRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView pkg = Ui.text(ctx, "", 11f, Ui.MUTED, false);
        pkg.setSingleLine(true);
        pkg.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(ctx, 2);
        col.addView(pkg, plp);

        TextView pct = Ui.text(ctx, "", 10.5f, Ui.MUTED, false);
        pct.setGravity(Gravity.START);
        LinearLayout.LayoutParams pclp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pclp.topMargin = Ui.dp(ctx, 2);
        col.addView(pct, pclp);

        LinearLayout end = new LinearLayout(ctx);
        end.setOrientation(LinearLayout.VERTICAL);
        end.setGravity(Gravity.END);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.setMarginStart(Ui.dp(ctx, 8));
        elp.gravity = Gravity.TOP;
        row.addView(end, elp);

        TextView size = Ui.text(ctx, "", 15f, Ui.GOLD, true);
        size.setGravity(Gravity.END);
        end.addView(size);

        ShareBar share = new ShareBar(ctx);
        LinearLayout.LayoutParams shp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 2));
        shp.setMargins(Ui.dp(ctx, 12), 0, Ui.dp(ctx, 12), Ui.dp(ctx, 8));
        card.addView(share, shp);

        h.root = outer;
        h.card = card;
        h.check = cb;
        h.icon = icon;
        h.name = name;
        h.badge = badge;
        h.pkg = pkg;
        h.size = size;
        h.pct = pct;
        h.share = share;

        card.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.985f).scaleY(0.985f).setDuration(90L).start();
                } else if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(130L).start();
                }
                return false;
            }
        });
        return h;
    }

    private void bind(final Holder h, final AppInfo a) {
        h.name.setText(a.label);
        h.pkg.setText(a.pkg);
        boolean hasCache = a.cache > 0;
        if (hasCache) {
            h.size.setVisibility(View.VISIBLE);
            h.size.setText(Fmt.bytes(a.cache));
            h.size.setTextColor(Ui.GOLD);
            h.pct.setText(ctx.getString(R.string.row_pct, Fmt.pct(a.cache * 100.0 / totalCache)));
        } else {
            h.size.setVisibility(View.GONE);
            h.pct.setText(ctx.getString(R.string.row_no_cache));
        }
        h.badge.setVisibility(a.isNew ? View.VISIBLE : View.GONE);
        h.share.setShare(hasCache ? a.cache / (float) totalCache : 0f);
        h.card.setBackground(selected.contains(a.pkg) ? Ui.glassSelected(ctx, 18) : Ui.glass(ctx, 18));

        h.check.setOnCheckedChangeListener(null);
        h.check.setChecked(selected.contains(a.pkg));
        h.check.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                // Update the card highlight immediately; a full adapter rebind is not needed for a checkbox tap.
                h.card.setBackground(isChecked ? Ui.glassSelected(ctx, 18) : Ui.glass(ctx, 18));
                listener.onToggle(a, isChecked);
            }
        });

        Bitmap bmp = IconLoader.peek(a.pkg);
        if (bmp != null) {
            h.icon.setImageBitmap(bmp);
        } else {
            h.icon.setImageBitmap(IconLoader.placeholder(ctx, a.pkg, a.label));
            IconLoader.request(ctx, a.pkg, a.label);
        }

        h.root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onRowClick(a);
            }
        });
        h.root.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                listener.onRowLongClick(a);
                return true;
            }
        });
    }
}
