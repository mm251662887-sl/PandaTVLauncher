package com.pandadesk.tvlauncher;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.drawable.Drawable;

public class AppEntry {
    public String label;
    public String pkg;
    public Drawable icon;
    public Intent intent;

    public ComponentName component() {
        return intent == null ? null : intent.getComponent();
    }
}