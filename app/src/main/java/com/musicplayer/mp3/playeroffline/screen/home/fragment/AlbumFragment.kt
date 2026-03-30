package com.musicplayer.mp3.playeroffline.screen.home.fragment

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.service.model.Album
import com.example.service.model.Artist
import com.musicplayer.mp3.playeroffline.BaseFragment
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.databinding.FragmentAlbumBinding
import com.musicplayer.mp3.playeroffline.screen.album.AlbumActivity
import com.musicplayer.mp3.playeroffline.screen.artist.ArtistActivity
import com.musicplayer.mp3.playeroffline.screen.home.OnDisplayAdsListener
import com.musicplayer.mp3.playeroffline.screen.home.adapter.AlbumAdapter
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter
import com.musicplayer.mp3.playeroffline.screen.home.fragment.PlaylistFragment.OpenPlaylistDetailListener
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AlbumFragment : BaseFragment<FragmentAlbumBinding>(FragmentAlbumBinding::inflate) {
    private val albumAdapter =
        AlbumAdapter(listener = object : SongAdapter.OnPlaylistClickListener {

            override fun onShowAds(frameLayout: FrameLayout) {
                println("onViewCreated AlbumFragment: ${RemoteConfig.NATIVE_CUSTOM_HOME_070625}")
                openCustomAds?.onDisplayCustomAdsListener(frameLayout)
            }
        }, onClickListener = { album ->
            callback?.onOpenAlbumDetail(album)
        })
    private var callback: OpenAlbumListener? = null
    private var openCustomAds: OnDisplayAdsListener? = null


    private val viewModel: MainViewModel by activityViewModels()

    override fun onResume() {
        super.onResume()
        viewModel.getAllAlbums()
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is OpenAlbumListener && context is OnDisplayAdsListener) {
            callback = context
            openCustomAds = context
        } else {
            throw ClassCastException("$context must implement both OnButtonClickListener and OnMoveScreenListener")
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        binding.apply {
            allAlbums.adapter = albumAdapter
            withSafeContext { ctx ->
                allAlbums.layoutManager = LinearLayoutManager(ctx)
            }


            viewModel.allAlbums.observe(viewLifecycleOwner) { items ->
                emptyLayout.gone()
                allAlbums.visible()
                val size = items.size
                binding.albumCount.text = "($size) "
                if (items.isEmpty()) {
                    emptyLayout.visible()
                    allAlbums.gone()
                    return@observe
                }
                val list = mutableListOf(Album.ALBUM_EMPTY)
                list.addAll(items)

                albumAdapter.updateData(list)
            }

            viewModel.searchInput.observe(viewLifecycleOwner) { input ->
                albumAdapter.getSearchInput(input)
            }

            // For RecyclerView scroll
            allAlbums.addOnScrollListener(object : RecyclerView.OnScrollListener() {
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

            viewModel.isShowSearch.observe(viewLifecycleOwner) { result ->
                if (result) {
                    allFunctions.gone()
                } else {
                    allFunctions.visible()
                }
            }

            viewModel.displayAllFunctions.observe(viewLifecycleOwner) {
                binding.allFunctions.isVisible = it
            }
        }
    }

    interface OpenAlbumListener {
        fun onOpenAlbumDetail(album: Album)
    }


    companion object {
        @JvmStatic
        fun newInstance() = AlbumFragment().apply { }

        private fun openAlbumDetail(context: Context, album: Album) {
            val intent = Intent(context, AlbumActivity::class.java)
            AlbumActivity.album = album
            context.startActivity(intent)
        }


        fun openAlbum(context: Context, album: Album) {
            if (RemoteConfig.INTER_HOME_070625 != "0") {
                AdsManager.loadAndShowInterSP2(
                    context,
                    AdsManager.INTER_HOME,
                    "INTER_HOME",
                    object : AdsManager.AdListenerWithNative {
                        override fun onAdClosedOrFailed() {
                            openAlbumDetail(context, album)
                        }

                        override fun onAdClosedOrFailedWithNative() {
                            openAlbumDetail(context, album)
                        }

                    })
            } else {
                openAlbumDetail(context, album)
            }
        }
    }
}