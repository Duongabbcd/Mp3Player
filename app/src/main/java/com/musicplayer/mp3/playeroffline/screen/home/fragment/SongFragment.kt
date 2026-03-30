package com.musicplayer.mp3.playeroffline.screen.home.fragment

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.admob.max.dktlibrary.AppOpenManager
import com.musicplayer.mp3.playeroffline.BaseFragment
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.databinding.FragmentSongBinding
import com.musicplayer.mp3.playeroffline.screen.detail.bottomsheet.DeleteSongBottomSheet
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter
import com.musicplayer.mp3.playeroffline.screen.home.bottomsheet.SortBottomSheet
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import com.example.service.model.Audio
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.MusicService
import com.example.service.service.MusicService.Companion.REPEAT_MODE_NONE
import com.example.service.service.MusicService.Companion.SHUFFLE_MODE_SHUFFLE
import com.example.service.utils.PreferenceUtil
import com.example.service.utils.Utils
import com.facebook.ads.Ad
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity
import com.musicplayer.mp3.playeroffline.screen.home.OnDisplayAdsListener
import com.musicplayer.mp3.playeroffline.screen.player.PlayerActivity
import com.musicplayer.mp3.playeroffline.screen.search.SearchActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SongFragment : BaseFragment<FragmentSongBinding>(FragmentSongBinding::inflate) {
    private val songAdapter: SongAdapter by lazy {
        SongAdapter (    listener = object : SongAdapter.OnPlaylistClickListener {

            override fun onShowAds(frameLayout: FrameLayout) {
                openCustomAds?.onDisplayCustomAdsListener(frameLayout)
            }
        }, onSelectListener = { item ->
            viewModel.getSelectedAudios(item) }, onPlayerActivity = {
            println("SongFragment: ${callback2 == null}")
            callback2?.onMoveScreenClicked()
        } ) {
            AppOpenManager.getInstance().disableAppResumeWithActivity(MainActivity::class.java)
        }
    }

    private val viewModel: MainViewModel by activityViewModels()
    private val broadcastChange = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            println("broadcastChange: $action")
            if (action == Utils.ACTION_FINISH_DOWNLOAD) {
                CoroutineScope(Dispatchers.Main).launch {
                    if (isActive && isAdded) {
                        viewModel.getAllSongs()
                    }
                }
            }
            if (action == Utils.ACTION_FINISH_DELETE) {
                CoroutineScope(Dispatchers.Main).launch {
                    if (isActive && isAdded) {
                        viewModel.getAllSelectedAudios(listOf())
                        viewModel.getAllSongs()
                        viewModel.checkSelection(false)
                    }
                }
            }
            if(action == MusicService.PLAY_STATE_CHANGED.replace(
                    MusicService.MUSIC_PLAYER_PACKAGE_NAME, MusicService.MUSIC_PACKAGE_NAME
                )) {
                viewModel.getCurrentSong()
            }
        }
    }


    private var callback: OnButtonClickListener? = null
    private var callback2: OnMoveScreenListener? = null
    private var openCustomAds: OnDisplayAdsListener? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        println("onAttach: $context")
        if (context is OnButtonClickListener && context is OnMoveScreenListener && context is OnDisplayAdsListener) {
            callback = context
            callback2 = context
            openCustomAds = context
        } else {
            throw ClassCastException("$context must implement both OnButtonClickListener and OnMoveScreenListener")
        }
    }


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        viewModel.getAllSelectedAudios(listOf())
        binding.apply {
            playAllText.isSelected = true
            allFunctions.gone()
            allSongs.adapter = songAdapter
            withSafeContext { ctx ->
                allSongs.layoutManager = LinearLayoutManager(ctx)
            }

            filter.setOnClickListener {
                withSafeContext { ctx ->
                    val dialog = SortBottomSheet(ctx, false) { string ->
                        PreferenceUtil.getInstance(ctx)?.setSongSortOrder(string)
                        viewModel.getAllSongs()
                    }
                    dialog.show()
                }
            }



            viewModel.allSongs.observe(viewLifecycleOwner) { items ->
                println("allSongs: $items")
                emptyLayout.gone()
                allSongs.visible()
                if (items.isEmpty()) {
                    allFunctions.gone()
                    emptyLayout.visible()
                    allSongs.gone()
                    return@observe
                }
                val list = mutableListOf(Audio.EMPTY_SONG)
                list.addAll(items)
                songAdapter.updateData(list)


                shuffleAll.setOnClickListener {
                    MusicPlayerRemote.openAndShuffleQueue(ArrayList(items), false)
                    MusicPlayerRemote.toggleShuffleMode(SHUFFLE_MODE_SHUFFLE)
                    MusicPlayerRemote.cycleRepeatMode(REPEAT_MODE_NONE)
                    viewModel.getCurrentSong()

                    callback2?.onMoveScreenClicked()
                }

                playAll.setOnClickListener {
                    MusicPlayerRemote.openQueue(ArrayList(items), 0,false)
                    viewModel.getCurrentSong(items[0])
                    callback2?.onMoveScreenClicked()
                }
            }

            viewModel.searchInput.observe(viewLifecycleOwner) { input ->
                println("getSearchInput: $input")
                songAdapter.getSearchInput(input)
                searchText.setText(input)
            }

            viewModel.isLoading.observe(viewLifecycleOwner) { input ->
                if (input) {
                    progressBar.visible()
                } else {
                    progressBar.gone()
                }
            }

            // For RecyclerView scroll
            allSongs.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE) {
                        viewModel.checkKeyboard(true)
                    }
                }
            })

            select.setOnClickListener {
                callback?.onButtonClicked()
                viewModel.checkSelection(true)
            }

            viewModel.isShowSelection.observe(viewLifecycleOwner) { input ->
                println("displaySelection 1: $input")
                songAdapter.displaySelection(input)
                if (input) {
                    searchBar.visible()
                    deleteLayout.visible()
                    playAll.gone()
                    shuffleAll.gone()
                    filter.gone()
                    select.gone()
                } else {
                    searchBar.gone()
                    deleteLayout.gone()
                    allFunctions.visible()
                    playAll.visible()
                    shuffleAll.visible()
                    filter.visible()
                    select.visible()
                }
            }

            searchBar.setOnClickListener {
                withSafeContext { ctx -> startActivity(Intent(ctx, SearchActivity::class.java)) }
            }

            viewModel.allSelectedAudio.observe(viewLifecycleOwner) { items ->
                songAdapter.displayAllSelected(items)
                if (items.size == 0) {
                    deleteButton.setTextColor(resources.getColor(R.color.unselect_sort))
                    deleteButton.backgroundTintList =
                        ColorStateList.valueOf(resources.getColor(R.color.unselect_button))
                    deleteButton.isEnabled = false
                    unselectedLayout.visible()
                } else {
                    unselectedLayout.gone()
                    deleteButton.setTextColor(resources.getColor(R.color.select_sort))
                    deleteButton.backgroundTintList =
                        ColorStateList.valueOf(resources.getColor(R.color.selected_language))
                    deleteButton.isEnabled = true
                    deleteButton.setOnClickListener {
                        withSafeContext { ctx ->
                            val deleteDialog = DeleteSongBottomSheet(ctx)
                            deleteDialog.deleteAudios(items.size) { result ->
                                if(result) {
                                    callback?.onDeleteClicked(items)
                                }
                            }
                            deleteDialog.show()
                        }
                    }
                }
            }

            searchText.apply {
                isFocusable = false
                isFocusableInTouchMode = false
                isClickable = true
                setOnClickListener {
                    withSafeContext { ctx ->
                        startActivity(Intent(ctx, SearchActivity::class.java))
                    }
                }
            }

            viewModel.currentPlayingSong.observe(viewLifecycleOwner) {item ->
                songAdapter.getPlayingSong(item)
            }

            viewModel.isShowSearch.observe(viewLifecycleOwner) {result ->
                if(result) {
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

    override fun onResume() {
        super.onResume()
        println("onViewCreated SongFragment: ${RemoteConfig.NATIVE_CUSTOM_HOME_070625}")
        viewModel.getAllSongs()
    }


    override fun onStart() {
        super.onStart()
        val intentFilter = IntentFilter()
        intentFilter.addAction(
            MusicService.PLAY_STATE_CHANGED.replace(
                MusicService.MUSIC_PLAYER_PACKAGE_NAME, MusicService.MUSIC_PACKAGE_NAME
            )
        )
        intentFilter.addAction(Utils.ACTION_FINISH_DOWNLOAD)
        intentFilter.addAction(Utils.ACTION_FINISH_DELETE)
        val ctx = context ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ctx.registerReceiver(
                broadcastChange, intentFilter, Context.RECEIVER_EXPORTED
            )
        } else {
            ContextCompat.registerReceiver(
                ctx,
                broadcastChange,
                intentFilter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }

    }

    override fun onStop() {
        super.onStop()
        if (context == null) {
            return
        } else {
            requireContext().unregisterReceiver(broadcastChange)
        }
    }

    companion object {
        @JvmStatic
        fun newInstance() = SongFragment().apply { }

        fun moveToPlayer(context: Context) {
            if(RemoteConfig.INTER_HOME_070625 != "0") {
                AdsManager.loadAndShowInterSP2(context, AdsManager.INTER_HOME, "INTER_HOME", object : AdsManager.AdListenerWithNative{
                    override fun onAdClosedOrFailed() {
                        context.startActivity(Intent(context, PlayerActivity::class.java))
                    }

                    override fun onAdClosedOrFailedWithNative() {
                        context.startActivity(Intent(context, PlayerActivity::class.java))
                    }

                })
            } else {
                context.startActivity(Intent(context, PlayerActivity::class.java))
            }
        }
    }

    // Define the callback interface
    interface OnButtonClickListener {
        fun onButtonClicked()
        fun onDeleteClicked(list: List<Audio>)
    }

    interface OnMoveScreenListener {
        fun onMoveScreenClicked()
    }
}