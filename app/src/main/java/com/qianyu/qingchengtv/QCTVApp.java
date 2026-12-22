package com.qianyu.qingchengtv;

import android.app.AlarmManager;
import android.app.Application;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;

/**
 * 应用入口：兜底未捕获异常。
 * 电视端如果仍发生 Java 层崩溃，记录“需要回首页”标记并约 0.6 秒后尝试自动重新拉起主界面，
 * 连续崩溃时退避到 2 秒再启动；所有记录只保存在本机 SharedPreferences。
 * 说明：Android 10+ 系统会限制后台启动界面，若系统拦截自动拉起，下次手动打开时会自动回首页并提示。
 */
public final class QCTVApp extends Application {
    private static final String PREF = "qctv_crash_guard";
    private static final String KEY_PENDING = "recover_home";
    private static final String KEY_TIME = "last_crash_time";
    private static final String KEY_COUNT = "recent_crash_count";

    private static Context sApp;
    private static Thread.UncaughtExceptionHandler sHandler;
    private static Thread.UncaughtExceptionHandler sPrev;

    @Override
    public void onCreate() {
        super.onCreate();
        installCrashHandler(this);
    }

    /** 在 WebView 初始化之后再次确保默认异常处理器没有被第三方内核覆盖 */
    static synchronized void installCrashHandler(Context ctx) {
        if (ctx == null) return;
        Context app = ctx.getApplicationContext();
        sApp = app != null ? app : ctx;
        Thread.UncaughtExceptionHandler cur = Thread.getDefaultUncaughtExceptionHandler();
        if (sHandler != null && cur == sHandler) return;
        sPrev = cur;
        if (sHandler == null) {
            sHandler = QCTVApp::handleCrash;
        }
        Thread.setDefaultUncaughtExceptionHandler(sHandler);
    }

    private static void handleCrash(Thread thread, Throwable ex) {
        Context ctx = sApp;
        boolean scheduled = false;
        if (ctx != null) {
            try {
                long now = System.currentTimeMillis();
                SharedPreferences sp = ctx.getSharedPreferences(PREF, MODE_PRIVATE);
                long last = sp.getLong(KEY_TIME, 0L);
                int count = (now - last < 60000L) ? Math.min(20, sp.getInt(KEY_COUNT, 0) + 1) : 1;
                sp.edit()
                        .putBoolean(KEY_PENDING, true)
                        .putLong(KEY_TIME, now)
                        .putInt(KEY_COUNT, count)
                        .commit();
                long delay = count >= 4 ? 2000L : 600L;
                Intent i = new Intent(ctx, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
                PendingIntent pi = PendingIntent.getActivity(ctx, 1001, i, flags);
                AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
                if (am != null) {
                    am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            SystemClock.elapsedRealtime() + delay, pi);
                    scheduled = true;
                }
            } catch (Throwable ignored) {
            }
        }
        if (!scheduled) {
            try {
                Thread.UncaughtExceptionHandler prev = sPrev;
                if (prev != null && prev != sHandler) {
                    prev.uncaughtException(thread, ex);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Process.killProcess(Process.myPid());
        } catch (Throwable ignored) {
        }
        try {
            System.exit(10);
        } catch (Throwable ignored) {
        }
    }

    /** 主界面启动时读取并清除“异常后自动回首页”标记 */
    static boolean consumeCrashRecovery(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREF, MODE_PRIVATE);
            boolean pending = sp.getBoolean(KEY_PENDING, false);
            if (pending) {
                sp.edit().putBoolean(KEY_PENDING, false).commit();
            }
            return pending;
        } catch (Throwable t) {
            return false;
        }
    }
}