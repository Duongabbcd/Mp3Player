package com.musicplayer.mp3.playeroffline.screen.home.adapter

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.service.model.Playlist
import com.example.service.utils.Utils.findOriginalIndex
import com.example.service.utils.Utils.removeDiacritics
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.databinding.ItemPlaylistBinding
import com.musicplayer.mp3.playeroffline.databinding.ItemPlaylistHeaderBinding
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter.OnPlaylistClickListener
import com.musicplayer.mp3.playeroffline.utils.Common.visible

class PlaylistAdapter(
    private val listener: OnPlaylistClickListener? = null,
    private val onCreateNewPlaylist: () -> Unit,
    private val onOpenListener: (Playlist) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items: ArrayList<Playlist> = arrayListOf()
    private var searchKey: String = ""

    override fun getItemCount(): Int = items.size

    override fun getItemViewType(position: Int): Int {
        return if (items[position].id == Playlist.PLAYLIST_EMPTY.id) VIEW_TYPE_HEADER else VIEW_TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)

        return if (viewType == VIEW_TYPE_HEADER) {
            val binding = ItemPlaylistHeaderBinding.inflate(inflater, parent, false)
            PlaylistHeaderViewHolder(binding)
        } else {
            val binding = ItemPlaylistBinding.inflate(inflater, parent, false)
            PlaylistViewHolder(binding)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is PlaylistHeaderViewHolder -> holder.bind()
            is PlaylistViewHolder -> holder.bind(items[position])
        }
    }

    fun updateData(list: List<Playlist>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun getSearchInput(key: String?) {
        searchKey = key ?: ""
    }

    inner class PlaylistHeaderViewHolder(private val binding: ItemPlaylistHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind() {
            binding.apply {
                createNewPlaylist.setOnClickListener {
                    onCreateNewPlaylist()

                }

                listener?.onShowAds(binding.customFrame)
            }

        }
    }

    inner class PlaylistViewHolder(private val binding: ItemPlaylistBinding) :
        RecyclerView.ViewHolder(binding.root) {

        @SuppressLint("SetTextI18n")
        fun bind(playlist: Playlist) {
            val context = binding.root.context

            binding.apply {
                customLayout.visible()

                Glide.with(context)
                    .load(Uri.parse(playlist.thumbUri))
                    .placeholder(R.drawable.icon_avt_song)
                    .error(R.drawable.icon_avt_song)
                    .into(cardView)

                val songText = context.getString(
                    if (playlist.tracks.size <= 1) R.string.one_song else R.string.many_songs
                )
                playlistSize.text = "${playlist.tracks.size} $songText"

                val displayTitle = when (playlist.title) {
                    "My favourite" -> context.getString(R.string.favourite)
                    "Last added" -> context.getString(R.string.last_added)
                    else -> playlist.title
                }

                // Highlight search key if applicable
                playlistName.text = getHighlightedText(displayTitle, searchKey, context)

                root.setOnClickListener {
                    onOpenListener(playlist)
                }
            }
        }

        private fun getHighlightedText(title: String, key: String, context: Context): SpannableString {
            return try {
                val spannable = SpannableString(title)
                val normalizedTitle = title.removeDiacritics()
                val normalizedKey = key.removeDiacritics().trim()
                val startIndex = normalizedTitle.indexOf(normalizedKey, ignoreCase = true)

                if (startIndex >= 0) {
                    val originalStart = findOriginalIndex(title, normalizedTitle, startIndex)
                    val originalEnd = (originalStart + key.length).coerceAtMost(title.length)
                    spannable.setSpan(
                        ForegroundColorSpan(context.getColor(R.color.high_light)),
                        originalStart,
                        originalEnd,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
                spannable
            } catch (e: Exception) {
                SpannableString(title)
            }
        }
    }

    companion object {
        const val VIEW_TYPE_HEADER = 0
        const val VIEW_TYPE_ITEM = 1
    }
}
