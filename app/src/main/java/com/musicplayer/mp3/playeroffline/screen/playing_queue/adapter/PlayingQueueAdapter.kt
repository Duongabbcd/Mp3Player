package com.musicplayer.mp3.playeroffline.screen.playing_queue.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.databinding.ItemQueueSongBinding
import com.musicplayer.mp3.playeroffline.screen.home.bottomsheet.SongBottomSheet
import com.musicplayer.mp3.playeroffline.utils.Constant
import com.musicplayer.mp3.playeroffline.utils.Utils
import com.example.service.model.Audio
import com.example.service.service.MusicPlayerRemote
import com.musicplayer.mp3.playeroffline.screen.home.OnDisplayAdsListener
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.utils.Utils.hideKeyboardAndShowBottomSheet

class PlayingQueueAdapter (private val onDisplayAdsListener: () -> Unit) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private var items: MutableList<Any> = mutableListOf()
    private lateinit var context: Context

    var lastVisibleItemPosition = -1

    private var playingAudio: Audio = Audio.EMPTY_SONG

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        context = parent.context
        val itemSongBinding =
            ItemQueueSongBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return QueueSongViewHolder(itemSongBinding)
    }

    fun updateData(list: List<Any>) {
        println("updateData: $list")
        lastVisibleItemPosition = 9999
        items.clear()
        items.addAll(list)

        notifyDataSetChanged()
    }


    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if(holder is QueueSongViewHolder) {
            holder.bind(position)
        }
    }

    fun updateSelectSong(audio: Audio) {
        playingAudio = audio
        notifyDataSetChanged()
    }


    inner class QueueSongViewHolder(private val binding: ItemQueueSongBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(position: Int) {
            val song =  items[position] as Audio

            binding.apply {
                val songTitle = song.mediaObject?.title
                val songArt =
                    Utils.getAlbumArt(context,song.mediaObject?.path ?: "")
                println("currentAudio: $songArt")

                songName.text = songTitle

                if (songArt != null) {
                    binding.songAvatar.setImageBitmap(songArt)
                } else {
                    binding.songAvatar.setImageResource(R.drawable.icon_avt_song)
                }

                if(song == playingAudio) {
                    binding.iconDrag.gone()
                    binding.animation.visible()
                } else {
                    binding.iconDrag.visible()
                    binding.animation.gone()
                }

                binding.numberSong.text =
                    if (song.artistName.isEmpty() || !song.artistName[0].isLetter() || song.artistName.contains(
                            Constant.UNKNOWN_STRING,
                            true
                        )
                    ) context.resources.getString(R.string.unknown_artist) else song.artistName


//                iconDrag.setOnClickListener {
//                    context.hideKeyboardAndShowBottomSheet(binding.root) {
//                        val bottomSheet = SongBottomSheet(context, onDisplayAdsListener)
//                        bottomSheet.setAudio(song)
//                        bottomSheet.show()
//                    }
//                }

                root.setOnClickListener {
                    MusicPlayerRemote.openQueue(ArrayList(items), position, false)
                    notifyItemChanged(position)
                }


            }
        }
    }

}