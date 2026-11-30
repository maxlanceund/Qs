package com.qs

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView

class VideoAdapter(
    private val uris: List<Uri>
) : RecyclerView.Adapter<VideoAdapter.VideoVH>() {

    private var currentPos = -1
    private var player: ExoPlayer? = null

    inner class VideoVH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val zoomLayout: ZoomableFrameLayout = itemView as ZoomableFrameLayout
        val playerView: PlayerView = itemView.findViewById(R.id.playerView)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoVH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_video, parent, false)
        return VideoVH(view)
    }

    override fun onBindViewHolder(holder: VideoVH, position: Int) {
        val uri = uris[position]
        val mediaItem = MediaItem.fromUri(uri)

        // 释放旧播放器
        holder.playerView.player?.release()
        val exoPlayer = ExoPlayer.Builder(holder.itemView.context).build()
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        holder.playerView.player = exoPlayer

        // 放大状态控制ViewPager2是否可滑动
        holder.zoomLayout.setOnTouchListener { _, event ->
            if (holder.zoomLayout.isZoomed()) {
                holder.itemView.parent.requestDisallowInterceptTouchEvent(true)
            } else {
                holder.itemView.parent.requestDisallowInterceptTouchEvent(false)
            }
            false
        }
    }

    override fun getItemCount(): Int = uris.size

    fun setCurrent(pos: Int) {
        currentPos = pos
        notifyDataSetChanged()
    }

    override fun onViewRecycled(holder: VideoVH) {
        super.onViewRecycled(holder)
        holder.playerView.player?.release()
        holder.playerView.player = null
    }
}
