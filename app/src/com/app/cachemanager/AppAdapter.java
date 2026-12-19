package com.app.cachemanager;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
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
import java.util.Locale;
import java.util.Set;

final class AppAdapter extends BaseAdapter {
    interface RowListener {
        void onToggle(AppInfo a, boolean checked);

        void onRowClick(AppInfo a);

        void onRowLongClick(AppInfo a);
    }

    private static final class Holder {
        View root;
        CheckBox check;
        ImageView icon;
        TextView name;
        TextView badge;
        TextView pkg;
        TextView size;
        TextView pct;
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
        outer.setPadding(Ui.dp(ctx, 14), Ui.dp(ctx, 5), Ui.dp(ctx, 14), Ui.dp(ctx, 5));

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(ctx, 6), Ui.dp(ctx, 10), Ui.dp(ctx, 12), Ui.dp(ctx, 10));
        row.setBackground(Ui.roundStroke(Ui.CARD, Ui.dp(ctx, 16), Ui.BORDER, 1));
        outer.addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        CheckBox cb = new CheckBox(ctx);
        cb.setButtonTintList(ColorStateList.valueOf(Ui.GOLD));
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
        badge.setPadding(Ui.dp(ctx, 6), Ui.dp(ctx, 1), Ui.dp(ctx, 6), Ui.dp(ctx, 1));
        badge.setBackground(Ui.roundStroke(Ui.GREEN_BG, Ui.dp(ctx, 8), Ui.GREEN_BORDER, 1));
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

        h.root = outer;
        h.check = cb;
        h.icon = icon;
        h.name = name;
        h.badge = badge;
        h.pkg = pkg;
        h.size = size;
        h.pct = pct;
        return h;
    }

    private void bind(final Holder h, final AppInfo a) {
        h.name.setText(a.label);
        h.pkg.setText(a.pkg);
        if (a.cache > 0) {
            h.size.setVisibility(View.VISIBLE);
            h.size.setText(Fmt.bytes(a.cache));
            h.size.setTextColor(Ui.GOLD);
            h.pct.setText(ctx.getString(R.string.row_pct, Fmt.pct(a.cache * 100.0 / totalCache)));
        } else {
            h.size.setVisibility(View.GONE);
            h.pct.setText(ctx.getString(R.string.row_no_cache));
        }
        h.badge.setVisibility(a.isNew ? View.VISIBLE : View.GONE);

        h.check.setOnCheckedChangeListener(null);
        h.check.setChecked(selected.contains(a.pkg));
        h.check.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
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
