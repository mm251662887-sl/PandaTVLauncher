package com.pandadesk.tvlauncher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 应用相关的统一操作：启动、长按菜单（应用信息 / 卸载 / 隐藏）。
 */
public final class AppActions {

    private AppActions() {
    }

    public static void launch(Context context, AppEntry entry) {
        if (entry == null || entry.intent == null) return;
        HistoryDb.get().add(HistoryDb.TYPE_APP, entry.label, entry.pkg, entry.pkg);
        try {
            context.startActivity(entry.intent);
        } catch (Throwable t) {
            Toast.makeText(context, "无法启动 " + entry.label, Toast.LENGTH_SHORT).show();
        }
    }

    public static void showMenu(final Context context, final AppEntry entry, final Runnable onChanged) {
        final List<String> actions = new ArrayList<>();
        actions.add("打开");
        actions.add("应用信息");
        actions.add("卸载");
        actions.add("在桌面隐藏");
        new AlertDialog.Builder(context)
                .setTitle(entry.label)
                .setItems(actions.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        switch (which) {
                            case 0:
                                launch(context, entry);
                                break;
                            case 1:
                                try {
                                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                            .setData(Uri.parse("package:" + entry.pkg))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    context.startActivity(i);
                                } catch (Throwable t) {
                                    Toast.makeText(context, "无法打开应用信息", Toast.LENGTH_SHORT).show();
                                }
                                break;
                            case 2:
                                try {
                                    Intent u = new Intent(Intent.ACTION_DELETE)
                                            .setData(Uri.parse("package:" + entry.pkg))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    context.startActivity(u);
                                } catch (Throwable t) {
                                    Toast.makeText(context, "无法卸载", Toast.LENGTH_SHORT).show();
                                }
                                break;
                            case 3:
                                Set<String> hidden = Config.hiddenApps();
                                hidden.add(entry.pkg);
                                Config.setHiddenApps(hidden);
                                Toast.makeText(context, "已隐藏，可在设置中恢复", Toast.LENGTH_SHORT).show();
                                if (onChanged != null) onChanged.run();
                                break;
                            default:
                                break;
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }
}