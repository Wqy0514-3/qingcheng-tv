package com.qianyu.qingchengtv;

import android.content.Context;
import android.content.SharedPreferences;

/** 本机偏好设置（SharedPreferences，仅保存在应用私有目录） */
public final class Prefs {
    private static final String NAME = "qctv_prefs";
    private static final String K_ENGINE = "engine";
    private static final String K_ZOOM = "zoom";
    private static final String K_CURSOR = "cursor_mode";

    /** 虚拟鼠标：自动（默认，没接鼠标时显示）/ 始终开启 / 关闭 */
    public static final String CURSOR_AUTO = "auto";
    public static final String CURSOR_ON = "on";
    public static final String CURSOR_OFF = "off";

    public static final int[] ZOOMS = {100, 110, 120, 130, 150};

    private final SharedPreferences sp;

    public Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public SearchEngine engine() {
        return SearchEngine.fromId(sp.getString(K_ENGINE, SearchEngine.BAIDU.id));
    }

    public void setEngine(SearchEngine e) {
        sp.edit().putString(K_ENGINE, e.id).apply();
    }

    public int zoom() {
        int z = sp.getInt(K_ZOOM, 100);
        for (int v : ZOOMS) if (v == z) return v;
        return 100;
    }

    public void setZoom(int zoom) {
        sp.edit().putInt(K_ZOOM, zoom).apply();
    }

    public int nextZoom() {
        int cur = zoom();
        for (int i = 0; i < ZOOMS.length; i++) {
            if (ZOOMS[i] == cur) return ZOOMS[(i + 1) % ZOOMS.length];
        }
        return 100;
    }

    public String cursorMode() {
        // v1.1.9：虚拟鼠标默认“始终开启”（老用户没改过设置也直接生效；仍可在菜单/手机遥控里切换）
        String s = sp.getString(K_CURSOR, CURSOR_ON);
        if (CURSOR_AUTO.equals(s) || CURSOR_OFF.equals(s)) return s;
        return CURSOR_ON;
    }

    public void setCursorMode(String mode) {
        sp.edit().putString(K_CURSOR, mode).apply();
    }

    public String nextCursorMode() {
        String c = cursorMode();
        if (CURSOR_AUTO.equals(c)) return CURSOR_ON;
        if (CURSOR_ON.equals(c)) return CURSOR_OFF;
        return CURSOR_AUTO;
    }
}