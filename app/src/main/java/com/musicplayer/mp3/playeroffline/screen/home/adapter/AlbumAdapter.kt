package com.musicplayer.mp3.playeroffline.screen.home.adapter

import android.content.Context
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.databinding.ItemAlbumBinding
import com.example.service.model.Album
import com.example.service.utils.Utils.findOriginalIndex
import com.example.service.utils.Utils.removeDiacritics
import com.musicplayer.mp3.playeroffline.databinding.ItemSongHeaderBinding

class AlbumAdapter(private val listener: SongAdapter.OnPlaylistClickListener? = null, private val onClickListener: (Album) -> Unit) :  RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private var items: ArrayList<Album> = arrayListOf()
    private var keys = ""
    private lateinit var context: Context

    var lastVisibleItemPosition = -1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        context = parent.context
        if(viewType == PlaylistAdapter.VIEW_TYPE_HEADER) {
            val itemSongHeaderBinding =
                ItemSongHeaderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return AlbumHeaderViewHolder(itemSongHeaderBinding)
        }
        val itemAlbumBinding =
            ItemAlbumBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return AlbumViewHolder(itemAlbumBinding)
    }

    fun updateData(list: List<Album>) {
        lastVisibleItemPosition = 9999
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun getSearchInput(input: String?) {
        keys = input ?: ""
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if(holder is AlbumViewHolder) {
            holder.bind(position)
        } else if(holder is AlbumHeaderViewHolder) {
            holder.bind()
        }
    }

    override fun getItemViewType(position: Int): Int {
        val album = items[position]
        return if(album == Album.ALBUM_EMPTY) PlaylistAdapter.VIEW_TYPE_HEADER else PlaylistAdapter.VIEW_TYPE_ITEM
    }

    inner class AlbumViewHolder(private val binding: ItemAlbumBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(position: Int) {
            val album =  items[position]
            val title = album.albumName
            binding.apply {
                val text = if(album.numberSong.toInt() <= 1) {
                    context.resources.getString(R.string.one_song)
                } else {
                    context.resources.getString(R.string.many_songs)
                }
                albumSize.text = album.numberSong.toString().plus(" $text")

                try {
                    val spannable = SpannableString(title)
                    val normalizedTitle = title.removeDiacritics() ?: ""
                    val normalizedKey = keys.removeDiacritics().trim()
                    println("spannable: $title and $keys")
                    val startIndex = normalizedTitle.indexOf(normalizedKey, ignoreCase = true) ?: 0
                    if (startIndex >= 0) {
                        val originalStart = findOriginalIndex(title, normalizedTitle, startIndex)
                        val originalEnd = originalStart + keys.length


                        spannable.setSpan(
                            ForegroundColorSpan(context.getColor(R.color.high_light)),
                            originalStart,
                            originalEnd.coerceAtMost(title.length), // Prevent IndexOutOfBounds
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                    albumName.text = spannable
                } catch (e: Exception) {
                    e.printStackTrace()
                }


                root.setOnClickListener {
                    onClickListener(album)
                }
            }
        }
    }

    inner class AlbumHeaderViewHolder(private val binding: ItemSongHeaderBinding) :RecyclerView.ViewHolder(binding.root) {
        fun bind() {
            binding.apply {
                listener?.onShowAds(customFrame)
            }
        }
    }

}