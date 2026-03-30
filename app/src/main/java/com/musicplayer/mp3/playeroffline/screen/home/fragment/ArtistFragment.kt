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
import com.example.service.model.Artist
import com.musicplayer.mp3.playeroffline.BaseFragment
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.databinding.FragmentArtistBinding
import com.musicplayer.mp3.playeroffline.screen.artist.ArtistActivity
import com.musicplayer.mp3.playeroffline.screen.home.OnDisplayAdsListener
import com.musicplayer.mp3.playeroffline.screen.home.adapter.ArtistAdapter
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import dagger.hilt.android.AndroidEntryPoint


@AndroidEntryPoint
class ArtistFragment : BaseFragment<FragmentArtistBinding>(FragmentArtistBinding::inflate) {
    private val artistAdapter =
        ArtistAdapter(listener = object : SongAdapter.OnPlaylistClickListener {

            override fun onShowAds(frameLayout: FrameLayout) {
                println("onViewCreated ArtistFragment: ${RemoteConfig.NATIVE_CUSTOM_HOME_070625}")
                openCustomAds?.onDisplayCustomAdsListener(frameLayout)
            }
        }, onClickListener = { artist ->
            callback?.onOpenArtistDetail(artist)
        })

    override fun onResume() {
        super.onResume()

        viewModel.getAllArtists()

    }

    private var callback: OpenArtistListener? = null
    private var openCustomAds: OnDisplayAdsListener? = null
    private val viewModel: MainViewModel by activityViewModels()

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is OpenArtistListener && context is OnDisplayAdsListener) {
            callback = context
            openCustomAds = context
        } else {
            throw ClassCastException("$context must implement both OnButtonClickListener and OnMoveScreenListener")
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        binding.apply {
            allArtists.adapter = artistAdapter
            withSafeContext { ctx ->
                allArtists.layoutManager = LinearLayoutManager(ctx)
            }


            viewModel.allArtists.observe(viewLifecycleOwner) { items ->
                emptyLayout.gone()
                allArtists.visible()
                val size = items.size
                binding.artistCount.text = "($size) "

                if (items.isEmpty()) {
                    emptyLayout.visible()
                    allArtists.gone()
                    return@observe
                }
                val list = mutableListOf(Artist.ARTIST_EMPTY)
                list.addAll(items)
                artistAdapter.updateData(list)
            }

            viewModel.searchInput.observe(viewLifecycleOwner) { input ->
                artistAdapter.getSearchInput(input)
            }

            // For RecyclerView scroll
            allArtists.addOnScrollListener(object : RecyclerView.OnScrollListener() {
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


    interface OpenArtistListener {
        fun onOpenArtistDetail(artist: Artist)
    }


    companion object {
        @JvmStatic
        fun newInstance() = ArtistFragment().apply { }

        private fun openArtistDetail(context: Context, artist: Artist) {
            val intent = Intent(context, ArtistActivity::class.java)
            ArtistActivity.artist = artist
            context.startActivity(intent)
        }


        fun openArtist(context: Context, artist: Artist) {
            if (RemoteConfig.INTER_HOME_070625 != "0") {
                AdsManager.loadAndShowInterSP2(
                    context,
                    AdsManager.INTER_HOME,
                    "INTER_HOME",
                    object : AdsManager.AdListenerWithNative {
                        override fun onAdClosedOrFailed() {
                            openArtistDetail(context, artist)
                        }

                        override fun onAdClosedOrFailedWithNative() {
                            openArtistDetail(context, artist)
                        }

                    })
            } else {
                openArtistDetail(context, artist)
            }
        }
    }
}