package com.pandadesk.tvlauncher;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class AppAdapter extends RecyclerView.Adapter<AppAdapter.VH> {

    public interface Callback {
        void onClick(AppEntry entry, View view);

        void onLongClick(AppEntry entry, View view);
    }

    private final List<AppEntry> items = new ArrayList<>();
    private final Callback callback;
    private int cardAlpha = 255;

    public AppAdapter(Callback callback) {
        this.callback = callback;
    }

    public void submit(List<AppEntry> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    /** 桌面卡片透明度（0-255），只影响卡片底色，图标与文字保持不透明 */
    public void setCardAlpha(int alpha) {
        cardAlpha = Math.max(0, Math.min(255, alpha));
        notifyDataSetChanged();
    }

    public List<AppEntry> items() {
        return items;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final VH holder, int position) {
        final AppEntry e = items.get(position);
        holder.icon.setImageDrawable(e.icon);
        holder.label.setText(e.label);
        android.graphics.drawable.Drawable bg = holder.itemView.getBackground();
        if (bg != null) {
            bg = bg.mutate();
            bg.setAlpha(cardAlpha);
            holder.itemView.setBackground(bg);
        }
        UiUtil.focusScale(holder.itemView);
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callback != null) callback.onClick(e, v);
            }
        });
        holder.itemView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (callback != null) callback.onLongClick(e, v);
                return true;
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView icon;
        TextView label;

        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.iv_icon);
            label = v.findViewById(R.id.tv_label);
        }
    }
}