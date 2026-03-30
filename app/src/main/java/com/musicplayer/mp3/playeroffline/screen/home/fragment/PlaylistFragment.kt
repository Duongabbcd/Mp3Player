package com.musicplayer.mp3.playeroffline.screen.home.fragment

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.FrameLayout
import androidx.core.app.ActivityCompat
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.service.model.Playlist
import com.example.service.utils.PlaylistUtils
import com.example.service.utils.PreferenceUtil
import com.example.service.utils.Utils.findOriginalIndex
import com.example.service.utils.Utils.removeDiacritics
import com.musicplayer.mp3.playeroffline.BaseFragment
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.databinding.FragmentPlaylistBinding
import com.musicplayer.mp3.playeroffline.screen.detail.DetailPlaylistActivity
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity
import com.musicplayer.mp3.playeroffline.screen.home.OnDisplayAdsListener
import com.musicplayer.mp3.playeroffline.screen.home.adapter.PlaylistAdapter
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter
import com.musicplayer.mp3.playeroffline.screen.home.bottomsheet.SortBottomSheet
import com.musicplayer.mp3.playeroffline.screen.home.fragment.SongFragment.OnButtonClickListener
import com.musicplayer.mp3.playeroffline.screen.home.fragment.SongFragment.OnMoveScreenListener
import com.musicplayer.mp3.playeroffline.screen.playlist.bottomsheet.PlaylistBottomSheet
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class PlaylistFragment : BaseFragment<FragmentPlaylistBinding>(FragmentPlaylistBinding::inflate) {
    private val playlistAdapter: PlaylistAdapter by lazy {
        PlaylistAdapter(   listener = object : SongAdapter.OnPlaylistClickListener {
            override fun onShowAds(frameLayout: FrameLayout) {
                openCustomAds?.onDisplayCustomAdsListener(frameLayout)
            }
        },{
            withSafeContext { ctx ->
                val dialogName = PlaylistBottomSheet(ctx)
                dialogName.setOnReloadData {
                    viewModel.getAllPlaylists()
                }
                dialogName.show()
            }
        }
    ) { playlist ->
            callback?.onOpenPlaylistDetail(playlist)
        }
    }

    private val viewModel: MainViewModel by activityViewModels()
    private var callback: OpenPlaylistDetailListener? = null
    private var openCustomAds: OnDisplayAdsListener? = null

    override fun onResume() {
        super.onResume()
        viewModel.getAllPlaylists()
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is OpenPlaylistDetailListener && context is OnDisplayAdsListener) {
            callback = context
            openCustomAds = context
        } else {
            throw ClassCastException("$context must implement both OnButtonClickListener and OnMoveScreenListener")
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.apply {
            allPlaylists.adapter = playlistAdapter
            withSafeContext { ctx ->
                allPlaylists.layoutManager = LinearLayoutManager(ctx)
            }

//            displayFavourite()
            observePlaylists()


            filter.setOnClickListener {
                withSafeContext { ctx ->
                    val dialog = SortBottomSheet(ctx, true) { string ->
                        PreferenceUtil.getInstance(ctx)?.setSongPlaylistSortOrder(string)
                        viewModel.getAllPlaylists()
                    }
                    dialog.show()
                }
            }


            viewModel.searchInput.observe(viewLifecycleOwner) { input ->
                playlistAdapter.getSearchInput(input)
            }

            // For RecyclerView scroll
            allPlaylists.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE) {
                        viewModel.checkKeyboard(true)
                    }
                }
            })

            viewModel.isLoading.observe(viewLifecycleOwner) { input ->
                if (input) {
                    progressBar.visible()
                } else {
                    progressBar.gone()
                }
            }

        }
    }

    private fun displayFavourite() {
      binding.apply {
          val ctx = context ?: return
         CoroutineScope(Dispatchers.IO).launch {
             val playlist = PlaylistUtils.getInstance(ctx)?.getPlaylistById( -1) ?: return@launch
             val title = playlist.title

             withContext(Dispatchers.Main) {
                 binding.apply {
                     binding.favouriteName.text = title

                     val songCount = if(playlist.tracks.size <= 1) {
                         ctx.resources.getString(R.string.one_song)
                     } else {
                         ctx.resources.getString(R.string.many_songs)
                     }

                     customLayout.visible()
                     Glide.with(ctx).load(Uri.parse(playlist.thumbUri)).placeholder(R.drawable.icon_avt_song).error(R.drawable.icon_avt_song).into(
                         binding.cardView
                     )

                     binding.favouriteSongCount.text = playlist.tracks.size.toString().plus(" $songCount")

                     highlightFavName(title, ctx)

                     root.setOnClickListener {
                       callback?.onOpenPlaylistDetail(playlist)
                     }

                 }
             }
         }
      }
    }


    private fun highlightFavName(title: String, context: Context) {
            try {
                viewModel.searchInput.observe(viewLifecycleOwner) { keys ->
                val spannable = SpannableString(title)
                val normalizedTitle = title.removeDiacritics()
                val normalizedKey = keys.removeDiacritics().trim()
                println("spannable: $title and $keys")
                println("spannable 1: $normalizedTitle and $normalizedKey")
                val startIndex = normalizedTitle.indexOf(normalizedKey, ignoreCase = true)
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
                binding.favouriteName.text = spannable
            }
        } catch (e: Exception) {
                e.printStackTrace()
            }
    }


    private fun observePlaylists() {
        binding.apply {
            viewModel.allPlaylists.observe(viewLifecycleOwner) { items ->
                println("newPlaylist: $items")
                val size = items.size

                binding.playlistCount.text = "($size) "
                if (size > 0) {
                    val list = mutableListOf(Playlist.PLAYLIST_EMPTY)
                    list.addAll(items)
                    binding.allFunctions.visible()
                    allPlaylists.visible()
                    playlistAdapter.updateData(list)
                } else {
                    binding.allFunctions.gone()
                    binding.allPlaylists.gone()
                }
            }
        }

    }

    interface OpenPlaylistDetailListener {
        fun onOpenPlaylistDetail(playlist: Playlist)
    }

    companion object {
        @JvmStatic
        fun newInstance() = PlaylistFragment().apply {}


        private fun openPlaylistDetail(context: Context, playlist: Playlist) {
            val intent = Intent(context, DetailPlaylistActivity::class.java)
            DetailPlaylistActivity.idPlaylist = playlist.id ?: -1
            context.startActivity(intent)
        }

        fun openPlaylist(context: Context, playlist: Playlist) {
            if (RemoteConfig.INTER_HOME_070625 != "0") {
                AdsManager.loadAndShowInterSP2(
                    context,
                    AdsManager.INTER_HOME,
                    "INTER_HOME",
                    object : AdsManager.AdListenerWithNative {
                        override fun onAdClosedOrFailed() {
                            openPlaylistDetail(context, playlist)
                        }

                        override fun onAdClosedOrFailedWithNative() {
                            openPlaylistDetail(context, playlist)
                        }

                    })
            } else {
                openPlaylistDetail(context, playlist)
            }
        }
    }

}