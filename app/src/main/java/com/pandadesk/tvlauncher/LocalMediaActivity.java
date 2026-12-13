package com.pandadesk.tvlauncher;

import android.Manifest;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 本地播放：文件浏览（U 盘 / TF 卡 / 内置存储）+ 系统媒体库（视频/音乐）。
 */
public class LocalMediaActivity extends BaseActivity implements LocalMediaAdapter.Listener {

    private static final int MODE_FILES = 0;
    private static final int MODE_VIDEO = 1;
    private static final int MODE_AUDIO = 2;
    private static final int MODE_VOLUMES = 3;

    private static final String[] VIDEO_EXT = {
            "mp4", "mkv", "ts", "m2ts", "mts", "webm", "mov", "flv", "avi", "3gp",
            "mpg", "mpeg", "vob", "m4v", "m3u8", "rmvb", "wmv", "asf", "ogv"
    };
    private static final String[] AUDIO_EXT = {
            "mp3", "flac", "aac", "m4a", "wav", "ogg", "opus", "ape", "wma", "amr", "mid", "mka"
    };

    private RecyclerView rv;
    private LocalMediaAdapter adapter;
    private TextView tvSub;
    private View tvEmpty;

    private int mode = MODE_FILES;
    private File currentDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersive(this);
        setContentView(R.layout.activity_localmedia);

        rv = findViewById(R.id.rv);
        tvSub = findViewById(R.id.tv_sub);
        tvEmpty = findViewById(R.id.tv_empty);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new LocalMediaAdapter(this);
        rv.setAdapter(adapter);

        findViewById(R.id.btn_videos).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadMediaStore(true);
            }
        });
        findViewById(R.id.btn_audios).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadMediaStore(false);
            }
        });
        findViewById(R.id.btn_storage).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!hasStorageAccess()) {
                    requestStorageAccess();
                } else {
                    showVolumes();
                }
            }
        });
        findViewById(R.id.btn_up).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goUp();
            }
        });

        showVolumes();
    }

    // ---------------- 权限 ----------------

    private boolean hasStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        if (Build.VERSION.SDK_INT >= 23) {
            return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private void requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
                toast("请允许「访问所有文件」，返回后即可浏览 U 盘");
                return;
            } catch (Throwable ignored) {
            }
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                return;
            } catch (Throwable ignored) {
            }
        }
        if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 4101);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 4101) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                showVolumes();
            } else {
                toast("未授权，只能使用系统媒体库");
            }
        }
    }

    // ---------------- 浏览 ----------------

    private List<File> volumes() {
        List<File> list = new ArrayList<>();
        try {
            File primary = Environment.getExternalStorageDirectory();
            if (primary != null && primary.exists() && primary.canRead()) list.add(primary);
        } catch (Throwable ignored) {
        }
        File storage = new File("/storage");
        File[] vols = storage.listFiles();
        if (vols != null) {
            for (File f : vols) {
                if (f == null || !f.isDirectory()) continue;
                String n = f.getName();
                if (n.equals("self") || n.equals("emulated")) continue;
                if (list.contains(f)) continue;
                list.add(f);
            }
        }
        if (list.isEmpty()) {
            File fallback = Environment.getExternalStorageDirectory();
            if (fallback != null) list.add(fallback);
        }
        return list;
    }

    private void showVolumes() {
        mode = MODE_VOLUMES;
        currentDir = null;
        List<MediaEntry> entries = new ArrayList<>();
        List<File> vols = volumes();
        for (File f : vols) {
            MediaEntry e = new MediaEntry();
            e.type = MediaEntry.TYPE_DIR;
            e.name = f.getAbsolutePath().equals(Environment.getExternalStorageDirectory().getAbsolutePath())
                    ? "内置存储 / 手机存储" : f.getName() + "（U盘/存储卡）";
            e.subtitle = f.getAbsolutePath();
            e.path = f.getAbsolutePath();
            entries.add(e);
        }
        render(entries, "共 " + entries.size() + " 个存储位置",
                "未检测到可读存储，请点「U盘/存储」授权访问所有文件");
    }

    private void openDir(File dir) {
        if (dir == null) return;
        if (!dir.canRead()) {
            toast("没有读取权限：" + dir.getAbsolutePath());
            requestStorageAccess();
            return;
        }
        mode = MODE_FILES;
        currentDir = dir;
        File[] files = dir.listFiles();
        List<MediaEntry> entries = new ArrayList<>();
        List<MediaEntry> dirs = new ArrayList<>();
        List<MediaEntry> medias = new ArrayList<>();
        if (files != null) {
            for (File f : files) {
                if (f == null || f.getName().startsWith(".")) continue;
                if (f.isDirectory()) {
                    MediaEntry e = new MediaEntry();
                    e.type = MediaEntry.TYPE_DIR;
                    e.name = f.getName();
                    e.subtitle = "文件夹";
                    e.path = f.getAbsolutePath();
                    dirs.add(e);
                } else {
                    String ext = ext(f.getName());
                    boolean video = contains(VIDEO_EXT, ext);
                    boolean audio = contains(AUDIO_EXT, ext);
                    if (!video && !audio) continue;
                    MediaEntry e = new MediaEntry();
                    e.type = video ? MediaEntry.TYPE_VIDEO : MediaEntry.TYPE_AUDIO;
                    e.name = f.getName();
                    e.size = f.length();
                    e.path = f.getAbsolutePath();
                    e.uri = Uri.fromFile(f).toString();
                    e.subtitle = UiUtil.sizeText(f.length()) + " · " + (video ? "视频" : "音频");
                    medias.add(e);
                }
            }
        }
        Comparator<MediaEntry> cmp = new Comparator<MediaEntry>() {
            @Override
            public int compare(MediaEntry a, MediaEntry b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        };
        Collections.sort(dirs, cmp);
        Collections.sort(medias, cmp);
        entries.addAll(dirs);
        entries.addAll(medias);
        render(entries, dir.getAbsolutePath() + " · " + entries.size() + " 项",
                hasStorageAccess() ? "此目录没有可播放的音视频文件"
                        : "未授权访问存储，点「U盘/存储」去授权");
    }

    private void goUp() {
        if (mode == MODE_VIDEO || mode == MODE_AUDIO) {
            showVolumes();
            return;
        }
        if (currentDir == null) {
            finish();
            return;
        }
        File parent = currentDir.getParentFile();
        if (parent == null || "/".equals(parent.getAbsolutePath())
                || "/storage".equals(parent.getAbsolutePath())) {
            showVolumes();
        } else {
            openDir(parent);
        }
    }

    // ---------------- 媒体库 ----------------

    private void loadMediaStore(final boolean video) {
        mode = video ? MODE_VIDEO : MODE_AUDIO;
        currentDir = null;
        tvSub.setText("读取系统媒体库…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<MediaEntry> list = video ? queryVideo() : queryAudio();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        render(list, (video ? "视频库" : "音乐库") + " · 共 " + list.size() + " 个",
                                "系统媒体库暂无内容，可直接用「U盘/存储」浏览文件");
                    }
                });
            }
        }).start();
    }

    private List<MediaEntry> queryVideo() {
        List<MediaEntry> out = new ArrayList<>();
        Uri uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] proj = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.SIZE, MediaStore.Video.Media.DURATION};
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, proj, null, null,
                    MediaStore.Video.Media.DATE_ADDED + " DESC");
            while (c != null && c.moveToNext()) {
                MediaEntry e = new MediaEntry();
                e.type = MediaEntry.TYPE_VIDEO;
                long id = c.getLong(0);
                e.name = c.getString(1);
                e.size = c.getLong(2);
                e.durationMs = c.getLong(3);
                e.uri = ContentUris.withAppendedId(uri, id).toString();
                e.subtitle = UiUtil.sizeText(e.size) + " · " + duration(e.durationMs);
                out.add(e);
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

    private List<MediaEntry> queryAudio() {
        List<MediaEntry> out = new ArrayList<>();
        Uri uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] proj = {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ARTIST};
        Cursor c = null;
        try {
            String where = MediaStore.Audio.Media.IS_MUSIC + "!=0";
            c = getContentResolver().query(uri, proj, where, null,
                    MediaStore.Audio.Media.DATE_ADDED + " DESC");
            while (c != null && c.moveToNext()) {
                MediaEntry e = new MediaEntry();
                e.type = MediaEntry.TYPE_AUDIO;
                long id = c.getLong(0);
                e.name = c.getString(1);
                e.size = c.getLong(2);
                e.durationMs = c.getLong(3);
                String artist = c.getString(4);
                e.uri = ContentUris.withAppendedId(uri, id).toString();
                e.subtitle = (artist == null || artist.equals("<unknown>") ? "" : artist + " · ")
                        + duration(e.durationMs);
                out.add(e);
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

    private void render(List<MediaEntry> entries, String sub, String emptyTip) {
        adapter.submit(entries);
        tvSub.setText(sub);
        boolean empty = entries.isEmpty();
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        rv.setVisibility(empty ? View.GONE : View.VISIBLE);
        ((TextView) tvEmpty).setText(emptyTip);
        if (!empty) rv.requestFocus();
    }

    @Override
    public void onClick(MediaEntry entry) {
        if (entry.isDir()) {
            openDir(new File(entry.path));
            return;
        }
        Intent i = new Intent(this, PlayerActivity.class)
                .putExtra(PlayerActivity.EXTRA_URI, entry.uri)
                .putExtra(PlayerActivity.EXTRA_PATH, entry.path)
                .putExtra(PlayerActivity.EXTRA_TITLE, entry.name)
                .putExtra(PlayerActivity.EXTRA_AUDIO, entry.type == MediaEntry.TYPE_AUDIO)
                .putExtra(PlayerActivity.EXTRA_SUB, entry.subtitle);
        startActivity(i);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (mode == MODE_FILES && currentDir != null) {
                goUp();
                return true;
            }
            finish();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private static String ext(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean contains(String[] arr, String v) {
        for (String s : arr) if (s.equals(v)) return true;
        return false;
    }

    private static String duration(long ms) {
        if (ms <= 0) return "时长未知";
        long total = ms / 1000;
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        return h > 0 ? String.format(Locale.CHINA, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.CHINA, "%02d:%02d", m, s);
    }
}