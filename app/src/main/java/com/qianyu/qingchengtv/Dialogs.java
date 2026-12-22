package com.qianyu.qingchengtv;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;

/** 对话框公共样式与消息弹窗（全部本地 View，无 WebView） */
final class Dialogs {
    private Dialogs() {}

    private static final String TAG_LAYER = "qctv_dialog_layer";
    private static final String TAG_CURSOR = "qctv_dialog_cursor";
    private static final String TAG_HINT = "qctv_dialog_cursor_hint";

    static int dp(Activity act, int v) {
        return Math.round(v * act.getResources().getDisplayMetrics().density);
    }

    /** 统一风格的暗色面板 Dialog：背景透明、居中、指定 dp 宽度、带暗色遮罩；内容自动支持滚动 */
    static Dialog base(Activity act, View content, int widthDp) {
        Dialog d = new Dialog(act, android.R.style.Theme_Material_Dialog_Alert);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View shown = content;
        if (!(content instanceof ScrollView)) {
            ScrollView sv = new ScrollView(act);
            sv.setFillViewport(false);
            sv.setVerticalScrollBarEnabled(false);
            sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
            sv.addView(content, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            shown = sv;
        }
        // 弹窗内容外面套一层 FrameLayout，叠一个虚拟鼠标箭头（只在弹窗内坐标范围内移动）
        FrameLayout layer = new FrameLayout(act);
        layer.setTag(TAG_LAYER);
        layer.addView(shown, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ImageView cursor = new ImageView(act);
        cursor.setTag(TAG_CURSOR);
        cursor.setImageResource(R.drawable.ic_mouse_cursor);
        cursor.setVisibility(View.GONE);
        cursor.setClickable(false);
        cursor.setFocusable(false);
        cursor.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                dp(act, 44), dp(act, 44), Gravity.TOP | Gravity.START);
        layer.addView(cursor, clp);

        // v1.1.8：弹窗内鼠标 10 秒无操作隐藏后的小提示条（右下角，按任意键唤回鼠标）
        TextView hint = new TextView(act);
        hint.setTag(TAG_HINT);
        hint.setText("● 鼠标已隐藏 · 按任意键显示");
        hint.setTextColor(0xFFD6E8E6);
        hint.setTextSize(12f);
        hint.setPadding(dp(act, 10), dp(act, 5), dp(act, 10), dp(act, 5));
        hint.setBackgroundResource(R.drawable.bg_hud);
        hint.setClickable(false);
        hint.setFocusable(false);
        hint.setVisibility(View.GONE);
        hint.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        hlp.setMargins(dp(act, 12), dp(act, 8), dp(act, 12), dp(act, 8));
        layer.addView(hint, hlp);

        d.setContentView(layer);
        d.setCanceledOnTouchOutside(false);
        // 弹窗内虚拟鼠标：激活时由 DialogCursor 接管方向键 / 确认键；未激活返回 false，沿用原有焦点导航
        d.setOnKeyListener((dlg, keyCode, event) -> DialogCursor.onKey(d, keyCode, event));
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.68f;
            lp.width = dp(act, widthDp);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            w.setAttributes(lp);
        }
        return d;
    }

    /** 显示对话框；当内容高度超过屏幕时限制为屏幕高度的 96%，由 ScrollView 滚动，按钮不会被挤出屏幕 */
    static void showClamped(Activity act, Dialog d, int widthDp) {
        try {
            if (act == null || act.isFinishing() || act.isDestroyed() || d == null) {
                if (d != null) try { d.dismiss(); } catch (Throwable ignored) {}
                return;
            }
            d.show();
        } catch (Throwable t) {
            try { if (d != null) d.dismiss(); } catch (Throwable ignored) {}
            return;
        }
        try {
            Window w = d.getWindow();
            if (w != null) {
                int screenH = act.getResources().getDisplayMetrics().heightPixels;
                int maxH = (int) (screenH * 0.96f);
                View dv = w.getDecorView();
                if (dv.getHeight() > maxH) {
                    w.setLayout(dp(act, widthDp), maxH);
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            if (act instanceof MainActivity && d.getWindow() != null) {
                View dv = d.getWindow().getDecorView();
                View layer = dv.findViewWithTag(TAG_LAYER);
                View cursor = dv.findViewWithTag(TAG_CURSOR);
                TextView hint = dv.findViewWithTag(TAG_HINT);
                if (layer instanceof FrameLayout && cursor instanceof ImageView) {
                    DialogCursor.attach((MainActivity) act, d, (FrameLayout) layer, (ImageView) cursor, hint);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    static Dialog message(final Activity act, String title, String text) {
        return message(act, title, text, null);
    }

    static Dialog message(final Activity act, String title, String text, final Runnable onDismiss) {
        View v = LayoutInflater.from(act).inflate(R.layout.dialog_message, null);
        ((TextView) v.findViewById(R.id.msgTitle)).setText(title);
        ((TextView) v.findViewById(R.id.msgText)).setText(text);
        final Dialog d = base(act, v, 580);
        final View ok = v.findViewById(R.id.btnMsgOk);
        ok.setOnClickListener(x -> d.dismiss());
        d.setOnDismissListener(di -> {
            if (onDismiss != null) onDismiss.run();
        });
        d.setOnShowListener(di -> ok.post(ok::requestFocus));
        showClamped(act, d, 580);
        return d;
    }
}