package com.qianyu.qingchengtv;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 浏览历史（本机 SQLite，私有目录，不上传）。
 * 最多保留最近 200 条记录。
 */
public final class HistoryStore {
    private static final String DB_NAME = "qctv_local.db";
    private static final int DB_VERSION = 1;
    private static final int MAX_ITEMS = 200;

    public static final class Item {
        public final String url;
        public final String title;
        public final long time;

        Item(String url, String title, long time) {
            this.url = url;
            this.title = title;
            this.time = time;
        }
    }

    /** 单线程顺序写入，避免在页面加载回调里占用主线程做磁盘 I/O */
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "qctv-history");
        t.setDaemon(true);
        return t;
    });

    private final Helper helper;

    public HistoryStore(Context context) {
        helper = new Helper(context.getApplicationContext());
    }

    public void record(String url, String title) {
        if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) return;
        final String u = url;
        final String rawTitle = title;
        try {
            WRITER.execute(() -> write(u, rawTitle));
        } catch (Throwable ignored) {
        }
    }

    private void write(String url, String title) {
        String t = title == null ? "" : title.trim();
        if (t.length() > 120) t = t.substring(0, 120);
        try {
            SQLiteDatabase db = helper.getWritableDatabase();
            ContentValues cv = new ContentValues();
            cv.put("url", url);
            cv.put("title", t);
            cv.put("time", System.currentTimeMillis());
            db.insertWithOnConflict("history", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            db.execSQL("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY time DESC LIMIT " + MAX_ITEMS + ")");
        } catch (Throwable ignored) {
        }
    }

    public List<Item> recent(int limit) {
        List<Item> list = new ArrayList<>();
        Cursor c = null;
        try {
            SQLiteDatabase db = helper.getReadableDatabase();
            c = db.rawQuery("SELECT url, title, time FROM history ORDER BY time DESC LIMIT ?", new String[]{String.valueOf(limit)});
            while (c.moveToNext()) {
                list.add(new Item(c.getString(0), c.getString(1), c.getLong(2)));
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) {}
        }
        return list;
    }

    public void clear() {
        try {
            helper.getWritableDatabase().delete("history", null, null);
        } catch (Throwable ignored) {
        }
    }

    private static final class Helper extends SQLiteOpenHelper {
        Helper(Context context) {
            super(context, DB_NAME, null, DB_VERSION);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS history ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "url TEXT UNIQUE NOT NULL, "
                    + "title TEXT, "
                    + "time INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_history_time ON history(time)");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            // 目前只有 v1，无需迁移
        }
    }
}