package com.musicplayer.mp3.playeroffline.screen.home.adapter

import android.content.Context
import android.net.Uri
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.recyclerview.widget.RecyclerView
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.databinding.ItemSongBinding
import com.musicplayer.mp3.playeroffline.screen.detail.DetailPlaylistActivity
import com.musicplayer.mp3.playeroffline.screen.detail.bottomsheet.PlaylistSongBottomSheet
import com.musicplayer.mp3.playeroffline.screen.home.bottomsheet.SongBottomSheet
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.utils.Constant
import com.musicplayer.mp3.playeroffline.utils.Utils
import com.example.service.model.Audio
import com.example.service.service.MusicPlayerRemote
import com.example.service.utils.DisplayMode
import com.example.service.utils.PlaylistUtils
import com.example.service.utils.Utils.findOriginalIndex
import com.example.service.utils.Utils.removeDiacritics
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.databinding.ItemSongHeaderBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.musicplayer.mp3.playeroffline.utils.Utils.hideKeyboardAndShowBottomSheet

class SongAdapter(
    private val listener: OnPlaylistClickListener? = null,
    private val isPlaylist: Boolean = false,
    private val displayMode: DisplayMode = DisplayMode.AUDIO,
    private val onSelectListener: (Audio) -> Unit,
    private val onPlayerActivity: () -> Unit,
    private val onDisableAdsListener: () -> Unit
) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    interface OnPlaylistClickListener {
        fun onShowAds(frameLayout: FrameLayout)
    }
    
    private var items: MutableList<Audio> = mutableListOf()
    private var selectedItems: MutableList<Audio> = mutableListOf()
    private var keys = ""

    private lateinit var context: Context

    private var isShowSelection = false

    var lastVisibleItemPosition = -1

    private var playingSong = Audio.EMPTY_SONG

    private var startedFromOnResume = false

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        context = parent.context
        if(viewType == PlaylistAdapter.VIEW_TYPE_HEADER) {
            val itemSongHeaderBinding =
                ItemSongHeaderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return SongHeaderViewHolder(itemSongHeaderBinding)
        }
        val itemSongBinding =
            ItemSongBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return SongViewHolder(itemSongBinding)
    }

    fun updateData(list: List<Audio>) {
        println("updateData: $list")
        lastVisibleItemPosition = 9999
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun getPlayingSong(audio: Audio) {
        playingSong = audio
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        val audio = items[position]
        return if(audio ==  Audio.EMPTY_SONG) PlaylistAdapter.VIEW_TYPE_HEADER else PlaylistAdapter.VIEW_TYPE_ITEM
    }


    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is SongViewHolder) {
            holder.bind(position)
        } else if(holder is SongHeaderViewHolder) {
            holder.bind()
        }
    }

    fun getSearchInput(input: String) {
        println("getSearchInput 2: $input")
        keys = input
    }

    fun displaySelection(input: Boolean = false) {
        isShowSelection = input
        notifyDataSetChanged()
    }

    fun displayAllSelected(input: List<Audio>) {
        println("displayAllSelected: $input")
        selectedItems.clear()
        selectedItems.addAll(input)
        notifyDataSetChanged()
    }

    inner class SongViewHolder(private val binding: ItemSongBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(position: Int) {
            val song = items[position]
            binding.apply {
                val string =
                    song.mediaObject?.path?.let { it.substring(it.lastIndexOf('/') + 1, it.length) }
                val songTitle = song.mediaObject?.title
                val songArt =
                    Utils.getAlbumArtBitmap(context, Uri.parse(song.mediaObject?.path) )
                println("currentAudio: $songArt")

                if (selectedItems.contains(song)) {
                    selectIcon.setImageResource(R.drawable.checkbox_sorting_select)
                } else {
                    selectIcon.setImageResource(R.drawable.checkbox_un_select)
                }

                songName.setTextColor(context.resources.getColor(R.color.white))
                songArtist.setTextColor(context.resources.getColor(R.color.subTitle))

                if (isShowSelection) {
                    selectIcon.visible()
                    root.setOnClickListener {
                        onSelectListener(song)
                    }
                    moreIcon.gone()
                    favourite.gone()
                } else {
                    selectIcon.gone()
                    root.setOnClickListener {
                        val startPlaying = RemoteConfig.INTER_HOME_070625 == "0"
                        MusicPlayerRemote.openQueue(ArrayList(items), position, startPlaying)
                        notifyItemChanged(position)
                        onPlayerActivity()
                    }
                    moreIcon.visible()
                    favourite.gone()
                }

                if (songArt != null) {
                    binding.songAvatar.setImageBitmap(songArt)
                } else {
                    binding.songAvatar.setImageResource(R.drawable.icon_avt_song)
                }

                binding.songArtist.text =
                    if (song.artistName.isEmpty() || !song.artistName[0].isLetter() || song.artistName.contains(
                            Constant.UNKNOWN_STRING,
                            true
                        )
                    ) context.resources.getString(R.string.unknown_artist) else song.artistName

                val title = if (songTitle.isNullOrEmpty()) string else songTitle

                try {
                    val spannable = SpannableString(title)
                    val normalizedTitle = title?.removeDiacritics() ?: ""
                    val normalizedKey = keys.removeDiacritics().trim()
                    println("spannable: $title and $keys")
                    val startIndex = normalizedTitle.indexOf(normalizedKey, ignoreCase = true) ?: 0
                    if (startIndex >= 0) {
                        // Find matching substring in original title
                        // This isn't always reliable if chars map ambiguously — for better accuracy, do char-by-char mapping if needed
                        val originalStart = findOriginalIndex(title!!, normalizedTitle, startIndex)
                        val originalEnd = originalStart + keys.length


                        spannable.setSpan(
                            ForegroundColorSpan(context.getColor(R.color.high_light)),
                            originalStart,
                            originalEnd.coerceAtMost(title.length), // Prevent IndexOutOfBounds
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                    binding.songName.text = spannable
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                moreIcon.setOnClickListener {
                    // Use the utility function to properly handle keyboard hiding before showing bottom sheet
                    context.hideKeyboardAndShowBottomSheet(binding.root) {
                        if (isPlaylist) {
                            val bottomSheet = PlaylistSongBottomSheet(context, onDisableAdsListener)
                            bottomSheet.setAudio(song, DetailPlaylistActivity.idPlaylist)
                            bottomSheet.show()
                        } else {
                            val bottomSheet = SongBottomSheet(context, onDisableAdsListener)
                            bottomSheet.setAudio(song, isAlbumMode = displayMode == DisplayMode.ALBUM)
                            bottomSheet.show()
                        }
                    }
                }



            }
        }

        fun isItemVisible(view: View, deleteLayout: View): Boolean {
            val location = IntArray(2)
            val deleteLocation = IntArray(2)

            view.getLocationOnScreen(location)
            deleteLayout.getLocationOnScreen(deleteLocation)

            val itemBottom = location[1] + view.height
            val deleteTop = deleteLocation[1]

            // Return true only if item is fully above the deleteLayout
            return itemBottom < deleteTop
        }


        private suspend fun updateFavourite(song: Audio, position: Int) {
            try {
                val isFavourite =
                    PlaylistUtils.getInstance(context)?.checkIsFavourite(song)
                println("updateFavourite: $isFavourite")
                val res = if (isFavourite == true) {
                    R.drawable.icon_favourite
                } else {
                    R.drawable.icon_unfavourite
                }
                withContext(Dispatchers.Main) {
                    binding.favourite.setImageResource(res)
                    notifyItemChanged(position)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

        }
    }

    inner class SongHeaderViewHolder(private val binding: ItemSongHeaderBinding) :RecyclerView.ViewHolder(binding.root) {
        fun bind() {
            binding.apply {
               listener?.onShowAds(customFrame)
            }
        }
    }
}