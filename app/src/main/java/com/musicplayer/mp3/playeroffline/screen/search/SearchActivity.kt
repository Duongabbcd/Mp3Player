package com.musicplayer.mp3.playeroffline.screen.search

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.admob.max.dktlibrary.AppOpenManager
import com.example.service.model.Playlist
import com.example.service.service.MusicService
import com.example.service.utils.PermissionUtils
import com.example.service.utils.Utils
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivitySearchBinding
import com.musicplayer.mp3.playeroffline.screen.album.AlbumActivity
import com.musicplayer.mp3.playeroffline.screen.artist.ArtistActivity
import com.musicplayer.mp3.playeroffline.screen.detail.DetailPlaylistActivity
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity.Companion.count
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity.Companion.displayMode
import com.musicplayer.mp3.playeroffline.screen.home.adapter.AlbumAdapter
import com.musicplayer.mp3.playeroffline.screen.home.adapter.ArtistAdapter
import com.musicplayer.mp3.playeroffline.screen.home.adapter.FolderAdapter
import com.musicplayer.mp3.playeroffline.screen.home.adapter.PlaylistAdapter
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter
import com.musicplayer.mp3.playeroffline.screen.player.PlayerActivity
import com.musicplayer.mp3.playeroffline.screen.playlist.bottomsheet.PlaylistBottomSheet
import com.musicplayer.mp3.playeroffline.utils.Common
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.utils.Utils.hideKeyBoard
import com.musicplayer.mp3.playeroffline.utils.Utils.showKeyboard
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * SearchActivity handles search functionality across different content types (songs, playlists, folders, albums, artists).
 * 
 * Keyboard Handling Solution:
 * - When the keyboard is shown and a bottom sheet dialog is opened, the keyboard closes but the bottom sheet
 *   may appear to "float" because it tries to display in the space previously occupied by the keyboard.
 * - This issue is resolved by:
 *   1. Using the hideKeyboardAndShowBottomSheet utility function in adapters that show bottom sheets
 *   2. Modifying BaseBottomSheetDialog to handle keyboard visibility changes properly
 *   3. Adding a delay between hiding the keyboard and showing the bottom sheet
 */
@AndroidEntryPoint
class SearchActivity : BaseActivity<ActivitySearchBinding>(ActivitySearchBinding::inflate) {
    private val mainViewModel: MainViewModel by viewModels()

    private fun moveToPlayerSong() {
        if (RemoteConfig.INTER_HOME_070625 != "0") {
            AdsManager.loadAndShowInterSP2(
                this@SearchActivity,
                AdsManager.INTER_HOME,
                "INTER_HOME",
                object : AdsManager.AdListenerWithNative {
                    override fun onAdClosedOrFailed() {
                        startActivity(Intent(this@SearchActivity, PlayerActivity::class.java))
                        overridePendingTransition(R.anim.enter_from_bot, R.anim.fade_out)
                    }

                    override fun onAdClosedOrFailedWithNative() {
                        startActivity(Intent(this@SearchActivity, PlayerActivity::class.java))
                        overridePendingTransition(R.anim.enter_from_bot, R.anim.fade_out)
                    }

                })
        } else {
            startActivity(Intent(this@SearchActivity, PlayerActivity::class.java))
            overridePendingTransition(R.anim.enter_from_bot, R.anim.fade_out)
        }

    }

    private val broadcastChange = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            println("broadcastChange: $action")
            if (action == Utils.ACTION_FINISH_DOWNLOAD) {
                CoroutineScope(Dispatchers.Main).launch {

                    mainViewModel.getAllSongs()

                }
            }
            if (action == Utils.ACTION_FINISH_DELETE) {
                CoroutineScope(Dispatchers.Main).launch {
                    mainViewModel.getAllSelectedAudios(listOf())
                    mainViewModel.getAllSongs()
                }
            }
            if (action == MusicService.PLAY_STATE_CHANGED.replace(
                    MusicService.MUSIC_PLAYER_PACKAGE_NAME, MusicService.MUSIC_PACKAGE_NAME
                )
            ) {
                mainViewModel.getCurrentSong()
            }
        }
    }

    private val songAdapter: SongAdapter by lazy {
        SongAdapter (onSelectListener = {}, onPlayerActivity = { //do nothing
            MainActivity.moveToPlayerActivity(this@SearchActivity)
        }) {
            AppOpenManager.getInstance().disableAppResumeWithActivity(SearchActivity::class.java)
        }
    }

    private val playlistAdapter: PlaylistAdapter by lazy {
        PlaylistAdapter(onCreateNewPlaylist = {
            val dialogName = PlaylistBottomSheet(this)
            dialogName.setOnReloadData {
                mainViewModel.getAllPlaylists()
            }
            dialogName.show()
        }) { playlist ->

            if (RemoteConfig.INTER_HOME_070625 != "0") {
                AdsManager.loadAndShowInterSP2(
                    this,
                    AdsManager.INTER_HOME,
                    "INTER_HOME",
                    object : AdsManager.AdListenerWithNative {
                        override fun onAdClosedOrFailed() {
                            openPlaylistDetail(this@SearchActivity, playlist)
                        }

                        override fun onAdClosedOrFailedWithNative() {
                            openPlaylistDetail(this@SearchActivity, playlist)
                        }

                    })
            } else {
                openPlaylistDetail(this, playlist)
            }

        }
    }

    private fun openPlaylistDetail(context: Context, playlist: Playlist) {
        val intent = Intent(context, DetailPlaylistActivity::class.java)
        DetailPlaylistActivity.idPlaylist = playlist.id ?: -1
        context.startActivity(intent)
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
    }

    private val folderAdapter: FolderAdapter by lazy {
        FolderAdapter(onClickListener = {}) { //do nothing

        }
    }

    private val artistAdapter: ArtistAdapter by lazy {
        ArtistAdapter { artist ->
            val intent = Intent(this, ArtistActivity::class.java)
            ArtistActivity.artist = artist
            startActivity(intent)
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        }
    }

    private val albumAdapter: AlbumAdapter by lazy {
        AlbumAdapter { album ->
            val intent = Intent(this, AlbumActivity::class.java)
            AlbumActivity.album = album
            startActivity(intent)
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        }
    }
    private var ignoreTextChange = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.apply {
            if (MainActivity.selectedTab == 2) {
                allFolders.layoutManager = GridLayoutManager(this@SearchActivity, 2)
            } else {
                allData.layoutManager = LinearLayoutManager(this@SearchActivity)
            }

            backBtn.setOnClickListener {
                finish()
            }
            if (MainActivity.selectedTab == 2) {
                allFolders.visible()
                allData.gone()
            } else {
                allFolders.gone()
                allData.visible()
            }

            when (MainActivity.selectedTab) {
                0 -> binding.searchText.hint = resources.getString(R.string.search_song_name)
                1 -> binding.searchText.hint = resources.getString(R.string.search_playlist_name)
                2 -> binding.searchText.hint = resources.getString(R.string.search_folder_name)
                3 -> binding.searchText.hint = resources.getString(R.string.search_album_name)
                4 -> binding.searchText.hint = resources.getString(R.string.search_artist_name)
            }
            println("selectedTab: ${MainActivity.selectedTab}")

            mainViewModel.hideKeyboard.observe(this@SearchActivity) { result ->
                if (result) {
                    this@SearchActivity.hideKeyBoard(binding.searchText)
                } else {
                    this@SearchActivity.showKeyboard(binding.searchText)
                }
            }

            searchText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int,
                ) {
                    // Before text is changed
                }

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    // Text is changing
                }

                override fun afterTextChanged(s: Editable?) {
                    // After text has changed
                    if (ignoreTextChange) return
                    val input = s.toString()
                    mainViewModel.searchText(input, displayMode)
                }
            })

            // LiveData observer
            mainViewModel.searchInput.observe(this@SearchActivity) { input ->
                println("ignoreTextChange: $input")
                if (binding.searchText.text.toString() != input) {
                    ignoreTextChange = true
                    binding.searchText.setText(input)
                    binding.searchText.setSelection(input.length)
                    ignoreTextChange = false
                }

                when (MainActivity.selectedTab) {
                    0 -> songAdapter.getSearchInput(input)
                    1 -> playlistAdapter.getSearchInput(input)
                    2 -> folderAdapter.getSearchInput(input)
                    3 -> albumAdapter.getSearchInput(input)
                    4 -> artistAdapter.getSearchInput(input)
                    else -> songAdapter.getSearchInput(input)

                }

            }

            allData.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE) {
                        mainViewModel.checkKeyboard(true)
                    }
                }
            })

            searchText.requestFocus()
            searchText.postDelayed({
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(searchText, InputMethodManager.SHOW_IMPLICIT)
            }, 200)

            searchText.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    val query = searchText.text.toString()
                    mainViewModel.searchText(query, displayMode)
                    mainViewModel.checkKeyboard(false)
                    // Do something with the search query
                    // For example: performSearch(query)
                    true // consume the action
                } else {
                    false
                }
            }


        }
    }

    override fun onResume() {
        super.onResume()
        binding.apply {
            if (!PermissionUtils.havePermission(this@SearchActivity)) {
                noPermission.visible()
                permissionBtn.setOnClickListener {
                    AppOpenManager.getInstance()
                        .disableAppResumeWithActivity(MainActivity::class.java)
                    if (count == 2) {
                        Common.showDialogGoToSetting(this@SearchActivity) { result ->
                            if (result) {
                                val intent =
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                intent.data =
                                    Uri.fromParts("package", this@SearchActivity.packageName, null)
                                startActivityForResult(intent, 1)
                            }
                        }
                    } else {
                        PermissionUtils.requestPermissions(this@SearchActivity)
                    }

                }
            } else {
                noPermission.gone()
                when (MainActivity.selectedTab) {
                    0 -> {
                        mainViewModel.getAllSongs()
                        allData.adapter = songAdapter
                        mainViewModel.allSongs.observe(this@SearchActivity) { items ->
                            println("MainActivity.selectedTab 0 : $items")
                            if (items.isEmpty()) {
                                binding.emptyLayout.visible()
                                binding.allData.gone().apply {
                                    binding.emptyTitle.text = resources.getString(R.string.no_song)
                                }
                            } else {
                                binding.emptyLayout.gone()
                                binding.allData.visible()
                                songAdapter.updateData(items)
                            }

                        }
                    }

                    1 -> {
                        mainViewModel.getAllPlaylists()
                        allData.adapter = playlistAdapter

                        mainViewModel.allPlaylists.observe(this@SearchActivity) { items ->
                            println("MainActivity.selectedTab 1 : $items")
                            if (items.isEmpty()) {
                                binding.emptyLayout.visible()
                                binding.allData.gone().apply {
                                    binding.emptyTitle.text =
                                        resources.getString(R.string.no_playlist)
                                }
                            } else {
                                binding.emptyLayout.gone()
                                binding.allData.visible()
                                playlistAdapter.updateData(items)
                            }

                        }
                    }

                    2 -> {
                        mainViewModel.getAllFolder()
                        allFolders.adapter = folderAdapter
                        mainViewModel.allFolder.observe(this@SearchActivity) { items ->
                            println("MainActivity.selectedTab 2 : $items")
                            if (items.isEmpty()) {
                                binding.emptyLayout.visible()
                                binding.allFolders.gone().apply {
                                    binding.emptyTitle.text =
                                        resources.getString(R.string.no_folder)
                                }
                            } else {
                                binding.emptyLayout.gone()
                                binding.allFolders.visible().apply {
                                    folderAdapter.updateData(items)
                                }

                            }

                        }
                    }

                    3 -> {
                        mainViewModel.getAllAlbums()
                        allData.adapter = albumAdapter

                        mainViewModel.allAlbums.observe(this@SearchActivity) { items ->
                            albumAdapter.updateData(items)
                            println("MainActivity.selectedTab 3: $items")
                            if (items.isEmpty()) {
                                binding.emptyLayout.visible()
                                binding.allData.gone().apply {
                                    binding.emptyTitle.text = resources.getString(R.string.no_album)
                                }
                            } else {
                                binding.emptyLayout.gone()
                                binding.allData.visible()
                                albumAdapter.updateData(items)
                            }
                        }
                    }

                    4 -> {
                        mainViewModel.getAllArtists()
                        allData.adapter = artistAdapter

                        mainViewModel.allArtists.observe(this@SearchActivity) { items ->
                            println("MainActivity.selectedTab 4:$items")
                            if (items.isEmpty()) {
                                binding.emptyLayout.visible()
                                binding.allData.gone().apply {
                                    binding.emptyTitle.text =
                                        resources.getString(R.string.no_artist)
                                }
                            } else {
                                binding.emptyLayout.gone()
                                binding.allData.visible()
                                artistAdapter.updateData(items)
                            }
                        }
                    }

                    else -> {
                        mainViewModel.getAllSongs()
                        binding.searchText.hint = resources.getString(R.string.search_song_name)
                        allData.adapter = songAdapter
                        mainViewModel.allSongs.observe(this@SearchActivity) { items ->
                            println("MainActivity.selectedTab: : $items")
                            if (items.isEmpty()) {
                                binding.emptyLayout.visible()
                                binding.allData.gone().apply {
                                    binding.emptyTitle.text = resources.getString(R.string.no_song)
                                }
                            } else {
                                binding.emptyLayout.gone()
                                binding.allData.visible()
                                songAdapter.updateData(items)
                            }

                        }
                    }
                }
            }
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(
                broadcastChange, intentFilter, Context.RECEIVER_EXPORTED
            )
        } else {
            ContextCompat.registerReceiver(
                this,
                broadcastChange,
                intentFilter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(broadcastChange)

    }

    override fun onBackPressed() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        })
    }
}