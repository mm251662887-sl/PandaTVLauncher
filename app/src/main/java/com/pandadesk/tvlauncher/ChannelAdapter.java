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
import java.util.Locale;

/**
 * 频道列表：一行 = 频道号（001）+ 台标 + 频道名，按机顶盒的样式排版。
 * 频道号来自整个频道表的下标，切分类也不会变，数字键可直接输入跳转。
 */
public class ChannelAdapter extends RecyclerView.Adapter<ChannelAdapter.VH> {

    public interface Listener {
        void onPlay(Channel channel, int position);

        void onLongPress(Channel channel);
    }

    private final List<Channel> items = new ArrayList<>();
    private final Listener listener;
    private int playingIndex = -1;
    private final int logoSizePx;
    private static final int COL_NORMAL = 0xFFF3F5F8;
    private static final int COL_NOSRC = 0xFF6B7686;

    public ChannelAdapter(Listener listener, int logoSizePx) {
        this.listener = listener;
        this.logoSizePx = logoSizePx;
    }

    public void submit(List<Channel> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    public List<Channel> items() {
        return items;
    }

    public void setPlayingIndex(int index) {
        int old = playingIndex;
        playingIndex = index;
        if (old >= 0) notifyItemChanged(old);
        if (index >= 0 && index < items.size()) notifyItemChanged(index);
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_channel, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final VH holder, int position) {
        final Channel c = items.get(position);
        holder.no.setText(String.format(Locale.US, "%03d", c.no));
        holder.name.setText(c.name);
        boolean noSrc = c.noSource();
        holder.name.setTextColor(noSrc ? COL_NOSRC : COL_NORMAL);
        holder.nosrc.setVisibility(noSrc ? View.VISIBLE : View.GONE);
        holder.fav.setVisibility(Config.isFavorite(c.key()) ? View.VISIBLE : View.GONE);
        holder.itemView.setSelected(position == playingIndex);

        if (Config.showChannelLogo()) {
            LogoLoader.load(c.logo, holder.logo, logoSizePx);
        } else {
            holder.logo.setTag(null);
            holder.logo.setImageDrawable(null);
            holder.logo.setVisibility(View.GONE);
        }

        UiUtil.focusScale(holder.itemView);
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onPlay(c, holder.getAdapterPosition());
            }
        });
        holder.itemView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (listener != null) listener.onLongPress(c);
                return true;
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView no;
        TextView name;
        TextView nosrc;
        ImageView logo;
        ImageView fav;

        VH(View v) {
            super(v);
            no = v.findViewById(R.id.tv_no);
            name = v.findViewById(R.id.tv_name);
            nosrc = v.findViewById(R.id.tv_nosrc);
            logo = v.findViewById(R.id.iv_logo);
            fav = v.findViewById(R.id.iv_fav);
        }
    }
}