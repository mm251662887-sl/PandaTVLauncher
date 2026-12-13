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

public class LocalMediaAdapter extends RecyclerView.Adapter<LocalMediaAdapter.VH> {

    public interface Listener {
        void onClick(MediaEntry entry);
    }

    private final List<MediaEntry> items = new ArrayList<>();
    private final Listener listener;

    public LocalMediaAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<MediaEntry> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    public int size() {
        return items.size();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_media, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final VH holder, int position) {
        final MediaEntry e = items.get(position);
        holder.name.setText(e.name);
        holder.sub.setText(e.subtitle);
        if (e.type == MediaEntry.TYPE_DIR) {
            holder.icon.setImageResource(R.drawable.ic_folder);
            holder.icon.setColorFilter(androidx.core.content.ContextCompat.getColor(
                    holder.itemView.getContext(), R.color.gold));
        } else if (e.type == MediaEntry.TYPE_AUDIO) {
            holder.icon.setImageResource(R.drawable.ic_music);
            holder.icon.setColorFilter(androidx.core.content.ContextCompat.getColor(
                    holder.itemView.getContext(), R.color.accent));
        } else {
            holder.icon.setImageResource(R.drawable.ic_video);
            holder.icon.setColorFilter(androidx.core.content.ContextCompat.getColor(
                    holder.itemView.getContext(), R.color.text_primary));
        }
        UiUtil.focusScale(holder.itemView);
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onClick(e);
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
        TextView sub;

        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.iv_icon);
            name = v.findViewById(R.id.tv_name);
            sub = v.findViewById(R.id.tv_sub);
        }
    }
}