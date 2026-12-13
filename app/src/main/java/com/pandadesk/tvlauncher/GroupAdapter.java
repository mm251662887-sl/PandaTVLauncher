package com.pandadesk.tvlauncher;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * 频道分类列（竖排）：最上面是「★ 收藏 / 全部」，下面按优先级排好的频道分类。
 * 选中项左侧显示一条强调色竖条，和右侧频道列表形成明确的视觉区分。
 */
public class GroupAdapter extends RecyclerView.Adapter<GroupAdapter.VH> {

    public interface Listener {
        void onSelect(int index);
    }

    private final List<String> items = new ArrayList<>();
    private final Listener listener;
    private int selected = 0;

    public GroupAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<String> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    public void setSelected(int index) {
        selected = index;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_group, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final VH holder, int position) {
        final String name = items.get(position);
        boolean sel = position == selected;
        holder.name.setText(name);
        holder.name.setTextColor(sel ? Color.parseColor("#FFE23E57")
                : Color.parseColor("#FFF3F5F8"));
        holder.bar.setVisibility(sel ? View.VISIBLE : View.INVISIBLE);
        holder.itemView.setSelected(sel);
        UiUtil.focusScale(holder.itemView);
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onSelect(holder.getAdapterPosition());
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView name;
        View bar;

        VH(View v) {
            super(v);
            name = v.findViewById(R.id.tv_group_name);
            bar = v.findViewById(R.id.v_group_bar);
        }
    }
}