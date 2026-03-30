package com.musicplayer.mp3.playeroffline.screen.home.adapter

import android.content.Context
import android.content.Intent
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.service.model.Album
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.databinding.ItemArtistBinding
import com.example.service.model.Artist
import com.example.service.utils.Utils.findOriginalIndex
import com.example.service.utils.Utils.removeDiacritics
import com.musicplayer.mp3.playeroffline.databinding.ItemAlbumBinding
import com.musicplayer.mp3.playeroffline.databinding.ItemSongHeaderBinding

class ArtistAdapter(private val listener: SongAdapter.OnPlaylistClickListener? = null,private val onClickListener : (Artist) -> Unit):  RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private var items: ArrayList<Artist> = arrayListOf()
    private var keys = ""
    private lateinit var context: Context

    var lastVisibleItemPosition = -1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        context = parent.context
        if(viewType == PlaylistAdapter.VIEW_TYPE_HEADER) {
            val itemSongHeaderBinding =
                ItemSongHeaderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ArtistHeaderViewHolder(itemSongHeaderBinding)
        }
        val itemArtistBinding =
            ItemArtistBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ArtistViewHolder(itemArtistBinding)
    }

    fun updateData(list: List<Artist>) {
        lastVisibleItemPosition = 9999
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun getSearchInput(input: String?) {
        keys = input ?: ""
    }

    override fun getItemViewType(position: Int): Int {
        val album = items[position]
        return if(album == Artist.ARTIST_EMPTY) PlaylistAdapter.VIEW_TYPE_HEADER else PlaylistAdapter.VIEW_TYPE_ITEM
    }


    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if(holder is ArtistViewHolder) {
            holder.bind(position)
        }
    }

    inner class ArtistViewHolder(private val binding: ItemArtistBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(position: Int) {
            val artist =  items[position]
            val title = if(artist.nameArtist.equals("<unknown>", true)) {
                context.getString(R.string.unknown_artist)
            } else {
                artist.nameArtist
            }
            binding.apply {
                val text = if(artist.numberSong.size <= 1) {
                    context.resources.getString(R.string.one_song)
                } else {
                    context.resources.getString(R.string.many_songs)
                }
                artistSongCount.text = artist.numberSong.size.toString().plus(" $text")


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
                    artistName.text = spannable
                } catch (e: Exception) {
                    e.printStackTrace()
                }



                root.setOnClickListener {
                    onClickListener(artist)
                }
            }
        }
    }

    inner class ArtistHeaderViewHolder(private val binding: ItemSongHeaderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind() {
            binding.apply {
                listener?.onShowAds(customFrame)
            }
        }
    }
}