package com.qianyu.qingchengtv;

import android.app.Dialog;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;

/**
 * 弹窗里的虚拟鼠标：箭头叠加在弹窗内容层上，方向键移动、确认键点击弹窗按钮。
 * 同时供电视遥控器按键（Dialog OnKeyListener）与手机遥控指令（方向/确认/返回）调用。
 */
final class DialogCursor {
    private DialogCursor() {}

    private static final class Session {
        final MainActivity act;
        final Dialog dialog;
        final FrameLayout layer;
        final ImageView cursor;
        final TextView hint;
        final Handler handler = new Handler(Looper.getMainLooper());
        int size = 0;
        float hotX = 0f, hotY = 0f;
        float x = 40f, y = 40f;
        boolean positioned = false;
        boolean visible = false;
        int dir = 0;
        long holdStart = 0;
        boolean detached = false;
        final Runnable repeat = new Runnable() {
            @Override
            public void run() {
                if (detached || !visible || dir == 0) return;
                long held = SystemClock.uptimeMillis() - holdStart;
                float mult = 1f + Math.min(0.9f, held / 1700f);
                moveByDir(Session.this, dir, mult);
                handler.postDelayed(this, 65);
            }
        };

        Session(MainActivity act, Dialog dialog, FrameLayout layer, ImageView cursor, TextView hint) {
            this.act = act;
            this.dialog = dialog;
            this.layer = layer;
            this.cursor = cursor;
            this.hint = hint;
        }
    }

    private static final LinkedHashMap<Dialog, Session> SESSIONS = new LinkedHashMap<>();
    /** v1.1.8：弹窗内鼠标也跟随"10 秒无操作自动隐藏"；隐藏时弹窗右下角显示小提示条 */
    private static boolean idleHiddenAll = false;
    /** 提示条只短暂显示几秒，之后自动消失（鼠标保持隐藏） */
    private static boolean hintVisibleAll = false;

    static void setIdleHiddenAll(boolean hidden) {
        idleHiddenAll = hidden;
        if (!hidden) hintVisibleAll = false;
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            if (s == null || s.detached) continue;
            if (hidden) cancelHold(s);
            try { refreshAll(s.act); } catch (Throwable ignored) {}
        }
    }

    static void setHintVisibleAll(boolean visible) {
        hintVisibleAll = visible;
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            if (s == null || s.detached) continue;
            try { refreshAll(s.act); } catch (Throwable ignored) {}
        }
    }

    static void attach(MainActivity act, Dialog dialog, FrameLayout layer, ImageView cursor, TextView hint) {
        if (act == null || dialog == null || layer == null || cursor == null) return;
        if (act.isFinishing() || act.isDestroyed()) return;
        if (SESSIONS.containsKey(dialog)) return;
        cursor.setImageResource(R.drawable.ic_mouse_cursor);
        cursor.setClickable(false);
        cursor.setFocusable(false);
        cursor.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cursor.setVisibility(View.GONE);
        final Session s = new Session(act, dialog, layer, cursor, hint);
        SESSIONS.put(dialog, s);
        layer.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (s.detached) return;
            ensureSize(s);
            if (!s.positioned) centerIfNeeded(s);
            else clampPosition(s);
            applyPosition(s);
        });
        layer.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                detach(dialog);
            }
        });
        layer.post(() -> {
            if (s.detached) return;
            ensureSize(s);
            if (!s.positioned) centerIfNeeded(s);
            refreshAll(act);
        });
        refreshAll(act);
    }

    static void detach(Dialog dialog) {
        Session s = SESSIONS.remove(dialog);
        if (s == null) return;
        s.detached = true;
        s.visible = false;
        cancelHold(s);
        s.handler.removeCallbacksAndMessages(null);
        try {
            s.cursor.setVisibility(View.GONE);
        } catch (Throwable ignored) {
        }
        if (s.act != null && !s.act.isFinishing() && !s.act.isDestroyed()) {
            s.act.setDialogShowing(top() != null);
            if (top() == null) {
                idleHiddenAll = false;
                hintVisibleAll = false;
                try { s.act.onCursorActivity(); } catch (Throwable ignored) {}
            }
        }
    }

    static boolean hasDialogs() {
        return top() != null;
    }

    private static Session top() {
        Session last = null;
        for (Session s : SESSIONS.values()) {
            if (s == null || s.detached || s.dialog == null) continue;
            try {
                if (s.dialog.isShowing()) last = s;
            } catch (Throwable ignored) {
            }
        }
        return last;
    }

    static void refreshAll(MainActivity act) {
        if (act == null) return;
        boolean active = act.isDialogCursorActive();
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            if (s == null || s.detached) continue;
            boolean showing = false;
            try {
                showing = s.dialog.isShowing();
            } catch (Throwable ignored) {
            }
            boolean show = showing && active && !idleHiddenAll;
            if (show) {
                ensureSize(s);
                if (!s.positioned) centerIfNeeded(s);
                clampPosition(s);
                applyPosition(s);
            } else {
                cancelHold(s);
            }
            int vis = show ? View.VISIBLE : View.GONE;
            if (s.cursor.getVisibility() != vis) s.cursor.setVisibility(vis);
            s.visible = show;
            if (s.hint != null) {
                boolean showHint = showing && active && idleHiddenAll && hintVisibleAll;
                int hv = showHint ? View.VISIBLE : View.GONE;
                if (s.hint.getVisibility() != hv) s.hint.setVisibility(hv);
                if (showHint) {
                    try { s.hint.bringToFront(); } catch (Throwable ignored) {}
                }
            }
        }
        act.setDialogShowing(top() != null);
    }

    private static void ensureSize(Session s) {
        if (s.layer == null || s.cursor == null) return;
        int w = s.layer.getWidth(), h = s.layer.getHeight();
        if (w <= 0 || h <= 0) return;
        int base = Math.min(w, h);
        int cs = Math.max(26, Math.min(64, Math.round(base * 0.058f)));
        if (cs != s.size) {
            s.size = cs;
            ViewGroup.LayoutParams lp = s.cursor.getLayoutParams();
            if (lp != null) {
                lp.width = cs;
                lp.height = cs;
                s.cursor.setLayoutParams(lp);
            }
            s.hotX = cs * (3.5f / 24f);
            s.hotY = cs * (2.0f / 24f);
        }
    }

    private static void centerIfNeeded(Session s) {
        if (s.layer == null) return;
        int w = s.layer.getWidth(), h = s.layer.getHeight();
        if (w <= 0 || h <= 0) return;
        s.x = w * 0.5f;
        s.y = h * 0.5f;
        s.positioned = true;
        clampPosition(s);
        applyPosition(s);
    }

    private static void clampPosition(Session s) {
        int w = s.layer.getWidth(), h = s.layer.getHeight();
        if (w <= 0 || h <= 0) return;
        float minX = s.hotX;
        float maxX = Math.max(minX, w - (s.size - s.hotX));
        float minY = s.hotY;
        float maxY = Math.max(minY, h - (s.size - s.hotY));
        s.x = clampf(s.x, minX, maxX);
        s.y = clampf(s.y, minY, maxY);
    }

    private static void applyPosition(Session s) {
        if (s.cursor == null) return;
        s.cursor.setTranslationX(s.x - s.hotX);
        s.cursor.setTranslationY(s.y - s.hotY);
    }

    private static float clampf(float v, float min, float max) {
        if (max < min) return min;
        return v < min ? min : (v > max ? max : v);
    }

    static boolean onKey(Dialog dialog, int keyCode, KeyEvent event) {
        Session s = SESSIONS.get(dialog);
        if (s == null || s.detached || !s.act.isDialogCursorActive()) return false;
        int action = event.getAction();
        if (action == KeyEvent.ACTION_DOWN) {
            try { s.act.onCursorActivity(); } catch (Throwable ignored) {}
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (action == KeyEvent.ACTION_DOWN) {
                    if (event.getRepeatCount() == 0) startHold(s, keyCode);
                } else if (action == KeyEvent.ACTION_UP) {
                    stopHold(s, keyCode);
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) click(s);
                return true;
            default:
                return false;
        }
    }

    private static void startHold(Session s, int keyCode) {
        cancelHold(s);
        s.dir = keyCode;
        s.holdStart = SystemClock.uptimeMillis();
        moveByDir(s, keyCode, 1f);
        s.handler.postDelayed(s.repeat, 320);
    }

    private static void stopHold(Session s, int keyCode) {
        if (s.dir == keyCode) cancelHold(s);
    }

    private static void cancelHold(Session s) {
        s.dir = 0;
        s.handler.removeCallbacks(s.repeat);
    }

    private static void moveByDir(Session s, int keyCode, float mult) {
        try { s.act.onCursorActivity(); } catch (Throwable ignored) {}
        int w = s.layer.getWidth(), h = s.layer.getHeight();
        if (w <= 0 || h <= 0) {
            s.layer.post(() -> {
                if (!s.detached) {
                    centerIfNeeded(s);
                    refreshAll(s.act);
                }
            });
            return;
        }
        ensureSize(s);
        if (!s.positioned) centerIfNeeded(s);
        float minX = s.hotX;
        float maxX = Math.max(minX, w - (s.size - s.hotX));
        float minY = s.hotY;
        float maxY = Math.max(minY, h - (s.size - s.hotY));
        float step = Math.max(20f, Math.min(w, h) * 0.045f) * mult;
        float oldX = s.x, oldY = s.y;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                s.x -= step;
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                s.x += step;
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                s.y -= step;
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                s.y += step;
                break;
            default:
                return;
        }
        clampPosition(s);
        applyPosition(s);
        boolean edgeTop = keyCode == KeyEvent.KEYCODE_DPAD_UP && oldY <= minY + 0.5f;
        boolean edgeBottom = keyCode == KeyEvent.KEYCODE_DPAD_DOWN && oldY >= maxY - 0.5f;
        if (edgeTop || edgeBottom) scrollDialog(s, edgeBottom ? 1 : -1);
        else if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && oldX <= minX + 0.5f) scrollDialog(s, 0);
    }

    private static void scrollDialog(Session s, int dir) {
        ScrollView sv = findScrollable(s.layer);
        if (sv == null || dir == 0) return;
        try {
            sv.scrollBy(0, dir * Dialogs.dp(s.act, 64));
        } catch (Throwable ignored) {
        }
    }

    private static ScrollView findScrollable(View v) {
        if (v == null) return null;
        ScrollView self = v instanceof ScrollView ? (ScrollView) v : null;
        ScrollView fallback = null;
        // 优先使用更深层的滚动区（例如隐私弹窗里正文自己的 ScrollView），外层包装 ScrollView 只作兜底
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                if (c instanceof ImageView && !(c instanceof ViewGroup)) continue;
                ScrollView r = findScrollable(c);
                if (r != null) {
                    if (r.canScrollVertically(1) || r.canScrollVertically(-1)) return r;
                    if (fallback == null) fallback = r;
                }
            }
        }
        if (self != null) {
            if (self.canScrollVertically(1) || self.canScrollVertically(-1)) return self;
            if (fallback == null) fallback = self;
        }
        return fallback;
    }

    private static void click(Session s) {
        if (!s.visible) return;
        try { s.act.onCursorActivity(); } catch (Throwable ignored) {}
        s.cursor.setScaleX(0.82f);
        s.cursor.setScaleY(0.82f);
        s.cursor.postDelayed(() -> {
            if (!s.detached && s.cursor != null) {
                s.cursor.setScaleX(1f);
                s.cursor.setScaleY(1f);
            }
        }, 110);
        View target = findClickable(s.layer, s.x, s.y, s.cursor);
        if (target == null) return;
        try {
            target.requestFocus();
            if (target instanceof EditText) {
                target.performClick();
                try {
                    InputMethodManager imm = (InputMethodManager) s.act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
                    if (imm != null) imm.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT);
                } catch (Throwable ignored) {
                }
            } else {
                target.setPressed(true);
                target.postDelayed(() -> target.setPressed(false), 130);
                target.performClick();
            }
        } catch (Throwable ignored) {
        }
    }

    /** 在弹窗内容层里找指针坐标下的可点击控件（考虑 ScrollView 的滚动偏移，跳过光标本身） */
    private static View findClickable(ViewGroup parent, float px, float py, View skip) {
        for (int i = parent.getChildCount() - 1; i >= 0; i--) {
            View c = parent.getChildAt(i);
            if (c == skip || c.getVisibility() != View.VISIBLE) continue;
            float lx = px + parent.getScrollX() - c.getX();
            float ly = py + parent.getScrollY() - c.getY();
            if (lx < 0f || ly < 0f || lx > c.getWidth() || ly > c.getHeight()) continue;
            if (c instanceof ViewGroup) {
                View found = findClickable((ViewGroup) c, lx, ly, skip);
                if (found != null) return found;
            }
            if (c.isClickable() && c.isEnabled()) return c;
        }
        return null;
    }

    // ---- 手机遥控接口（弹窗打开时优先由弹窗光标处理）----

    /** v1.1.9：手机触控板拖动 → 移动弹窗里的虚拟鼠标（按弹窗宽度相对网页宽度缩放） */
    static boolean handleRemotePointer(float dx, float dy) {
        Session s = top();
        if (s == null) return false;
        try { s.act.onCursorActivity(); } catch (Throwable ignored) {}
        if (!s.act.isDialogCursorActive()) return false;
        int w = s.layer.getWidth(), h = s.layer.getHeight();
        if (w <= 0 || h <= 0) return true;
        ensureSize(s);
        if (!s.positioned) centerIfNeeded(s);
        float scale = 1f;
        int vw = s.act.remoteViewWidth();
        if (vw > 0) scale = Math.max(0.35f, Math.min(1.5f, (float) w / vw));
        s.x += dx * scale;
        s.y += dy * scale;
        clampPosition(s);
        applyPosition(s);
        return true;
    }

    /** v1.1.9：手机触控板轻点 → 点击弹窗光标当前位置的控件 */
    static boolean handleRemoteTap() {
        Session s = top();
        if (s == null) return false;
        try { s.act.onCursorActivity(); } catch (Throwable ignored) {}
        if (!s.act.isDialogCursorActive()) {
            sendKeyToDialog(s, KeyEvent.KEYCODE_DPAD_CENTER);
            return true;
        }
        if (!s.visible) {
            // 之前因 10 秒空闲被隐藏：先唤回显示再点击
            refreshAll(s.act);
        }
        click(s);
        return true;
    }

    /** v1.1.9：手机双指滚动 → 滚动弹窗内容，不穿透到网页 */
    static boolean handleRemoteScroll(float dx, float dy) {
        Session s = top();
        if (s == null) return false;
        try { s.act.onCursorActivity(); } catch (Throwable ignored) {}
        ScrollView sv = findScrollable(s.layer);
        if (sv != null && Math.abs(dy) >= 1f) {
            try { sv.scrollBy(0, Math.round(dy)); } catch (Throwable ignored) {}
        }
        return true;
    }

    static boolean handleRemoteDirection(String dir) {
        Session s = top();
        if (s == null) return false;
        try { s.act.onCursorActivity(); } catch (Throwable ignored) {}
        if (s.act.isDialogCursorActive()) {
            int code = "up".equals(dir) ? KeyEvent.KEYCODE_DPAD_UP
                    : "down".equals(dir) ? KeyEvent.KEYCODE_DPAD_DOWN
                    : "left".equals(dir) ? KeyEvent.KEYCODE_DPAD_LEFT
                    : "right".equals(dir) ? KeyEvent.KEYCODE_DPAD_RIGHT : 0;
            if (code != 0) moveByDir(s, code, 1f);
            return true;
        }
        int code = "up".equals(dir) ? KeyEvent.KEYCODE_DPAD_UP
                : "down".equals(dir) ? KeyEvent.KEYCODE_DPAD_DOWN
                : "left".equals(dir) ? KeyEvent.KEYCODE_DPAD_LEFT
                : "right".equals(dir) ? KeyEvent.KEYCODE_DPAD_RIGHT : 0;
        if (code != 0) sendKeyToDialog(s, code);
        return true;
    }

    static boolean handleRemoteClick() {
        Session s = top();
        if (s == null) return false;
        if (s.act.isDialogCursorActive()) {
            click(s);
        } else {
            sendKeyToDialog(s, KeyEvent.KEYCODE_DPAD_CENTER);
        }
        return true;
    }

    static boolean handleRemoteBack() {
        Session s = top();
        if (s == null) return false;
        try {
            s.dialog.dismiss();
        } catch (Throwable ignored) {
        }
        return true;
    }

    static void dismissAll() {
        for (Session s : new ArrayList<>(SESSIONS.values())) {
            if (s == null || s.detached) continue;
            try {
                s.dialog.dismiss();
            } catch (Throwable ignored) {
            }
        }
    }

    /** Activity 销毁时关闭属于它的全部弹窗并清理静态引用，避免 WindowLeaked / 旧 Activity 内存泄漏 */
    static void dismissAllFor(MainActivity act) {
        if (act == null) return;
        ArrayList<Dialog> targets = new ArrayList<>();
        for (Dialog dlg : SESSIONS.keySet()) {
            Session s = SESSIONS.get(dlg);
            if (s != null && s.act == act) targets.add(dlg);
        }
        for (Dialog dlg : targets) {
            Session s = SESSIONS.remove(dlg);
            if (s == null) continue;
            s.detached = true;
            s.visible = false;
            try { cancelHold(s); } catch (Throwable ignored) {}
            try { s.handler.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
            try { dlg.dismiss(); } catch (Throwable ignored) {}
        }
        try { act.setDialogShowing(false); } catch (Throwable ignored) {}
    }

    private static void sendKeyToDialog(Session s, int keyCode) {
        if (s == null || s.dialog == null) return;
        try {
            long now = SystemClock.uptimeMillis();
            KeyEvent down = new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0);
            s.dialog.dispatchKeyEvent(down);
            KeyEvent up = new KeyEvent(now, now + 20, KeyEvent.ACTION_UP, keyCode, 0);
            s.dialog.dispatchKeyEvent(up);
        } catch (Throwable ignored) {
        }
    }
}