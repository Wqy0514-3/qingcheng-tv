package com.qianyu.qingchengtv;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 历史记录列表（本机数据，可逐条打开、一键清空） */
public final class HistoryDialog {
    public interface OnOpen {
        void onOpen(String url);
    }

    private HistoryDialog() {}

    public static Dialog show(final Activity act, final HistoryStore store, final OnOpen onOpen) {
        return show(act, store, onOpen, null);
    }

    public static Dialog show(final Activity act, final HistoryStore store, final OnOpen onOpen, final Runnable onDismiss) {
        View root = LayoutInflater.from(act).inflate(R.layout.dialog_history, null);
        final LinearLayout list = root.findViewById(R.id.historyList);
        final TextView btnClear = root.findViewById(R.id.btnHistoryClear);
        final TextView btnClose = root.findViewById(R.id.btnHistoryClose);
        final Dialog d = Dialogs.base(act, root, 640);

        final Runnable rebuild = () -> {
            list.removeAllViews();
            List<HistoryStore.Item> items = store.recent(50);
            if (items.isEmpty()) {
                TextView empty = new TextView(act);
                empty.setText("暂无访问记录，去搜索点什么吧。");
                empty.setTextColor(0xFF9FB8B8);
                empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(0, Dialogs.dp(act, 90), 0, Dialogs.dp(act, 90));
                list.addView(empty, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                return;
            }
            for (final HistoryStore.Item it : items) {
                TextView row = new TextView(act);
                String title = it.title == null ? "" : it.title.trim();
                if (title.isEmpty()) title = hostOf(it.url);
                row.setText(title + "  ·  " + hostOf(it.url));
                row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                row.setTextColor(act.getColorStateList(R.color.row_text));
                row.setBackgroundResource(R.drawable.bg_row);
                row.setPadding(Dialogs.dp(act, 14), 0, Dialogs.dp(act, 14), 0);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setSingleLine(true);
                row.setEllipsize(TextUtils.TruncateAt.END);
                row.setFocusable(true);
                row.setClickable(true);
                row.setTypeface(Typeface.DEFAULT);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Dialogs.dp(act, 44));
                lp.topMargin = Dialogs.dp(act, 5);
                row.setLayoutParams(lp);
                row.setOnClickListener(v -> {
                    d.dismiss();
                    if (onOpen != null) onOpen.onOpen(it.url);
                });
                list.addView(row);
            }
        };
        rebuild.run();

        btnClear.setOnClickListener(v -> {
            store.clear();
            rebuild.run();
            btnClose.requestFocus();
        });
        btnClose.setOnClickListener(v -> d.dismiss());
        d.setOnDismissListener(di -> {
            if (onDismiss != null) onDismiss.run();
        });
        d.setOnShowListener(di -> {
            ScrollView sv = (ScrollView) list.getParent();
            if (sv != null) sv.scrollTo(0, 0);
            if (list.getChildCount() > 0 && list.getChildAt(0).isFocusable()) {
                list.getChildAt(0).requestFocus();
            } else {
                btnClose.requestFocus();
            }
        });
        Dialogs.showClamped(act, d, 640);
        return d;
    }

    static String hostOf(String url) {
        try {
            String h = Uri.parse(url).getHost();
            if (h == null) return url;
            return h.startsWith("www.") ? h.substring(4) : h;
        } catch (Exception e) {
            return url == null ? "" : url;
        }
    }
}