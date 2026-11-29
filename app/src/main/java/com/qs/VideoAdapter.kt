package com.qs

import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView

class VideoAdapter(
    private val context: Context,
    private val videos: List<Uri>,
    private val historyStore: HistoryStore?,
    private val onPlayStateChange: () -> Unit
) : RecyclerView.Adapter<VideoAdapter.VH>() {

    private var currentPos = 0
    private var sharedPlayer: ExoPlayer? = null

    inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val playerView: PlayerView = itemView.findViewById(R.id.playerView)
        var player: ExoPlayer? = null

        init {
            playerView.setOnClickListener {
                player?.let { p ->
                    if (p.isPlaying) p.pause() else p.play()
                }
            }
        }

        fun bind(uri: Uri, isCurrent: Boolean) {
            releasePlayer()
            val exo = ExoPlayer.Builder(context).build()
            player = exo
            playerView.player = exo

            val mediaItem = MediaItem.fromUri(uri)
            exo.setMediaItem(mediaItem)
            exo.prepare()

            exo.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    super.onIsPlayingChanged(isPlaying)
                    onPlayStateChange()
                }
            })

            if (isCurrent) {
                exo.play()
            }
        }

        fun releasePlayer() {
            player?.removeAllListeners()
            player?.release()
            player = null
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(context).inflate(R.layout.item_video, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(videos[position], position == currentPos)
    }

    override fun getItemCount(): Int = videos.size

    fun setCurrent(pos: Int) {
        currentPos = pos
        notifyDataSetChanged()
    }

    fun isPlaying(position: Int): Boolean {
        val holder = findViewHolderForAdapterPosition(position) as? VH
        return holder?.player?.isPlaying == true
    }

    fun saveCurrentPosition() {
        historyStore?.save(videos[currentPos])
    }

    fun releaseAll() {
        for (i in 0 until itemCount) {
            val holder = findViewHolderForAdapterPosition(i) as? VH
            holder?.releasePlayer()
        }
    }

    override fun onViewRecycled(holder: VH) {
        super.onViewRecycled(holder)
        holder.releasePlayer()
    }
}
