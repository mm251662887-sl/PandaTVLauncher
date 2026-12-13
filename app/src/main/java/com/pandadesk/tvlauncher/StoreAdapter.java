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

public class StoreAdapter extends RecyclerView.Adapter<StoreAdapter.VH> {

    public interface Listener {
        void onClick(StoreApp app);
    }

    private final List<StoreApp> items = new ArrayList<>();
    private final Listener listener;
    private final String installedTip;

    public StoreAdapter(Listener listener, String installedTip) {
        this.listener = listener;
        this.installedTip = installedTip;
    }

    public void submit(List<StoreApp> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_store, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final VH holder, int position) {
        final StoreApp app = items.get(position);
        holder.name.setText(app.name);
        holder.desc.setText(app.desc);
        StringBuilder meta = new StringBuilder();
        if (app.version != null && !app.version.isEmpty()) meta.append("版本 ").append(app.version);
        if (app.size != null && !app.size.isEmpty()) {
            if (meta.length() > 0) meta.append("  ·  ");
            meta.append(app.size);
        }
        if (app.url == null || app.url.isEmpty()) meta.append("  ·  未配置下载地址");
        holder.meta.setText(meta.toString());
        holder.action.setText(app.url == null || app.url.isEmpty() ? "未配置" : "安装");
        UiUtil.focusScale(holder.itemView);
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onClick(app);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView icon;
        TextView name;
        TextView desc;
        TextView meta;
        TextView action;

        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.iv_icon);
            name = v.findViewById(R.id.tv_name);
            desc = v.findViewById(R.id.tv_desc);
            meta = v.findViewById(R.id.tv_meta);
            action = v.findViewById(R.id.tv_action);
        }
    }
}