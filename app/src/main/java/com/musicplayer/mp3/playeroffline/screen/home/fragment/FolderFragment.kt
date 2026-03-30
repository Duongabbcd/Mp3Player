package com.musicplayer.mp3.playeroffline.screen.home.fragment

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.musicplayer.mp3.playeroffline.BaseFragment
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.databinding.FragmentFolderBinding
import com.musicplayer.mp3.playeroffline.screen.detail.bottomsheet.DeleteSongBottomSheet
import com.musicplayer.mp3.playeroffline.screen.home.adapter.FolderAdapter
import com.musicplayer.mp3.playeroffline.screen.player.bottomsheet.AddPlaylistBottomSheet
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import com.example.service.model.Audio
import com.example.service.model.Folder
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.MusicService
import com.example.service.utils.Utils
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.screen.folder.FolderDetailActivity
import com.musicplayer.mp3.playeroffline.screen.home.OnDisplayAdsListener
import com.musicplayer.mp3.playeroffline.screen.home.adapter.PlaylistAdapter.Companion.VIEW_TYPE_HEADER
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter
import com.musicplayer.mp3.playeroffline.screen.home.fragment.SongFragment.OnMoveScreenListener
import com.musicplayer.mp3.playeroffline.screen.search.SearchActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.ArrayList

@AndroidEntryPoint
class FolderFragment : BaseFragment<FragmentFolderBinding>(FragmentFolderBinding::inflate) {
    private val folderAdapter: FolderAdapter by lazy {
        FolderAdapter(  listener = object : SongAdapter.OnPlaylistClickListener {
            override fun onShowAds(frameLayout: FrameLayout) {
                openCustomAds?.onDisplayCustomAdsListener(frameLayout)
            }
        } ,{ item -> viewModel.getSelectedFolders(item) }) { item ->
            callback2?.onOpenFolderClicked(item)
        }
    }


    private val viewModel: MainViewModel by activityViewModels()
    private var callback: OnSelectFolderListener? = null
    private var callback2: OnOpenFolderListener? = null
    private var callback3: OnMoveScreenListener? = null
    private var openCustomAds: OnDisplayAdsListener? = null
    private val broadcastChange = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            println("broadcastChange: $action")
            if (action == Utils.ACTION_FINISH_DOWNLOAD) {
                CoroutineScope(Dispatchers.Main).launch {
                    if (isActive && isAdded) {
                        viewModel.getAllFolder()
                    }
                }
            }
            if (action == Utils.ACTION_FINISH_DELETE) {
                CoroutineScope(Dispatchers.Main).launch {
                    if (isActive && isAdded) {
                        viewModel.getAllSelectedFolders(listOf())
                        viewModel.getAllFolder()
                    }
                }
            }
            if (action == MusicService.PLAY_STATE_CHANGED.replace(
                    MusicService.MUSIC_PLAYER_PACKAGE_NAME, MusicService.MUSIC_PACKAGE_NAME
                )
            ) {
                viewModel.getCurrentSong()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.getAllFolder()
    }


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        viewModel.getAllSelectedFolders(listOf())
        binding.apply {
            allFolders.adapter = folderAdapter
            withSafeContext { ctx ->
                val gridLayoutManager = GridLayoutManager(ctx, 2)
                gridLayoutManager.spanSizeLookup = object: GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int): Int {
                        // Make header span both columns
                        return if (folderAdapter.getItemViewType(position) == VIEW_TYPE_HEADER) 2 else 1
                    }

                }
                allFolders.layoutManager = gridLayoutManager
            }


            viewModel.allFolder.observe(viewLifecycleOwner) { items ->
                emptyLayout.gone()
                allFolders.visible()
                val size = items.size
                binding.folderSize.text = "($size) "
                if (items.isEmpty()) {
                    emptyLayout.visible()
                    selectButton.gone()
                    allFolders.gone()
                    return@observe
                }
                val list = mutableListOf(Folder.FOLDER_EMPTY)
                list.addAll(items)
                folderAdapter.updateData(list)
            }

            viewModel.searchInput.observe(viewLifecycleOwner) { input ->
                folderAdapter.getSearchInput(input)
            }

            // For RecyclerView scroll
            allFolders.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE) {
                        viewModel.checkKeyboard(true)
                    }
                }
            })

            searchText.setOnClickListener {
                withSafeContext { ctx ->
                    startActivity(Intent(ctx, SearchActivity::class.java))
                }
            }

            viewModel.displayAllFunctions.observe(viewLifecycleOwner) {
                binding.allFunctions.isVisible = it
            }

            viewModel.isLoading.observe(viewLifecycleOwner) { input ->
                if (input) {
                    progressBar.visible()
                } else {
                    progressBar.gone()
                }
            }

            selectButton.setOnClickListener {
                callback?.onSelectFolder()
                viewModel.checkSelection(true)
            }

            viewModel.isShowSelection.observe(viewLifecycleOwner) { input ->
                println("displaySelection 1: $input")
                folderAdapter.displaySelection(input)
                if (input) {
                    searchBar.visible()
                    fixedFunctionLayout.visible()
                    folderSize.gone()
                    folderCount.gone()
                    selectButton.gone()
                } else {
                    searchBar.gone()
                    fixedFunctionLayout.gone()
                    folderSize.visible()
                    folderCount.visible()
                    selectButton.visible()
                }
            }

            searchBar.setOnClickListener {
                withSafeContext { ctx -> startActivity(Intent(ctx, SearchActivity::class.java)) }
            }

            viewModel.allSelectedFolder.observe(viewLifecycleOwner) { items ->
                folderAdapter.displayAllSelected(items)
                val allTracks = items.toAudioList()
                if (items.size == 0) {
                    deleteTitle.setTextColor(resources.getColor(R.color.gray))
                    addPlaylistTitle.setTextColor(resources.getColor(R.color.gray))
                    playTitle.setTextColor(resources.getColor(R.color.gray))
                    deleteIcon.setImageResource(R.drawable.icon_gray_delete)
                    addPlaylistIcon.setImageResource(R.drawable.icon_gray_playlist)
                    playIcon.setImageResource(R.drawable.icon_gray_mini_play)

                    deleteButton.isEnabled = false
                    addPlaylist.isEnabled = false
                    playButton.isEnabled = false
                } else {
                    deleteTitle.setTextColor(resources.getColor(R.color.white))
                    addPlaylistTitle.setTextColor(resources.getColor(R.color.white))
                    playTitle.setTextColor(resources.getColor(R.color.white))
                    deleteIcon.setImageResource(R.drawable.icon_white_delete)
                    addPlaylistIcon.setImageResource(R.drawable.icon_white_playlist)
                    playIcon.setImageResource(R.drawable.icon_mini_play)

                    deleteButton.isEnabled = true
                    addPlaylist.isEnabled = true
                    playButton.isEnabled = true

                    playButton.setOnClickListener {
                        allTracks.onEach {
                            println("allTracks: $it")
                        }
                        MusicPlayerRemote.openQueue(ArrayList(allTracks), 0, false)
                        viewModel.getCurrentSong(allTracks[0])
                        callback3?.onMoveScreenClicked()
                    }


                    addPlaylist.setOnClickListener {
                        withSafeContext { ctx ->
                            val dialog = AddPlaylistBottomSheet(ctx)
                            dialog.setData(listAudio = allTracks)
                            dialog.show()
                        }
                    }

                    deleteButton.setOnClickListener {
                        withSafeContext { ctx ->
                            val dialog = DeleteSongBottomSheet(ctx)
                            dialog.deleteFolders(items) { result ->
                                if (result) {
                                    callback?.onDeleteFolderClicked(allTracks)
                                }
                            }
                            dialog.show()
                        }
                    }
                }
            }

            viewModel.isShowSearch.observe(viewLifecycleOwner) { result ->
                if (result) {
                    allFunctions.gone()
                } else {
                    allFunctions.visible()
                }
            }
        }
    }

    fun List<Folder>.toAudioList(): List<Audio> {
        return this.flatMap { it.tracks }
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is OnSelectFolderListener && context is OnOpenFolderListener && context is OnDisplayAdsListener && context is OnMoveScreenListener) {
            callback = context
            callback2 = context
            callback3 = context
            openCustomAds = context
        } else {
            throw ClassCastException("$context must implement OnButtonClickListener")
        }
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
        fun newInstance() = FolderFragment().apply { }

        fun moveToFolderDetail(context: Context, folder: Folder) {
            FolderDetailActivity.folder = folder
            if (RemoteConfig.INTER_HOME_070625 != "0") {
                AdsManager.loadAndShowInterSP2(
                    context,
                    AdsManager.INTER_HOME,
                    "INTER_HOME",
                    object : AdsManager.AdListenerWithNative {
                        override fun onAdClosedOrFailed() {
                            context.startActivity(
                                Intent(
                                    context,
                                    FolderDetailActivity::class.java
                                )
                            )
                        }

                        override fun onAdClosedOrFailedWithNative() {
                            context.startActivity(
                              Intent(
                                    context,
                                    FolderDetailActivity::class.java
                                )
                            )
                        }

                    })
            } else {
                context.startActivity(
                   Intent(
                        context,
                        FolderDetailActivity::class.java
                    )
                )
            }
        }
    }



    // Define the callback interface
    interface OnSelectFolderListener {
        fun onSelectFolder()
        fun onDeleteFolderClicked(list: List<Audio>)
    }

    interface OnOpenFolderListener {
        fun onOpenFolderClicked(item: Folder)
    }
}