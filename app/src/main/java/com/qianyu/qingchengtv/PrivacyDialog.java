package com.qianyu.qingchengtv;

import android.app.Activity;
import android.app.Dialog;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

/** 隐私与合规说明弹窗 */
public final class PrivacyDialog {
    private PrivacyDialog() {}

    public interface OnOpenSite {
        void onOpenSite(String url);
    }

    public static final String TEXT =
            "青橙TV 是一个完全在您设备本机运行的电视浏览器。\n\n"
                    + "【数据全部本机处理】\n"
                    + "• 没有账号、没有统计、没有埋点、没有广告、没有推送、没有自动更新。\n"
                    + "• 不收集、不上传任何内容：浏览记录只保存在本机应用私有数据库，可随时一键清空。\n"
                    + "• 除 WebView 加载您主动访问的网页外，本应用不会主动发起任何网络请求。\n\n"
                    + "【依赖与权限审计】\n"
                    + "• 唯一第三方代码：ZXing Core（纯 Java 二维码编码算法，无网络功能、无遥测）。\n"
                    + "• 仅申请：INTERNET（加载网页）、RECORD_AUDIO（仅在您点击「语音」时使用）。\n"
                    + "• 已关闭：安全浏览联网查询、地理位置、自动填充、文件选择、网页摄像头/麦克风授权。\n\n"
                    + "【语音输入】\n"
                    + "• 只调用 Android 12+ 系统内置的离线语音识别；无离线引擎时直接提示，不会改用联网语音服务，录音不会离开本机。\n"
                    + "• 也可以使用手机扫码遥控，在手机上用输入法的语音键输入。\n\n"
                    + "【局域网遥控】\n"
                    + "• 局域网遥控不设口令，固定端口 39285：同一局域网内的手机打开电视显示的地址即可连接，支持多台手机同时遥控。\n"
                    + "• 只要电视 IP 不变，遥控地址一直有效；应用重启后端口不变；请在可信的局域网内使用。\n"
                    + "• 遥控服务只接受本机回环地址或局域网私有地址的连接，所有控制流量只在局域网内传输，不经过任何外网服务器。\n\n"
                    + "【开发者】\n"
                    + "蒙阴乾羽网络科技有限公司\n"
                    + "官网：qy69.cn（点击下方按钮，通过青橙TV进入）\n"
                    + "邮箱：qy@qycn.cc\n"
                    + "版本 1.1.7（离线开发版，本地签名）";

    public static Dialog show(final Activity act) {
        return show(act, null, null);
    }

    public static Dialog show(final Activity act, final Runnable onDismiss) {
        return show(act, onDismiss, null);
    }

    public static Dialog show(final Activity act, final Runnable onDismiss, final OnOpenSite onOpenSite) {
        View root = LayoutInflater.from(act).inflate(R.layout.dialog_privacy, null);
        TextView tv = root.findViewById(R.id.privacyText);
        tv.setText(TEXT);
        // 按屏幕高度动态收缩正文滚动区：整个弹窗不超过屏幕 96%，且始终由正文区自己滚动，
        // 避免弹窗被外层 ScrollView 截断后开发者信息 / 底部按钮无法通过虚拟鼠标滚动查看
        try {
            int screenH = act.getResources().getDisplayMetrics().heightPixels;
            int maxH = (int) (screenH * 0.96f);
            int scrollH = Math.max(Dialogs.dp(act, 130),
                    Math.min(Dialogs.dp(act, 300), maxH - Dialogs.dp(act, 194)));
            View sc = root.findViewById(R.id.privacyScroll);
            if (sc != null) {
                sc.getLayoutParams().height = scrollH;
                sc.requestLayout();
            }
        } catch (Throwable ignored) {
        }
        final Dialog d = Dialogs.base(act, root, 620);
        final View btn = root.findViewById(R.id.btnPrivacyClose);
        btn.setOnClickListener(v -> d.dismiss());
        final View site = root.findViewById(R.id.btnPrivacySite);
        if (site != null) {
            if (onOpenSite == null) {
                site.setVisibility(View.GONE);
            } else {
                site.setOnClickListener(v -> {
                    d.dismiss();
                    // 等弹窗窗口完全移除后再让主界面 WebView 加载，避免部分电视上加载被弹窗关闭流程吞掉
                    new Handler(Looper.getMainLooper()).postDelayed(
                            () -> onOpenSite.onOpenSite("https://qy69.cn"), 100);
                });
            }
        }
        d.setOnDismissListener(di -> {
            if (onDismiss != null) onDismiss.run();
        });
        d.setOnShowListener(di -> btn.post(btn::requestFocus));
        Dialogs.showClamped(act, d, 620);
        return d;
    }
}