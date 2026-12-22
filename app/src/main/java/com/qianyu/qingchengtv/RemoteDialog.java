package com.qianyu.qingchengtv;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Set;

/** 手机扫码遥控：展示固定地址二维码 + 多手机连接状态；有新手机扫码连上后自动关闭本弹窗 */
public final class RemoteDialog {
    private RemoteDialog() {}

    public static Dialog show(final Activity act, final RemoteServer server) {
        return show(act, server, null);
    }

    public static Dialog show(final Activity act, final RemoteServer server, final Runnable onDismiss) {
        View root = LayoutInflater.from(act).inflate(R.layout.dialog_remote, null);
        final ImageView qr = root.findViewById(R.id.qrImage);
        final TextView addr = root.findViewById(R.id.qrAddr);
        final TextView status = root.findViewById(R.id.remoteStatus);
        final TextView btnClose = root.findViewById(R.id.btnQrClose);

        final Dialog d = Dialogs.base(act, root, 840);
        final Handler h = new Handler(Looper.getMainLooper());
        final String[] lastUrl = {null};
        final int qrPx = Math.max(256, Dialogs.dp(act, 248));
        // 已在线手机 IP 基线：只有“新手机”连上才自动关闭，已连接手机刷新页面不会误关；多台新手机同样生效
        final Set<String> seenIps = new HashSet<>();
        if (server != null) {
            try { seenIps.addAll(server.onlineIps()); } catch (Throwable ignored) {}
        }
        final boolean[] dismissed = {false};

        final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (dismissed[0]) return;
                if (act.isFinishing() || act.isDestroyed()) {
                    try { d.dismiss(); } catch (Throwable ignored) {}
                    return;
                }
                String url = server == null ? null : server.url();
                if (server == null || !server.isRunning()) {
                    qr.setImageDrawable(null);
                    addr.setText("遥控服务未启动");
                    status.setTextColor(0xFFFF8A3D);
                    status.setText("遥控服务启动失败，请关闭本页后重新打开");
                } else if (url == null) {
                    qr.setImageDrawable(null);
                    addr.setText("未检测到局域网连接");
                    status.setTextColor(0xFFFF8A3D);
                    status.setText("请先把电视连接到 Wi-Fi 或有线局域网，再重新打开本页");
                } else {
                    if (!url.equals(lastUrl[0])) {
                        lastUrl[0] = url;
                        Bitmap bmp = QrUtil.encode(url, qrPx);
                        qr.setImageBitmap(bmp);
                        addr.setText(url);
                    }
                    Set<String> nowIps;
                    try { nowIps = server.onlineIps(); } catch (Throwable t) { nowIps = new HashSet<>(); }
                    int count = nowIps.size();
                    boolean hasNewPhone = false;
                    for (String ip : nowIps) {
                        if (ip != null && !seenIps.contains(ip)) {
                            hasNewPhone = true;
                            break;
                        }
                    }
                    status.setTextColor(count > 0 ? 0xFF19B8B0 : 0xFF9FB8B8);
                    if (count > 0) {
                        status.setText(count == 1
                                ? "● 已连接 1 台手机，可以开始遥控"
                                : "● 已连接 " + count + " 台手机，可以同时遥控");
                    } else {
                        status.setText("● 服务运行中 · 等待手机扫码…（仅局域网）");
                    }
                    if (hasNewPhone) {
                        // 新手机刚扫码/打开固定地址连上：提示一下并自动关闭扫码界面
                        try {
                            Toast.makeText(act, count > 1 ? "手机已连接（共 " + count + " 台），可以开始遥控" : "手机已连接，可以开始遥控", Toast.LENGTH_SHORT).show();
                        } catch (Throwable ignored) {
                        }
                        try { d.dismiss(); } catch (Throwable ignored) {}
                        return;
                    }
                    seenIps.addAll(nowIps);
                }
                h.postDelayed(this, 400);
            }
        };
        tick.run();

        btnClose.setOnClickListener(v -> d.dismiss());
        d.setOnDismissListener(di -> {
            dismissed[0] = true;
            h.removeCallbacks(tick);
            if (onDismiss != null) {
                try { onDismiss.run(); } catch (Throwable ignored) {}
            }
        });
        d.setOnShowListener(di -> btnClose.post(btnClose::requestFocus));
        Dialogs.showClamped(act, d, 840);
        return d;
    }
}