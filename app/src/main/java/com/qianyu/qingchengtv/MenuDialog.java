package com.qianyu.qingchengtv;

import android.app.Activity;
import android.app.Dialog;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

/** 主菜单（设置界面）：搜索源切换、缩放、视频控制、手机遥控、历史、缓存、隐私说明、退出、关闭 */
public final class MenuDialog {
    public interface Callback {
        void onEngine(SearchEngine engine);

        void onZoomChanged();

        void onToggleCursor();

        void onVideo();

        void onNativePlayer();

        void onRemote();

        void onHistory();

        void onClearCache();

        void onPrivacy();

        void onExit();
    }

    private MenuDialog() {}

    public static Dialog show(final Activity act, final Prefs prefs, boolean hasVideo, final Callback cb) {
        return show(act, prefs, hasVideo, cb, null);
    }

    public static Dialog show(final Activity act, final Prefs prefs, boolean hasVideo, final Callback cb, final Runnable onDismiss) {
        View root = LayoutInflater.from(act).inflate(R.layout.dialog_menu, null);
        final Dialog d = Dialogs.base(act, root, 400);

        final TextView btnCloseTop = root.findViewById(R.id.btnMenuCloseTop);
        final TextView btnClose = root.findViewById(R.id.btnMenuClose);
        final TextView chipBaidu = root.findViewById(R.id.chipBaidu);
        final TextView chipBing = root.findViewById(R.id.chipBing);
        final TextView chipSo = root.findViewById(R.id.chipSo);
        final TextView rowZoom = root.findViewById(R.id.rowZoom);
        final TextView rowCursor = root.findViewById(R.id.rowCursor);
        final TextView rowVideo = root.findViewById(R.id.rowVideo);
        final TextView rowNative = root.findViewById(R.id.rowNative);
        final TextView rowRemote = root.findViewById(R.id.rowRemote);
        final TextView rowHistory = root.findViewById(R.id.rowHistory);
        final TextView rowCache = root.findViewById(R.id.rowCache);
        final TextView rowPrivacy = root.findViewById(R.id.rowPrivacy);
        final TextView rowExit = root.findViewById(R.id.rowExit);

        final TextView[] chips = {chipBaidu, chipBing, chipSo};
        final SearchEngine[] engines = {SearchEngine.BAIDU, SearchEngine.BING, SearchEngine.SO};

        final Runnable refresh = () -> {
            SearchEngine cur = prefs.engine();
            for (int i = 0; i < chips.length; i++) chips[i].setSelected(engines[i] == cur);
            rowZoom.setText("网页缩放：" + prefs.zoom() + "%");
            String cm = prefs.cursorMode();
            rowCursor.setText("虚拟鼠标：" + (Prefs.CURSOR_ON.equals(cm) ? "始终开启"
                    : Prefs.CURSOR_OFF.equals(cm) ? "关闭" : "自动"));
            rowVideo.setVisibility(hasVideo ? View.VISIBLE : View.GONE);
            rowNative.setVisibility(hasVideo ? View.VISIBLE : View.GONE);
        };

        // 关闭按钮：顶部右侧一个（打开就能看到），底部再放一个（和视频控制等弹窗一致）
        btnCloseTop.setOnClickListener(v -> d.dismiss());
        btnClose.setOnClickListener(v -> d.dismiss());

        for (int i = 0; i < chips.length; i++) {
            final SearchEngine e = engines[i];
            chips[i].setOnClickListener(v -> {
                cb.onEngine(e);
                refresh.run();
            });
        }
        rowZoom.setOnClickListener(v -> {
            cb.onZoomChanged();
            refresh.run();
        });
        rowCursor.setOnClickListener(v -> {
            cb.onToggleCursor();
            refresh.run();
        });
        rowVideo.setOnClickListener(v -> {
            d.dismiss();
            cb.onVideo();
        });
        rowNative.setOnClickListener(v -> {
            d.dismiss();
            cb.onNativePlayer();
        });
        rowRemote.setOnClickListener(v -> {
            d.dismiss();
            cb.onRemote();
        });
        rowHistory.setOnClickListener(v -> {
            d.dismiss();
            cb.onHistory();
        });
        rowCache.setOnClickListener(v -> {
            d.dismiss();
            cb.onClearCache();
        });
        rowPrivacy.setOnClickListener(v -> {
            d.dismiss();
            cb.onPrivacy();
        });
        rowExit.setOnClickListener(v -> {
            d.dismiss();
            cb.onExit();
        });

        refresh.run();
        d.setOnDismissListener(di -> {
            if (onDismiss != null) onDismiss.run();
        });
        d.setOnShowListener(di -> chipBaidu.post(() -> {
            SearchEngine cur = prefs.engine();
            TextView focused = (cur == SearchEngine.BING) ? chipBing
                    : (cur == SearchEngine.SO) ? chipSo : chipBaidu;
            focused.requestFocus();
        }));
        Dialogs.showClamped(act, d, 400);
        return d;
    }
}