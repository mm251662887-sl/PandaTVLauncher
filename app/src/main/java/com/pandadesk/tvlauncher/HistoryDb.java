package com.pandadesk.tvlauncher;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * 浏览记录：应用启动、直播观看、安装记录统一存一张表。
 */
public class HistoryDb extends SQLiteOpenHelper {

    public static final int TYPE_APP = 1;
    public static final int TYPE_LIVE = 2;
    public static final int TYPE_INSTALL = 3;

    private static final String DB = "panda_tv.db";
    private static final int VERSION = 1;
    private static final int MAX_ROWS = 300;

    private static HistoryDb instance;

    public static void init(Context c) {
        if (instance == null) {
            instance = new HistoryDb(c.getApplicationContext());
        }
    }

    public static HistoryDb get() {
        return instance;
    }

    private HistoryDb(Context context) {
        super(context, DB, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS history(" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "type INTEGER NOT NULL," +
                "title TEXT," +
                "sub TEXT," +
                "payload TEXT," +
                "ts INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_hist_ts ON history(ts DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS history");
        onCreate(db);
    }

    public void add(int type, String title, String sub, String payload) {
        try {
            ContentValues v = new ContentValues();
            v.put("type", type);
            v.put("title", title == null ? "" : title);
            v.put("sub", sub == null ? "" : sub);
            v.put("payload", payload == null ? "" : payload);
            v.put("ts", System.currentTimeMillis());
            SQLiteDatabase db = getWritableDatabase();
            db.insert("history", null, v);
            db.execSQL("DELETE FROM history WHERE _id NOT IN " +
                    "(SELECT _id FROM history ORDER BY ts DESC LIMIT " + MAX_ROWS + ")");
        } catch (Throwable ignored) {
        }
    }

    public List<HistoryItem> recent(int limit) {
        List<HistoryItem> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = getReadableDatabase().query("history", null, null, null, null, null,
                    "ts DESC", String.valueOf(limit));
            while (c.moveToNext()) {
                HistoryItem it = new HistoryItem();
                it.id = c.getLong(c.getColumnIndexOrThrow("_id"));
                it.type = c.getInt(c.getColumnIndexOrThrow("type"));
                it.title = c.getString(c.getColumnIndexOrThrow("title"));
                it.sub = c.getString(c.getColumnIndexOrThrow("sub"));
                it.payload = c.getString(c.getColumnIndexOrThrow("payload"));
                it.ts = c.getLong(c.getColumnIndexOrThrow("ts"));
                out.add(it);
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try {
                c.close();
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    public void clear() {
        try {
            getWritableDatabase().delete("history", null, null);
        } catch (Throwable ignored) {
        }
    }

    public void remove(long id) {
        try {
            getWritableDatabase().delete("history", "_id=?", new String[]{String.valueOf(id)});
        } catch (Throwable ignored) {
        }
    }
}