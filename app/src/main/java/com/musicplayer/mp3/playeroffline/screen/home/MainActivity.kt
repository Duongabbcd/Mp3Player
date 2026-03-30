package com.musicplayer.mp3.playeroffline.screen.home

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.result.IntentSenderRequest
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.admob.max.dktlibrary.AppOpenManager
import com.example.service.model.Album
import com.example.service.model.Artist
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivityMainBinding
import com.musicplayer.mp3.playeroffline.screen.home.fragment.AlbumFragment
import com.musicplayer.mp3.playeroffline.screen.home.fragment.ArtistFragment
import com.musicplayer.mp3.playeroffline.screen.home.fragment.FolderFragment
import com.musicplayer.mp3.playeroffline.screen.home.fragment.PlaylistFragment
import com.musicplayer.mp3.playeroffline.screen.home.fragment.SongFragment
import com.musicplayer.mp3.playeroffline.screen.setting.SettingActivity
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.utils.Utils.hideKeyBoard
import com.musicplayer.mp3.playeroffline.utils.Utils.showKeyboard
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import com.example.service.model.Audio
import com.example.service.model.Folder
import com.example.service.model.Playlist
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.MusicService
import com.example.service.utils.DisplayMode
import com.example.service.utils.MusicUtil
import com.example.service.utils.PermissionUtils
import com.example.service.utils.PlaylistUtils
import com.example.service.utils.Utils
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.screen.search.SearchActivity
import com.musicplayer.mp3.playeroffline.utils.Common
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : BaseActivity<ActivityMainBinding>(ActivityMainBinding::inflate),
    SongFragment.OnButtonClickListener, FolderFragment.OnSelectFolderListener,
    SongFragment.OnMoveScreenListener, FolderFragment.OnOpenFolderListener,
    ArtistFragment.OpenArtistListener, AlbumFragment.OpenAlbumListener,
    PlaylistFragment.OpenPlaylistDetailListener,
    OnDisplayAdsListener {
    private val mainViewModel: MainViewModel by viewModels()

    private val musicPlayerRemote = MusicPlayerRemote
    private var serviceToken: MusicPlayerRemote.ServiceToken? = null

    private val broadcastChange = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            println("broadcastChange: $action")
            if (action == Utils.ACTION_FINISH_DELETE) {
                mainViewModel.getAllSelectedAudios(listOf())
                mainViewModel.getAllSongs()
                sendBroadcast(Intent(MusicService.META_CHANGED))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initServicePlay().also {
            CoroutineScope(Dispatchers.IO).launch {
                val result = PlaylistUtils.getInstance(this@MainActivity)?.getPlaylistByName("Last added") ?: 0
                if(result <= 0) {
                    PlaylistUtils.getInstance(this@MainActivity)?.newPlaylist("Last added", listOf(), this@MainActivity)
                    }
            }
            mainViewModel.getAllSongs()
            mainViewModel.getAllPlaylists()

        }

        binding.apply {
            setting.setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingActivity::class.java))
            }

            search.setOnClickListener {
                startActivity(Intent(this@MainActivity, SearchActivity::class.java))
                overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
            }


            song.setOnClickListener {
                displayMode = DisplayMode.AUDIO
                updateDisplayMode()
                selectedTab = 0
                displayScreen()
            }

            playlist.setOnClickListener {
                displayMode = DisplayMode.PLAYLIST
                updateDisplayMode()
                selectedTab = 1
                displayScreen()
            }

            folder.setOnClickListener {
                displayMode = DisplayMode.FOLDER
                updateDisplayMode()
                selectedTab = 2
                displayScreen()
            }

            albums.setOnClickListener {
                displayMode = DisplayMode.ALBUM
                updateDisplayMode()
                selectedTab = 3
                displayScreen()
            }

            artists.setOnClickListener {
                displayMode = DisplayMode.ARTIST
                updateDisplayMode()
                selectedTab = 4
                displayScreen()
            }


        }
    }

    private fun displayScreen() {
        println("displayScreen: $selectedTab")
        when (selectedTab) {
            0 -> {
                openFragment(SongFragment.newInstance())
            }

            1 -> {
                openFragment(PlaylistFragment.newInstance())

            }

            2 -> {
                openFragment(FolderFragment.newInstance())
            }

            3 -> {
                openFragment(AlbumFragment.newInstance())
            }

            4 -> {
                openFragment(ArtistFragment.newInstance())
            }

            else -> {

                openFragment(SongFragment.newInstance())
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppOpenManager.getInstance().enableAppResumeWithActivity(MainActivity::class.java)
        displayScreen()
        updateDisplayMode()
        displayAds()
        binding.apply {
            if (!PermissionUtils.havePermission(this@MainActivity)) {
                mainViewModel.displayFunctions(false)
                noPermission.visible()
                frameLayout.gone()
                permissionBtn.setOnClickListener {
                    AppOpenManager.getInstance()
                        .disableAppResumeWithActivity(MainActivity::class.java)
                    if (count >= 2) {
                        Common.showDialogGoToSetting(this@MainActivity) { result ->
                            if (result) {
                                val intent =
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                intent.data =
                                    Uri.fromParts("package", this@MainActivity.packageName, null)
                                startActivityForResult(intent, 1)
                            }
                        }
                    } else {
                        PermissionUtils.requestPermissions(this@MainActivity)
                        count++
                    }

                }
            } else {
                mainViewModel.displayFunctions(true)
                noPermission.gone()
                frameLayout.visible()
            }

            backBtn.setOnClickListener {
                mainViewModel.checkSearching(false)
            }

            selectBackBtn.setOnClickListener {
                mainViewModel.checkSelection(false)
                mainViewModel.getAllSelectedAudios(listOf())
                mainViewModel.getAllSelectedFolders(listOf())
                mainViewModel.searchText("", displayMode)
            }

            mainViewModel.isShowSearch.observe(this@MainActivity) { result ->
                if (result) {
                    selectBar.gone()
                    topBar.gone()
                    topController.gone()
                    mainViewModel.checkKeyboard(false)
                } else {
                    mainViewModel.searchText("", displayMode)
                    topBar.visible()
                    topController.visible()
                    mainViewModel.checkKeyboard(true)
                }
            }

            mainViewModel.hideKeyboard.observe(this@MainActivity) { result ->
                if (result) {
                    this@MainActivity.hideKeyBoard(binding.searchText)
                } else {
                    this@MainActivity.showKeyboard(binding.searchText)
                }
            }

            mainViewModel.isShowSelection.observe(this@MainActivity) { result ->
                if (result) {
                    selectBar.visible()
                    topBar.gone()
                    topController.gone()
                    setupSelectionClickListeners()
                } else {
                    selectBar.gone()
                    topBar.visible()
                    topController.visible()
                }
            }

            mainViewModel.allSelectedAudio.observe(this@MainActivity) { items ->
                binding.allSelected.text =
                    items.size.toString().plus(" ${resources.getString(R.string.selected)}")
                if (items.size == mainViewModel.originSongs.size && items.size > 0) {
                    binding.selectAllBtn.setImageResource(R.drawable.checkbox_sorting_select)
                } else {
                    binding.selectAllBtn.setImageResource(R.drawable.checkbox_un_select)
                }
            }

            mainViewModel.allSelectedFolder.observe(this@MainActivity) { items ->
                println("allSelectedFolder: ${items.size}")
                binding.allFolderSelected.text =
                    items.size.toString().plus(" ${resources.getString(R.string.selected)}")
                if (items.size == mainViewModel.originFolders.size && items.size > 0) {
                    binding.selectFolderTitle.text =
                        items.size.toString().plus(" ${resources.getString(R.string.unselect_all)}")
                    binding.selectAllFolderBtn.setImageResource(R.drawable.checkbox_sorting_select)
                } else {
                    binding.selectFolderTitle.text =
                        items.size.toString().plus(" ${resources.getString(R.string.selected)}")
                    binding.selectAllFolderBtn.setImageResource(R.drawable.checkbox_un_select)
                }
            }

            searchText.setOnClickListener {
                startActivity(Intent(this@MainActivity, SearchActivity::class.java))
            }

        }
    }

    private fun displayAds() {
        if (RemoteConfig.REMOTE_ADS_HOME_070625 != "0") {
            when (RemoteConfig.REMOTE_ADS_HOME_070625) {
                "1" -> AdsManager.showAdBanner(
                    this@MainActivity,
                    AdsManager.BANNER_HOME,
                    binding.frBanner,
                    binding.view
                ) {}

                "2" -> AdsManager.showAdBannerCollapsible(
                    this@MainActivity,
                    AdsManager.BANNER_COLLAP_HOME,
                    binding.frBanner,
                    binding.view
                )

                "3" -> AdsManager.loadAndShowNativeCollapsible(
                    this@MainActivity,
                    AdsManager.NATIVE_COLLAP_HOME,
                    binding.frBanner
                ) {}
            }
        }
    }

    private fun updateDisplayMode() {
        binding.apply {
            when (displayMode) {
                DisplayMode.AUDIO -> {
                    setBackgroundResource(song, listOf(albums, artists, folder, playlist))
                    setTextColor(song, listOf(albums, artists, folder, playlist))
                }

                DisplayMode.ALBUM -> {
                    setBackgroundResource(albums, listOf(song, artists, folder, playlist))
                    setTextColor(albums, listOf(song, artists, folder, playlist))

                }

                DisplayMode.ARTIST -> {
                    setBackgroundResource(artists, listOf(albums, song, folder, playlist))
                    setTextColor(artists, listOf(albums, song, folder, playlist))
                }

                DisplayMode.PLAYLIST -> {
                    setBackgroundResource(playlist, listOf(albums, artists, song, folder))
                    setTextColor(playlist, listOf(albums, artists, song, folder))
                }

                DisplayMode.FOLDER -> {
                    setBackgroundResource(folder, listOf(albums, artists, playlist, song))
                    setTextColor(folder, listOf(albums, artists, playlist, song))
                }

                else -> {
                    setBackgroundResource(song, listOf(albums, artists, folder, playlist))
                    setTextColor(song, listOf(albums, artists, folder, playlist))
                }
            }
        }
    }

    private fun setBackgroundResource(selected: TextView, unselected: List<TextView>) {
        selected.setBackgroundResource(R.drawable.background_selected_100dp)
        unselected.onEach {
            it.setBackgroundResource(R.drawable.background_unselected_100dp)
        }
    }

    private fun setTextColor(selected: TextView, unselected: List<TextView>) {
        selected.setTextColor(resources.getColor(R.color.white))
        unselected.onEach {
            it.setTextColor(resources.getColor(R.color.top_selected))
        }
    }

    private fun initServicePlay() {
        serviceToken = musicPlayerRemote.bindToService(this, object : ServiceConnection {
            override fun onServiceConnected(p0: ComponentName?, p1: IBinder?) {
            }

            override fun onServiceDisconnected(p0: ComponentName?) {
            }

        })
    }

    override fun onBackPressed() {
        super.onBackPressed()
        moveTaskToBack(true)
    }

    override fun onDestroy() {
        selectedTab = 0
        displayMode = DisplayMode.AUDIO
        mainViewModel.checkSelection(false)
        try {
            musicPlayerRemote.clearQueue()
            musicPlayerRemote.unbindFromService(serviceToken)
        } catch (e: Exception) {
            Log.e("unbindFromService", "$e")
        }

        try {
            val intent = Intent(this, MusicService::class.java)
            stopService(intent)
        } catch (e: Exception) {
            Log.e("stopService", "$e")
        }
        super.onDestroy()

    }

    override fun onStart() {
        super.onStart()
        if (isChangeTheme) {
            recreate()
        }
        val intentFilter = IntentFilter()
        intentFilter.addAction(
            MusicService.PLAY_STATE_CHANGED.replace(
                MusicService.MUSIC_PLAYER_PACKAGE_NAME, MusicService.MUSIC_PACKAGE_NAME
            )
        )
        intentFilter.addAction(Utils.ACTION_FINISH_DOWNLOAD)
        intentFilter.addAction(MusicService.META_CHANGED)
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


    companion object {
        var selectedTab = 0
        var isChangeTheme = false
        var count = 0
        var displayMode = DisplayMode.AUDIO

        fun moveToPlayerActivity(context: Context, isMoveToPlayer: Boolean = false) {
            if (RemoteConfig.INTER_HOME_070625 != "0" && isMoveToPlayer) {
                AdsManager.loadAndShowInterSP2(
                    context,
                    AdsManager.INTER_HOME,
                    "INTER_HOME",
                    object : AdsManager.AdListenerWithNative {
                        override fun onAdClosedOrFailed() {
                            context.startActivity(
                                Intent(
                                    context,
                                    com.musicplayer.mp3.playeroffline.screen.player.PlayerActivity::class.java
                                ).apply {
                                    if (displayMode in listOf(
                                            DisplayMode.ALBUM,
                                            DisplayMode.ARTIST,
                                            DisplayMode.FOLDER,
                                            DisplayMode.PLAYLIST

                                        )
                                    ) {
                                        putExtra("isHome", true)
                                    }
                                }
                            )
                        }

                        override fun onAdClosedOrFailedWithNative() {
                            context.startActivity(
                                Intent(
                                    context,
                                    com.musicplayer.mp3.playeroffline.screen.player.PlayerActivity::class.java
                                ).apply {
                                    if (displayMode in listOf(
                                            DisplayMode.ALBUM,
                                            DisplayMode.ARTIST ,
                                            DisplayMode.FOLDER,
                                            DisplayMode.PLAYLIST
                                        )
                                    ) {
                                        putExtra("isHome", true)
                                    }
                                }
                            )
                        }

                    })
            } else {
                context.startActivity(
                    Intent(
                        context,
                        com.musicplayer.mp3.playeroffline.screen.player.PlayerActivity::class.java
                    ).apply {
                        if (displayMode in listOf(
                                DisplayMode.ALBUM,
                                DisplayMode.ARTIST,
                                DisplayMode.FOLDER,
                                DisplayMode.PLAYLIST
                            )
                        ) {
                            putExtra("isHome", true)
                        }
                    }
                )
            }
        }
    }

    override fun onButtonClicked() {
        binding.searchBar.gone()
        binding.searchText.hint = resources.getString(R.string.search_song_name)
        binding.allFolderSelected.gone()
        binding.selectFolderTitle.gone()
        binding.selectAllFolderBtn.gone()

        binding.allSelected.visible()
        binding.selectAllTitle.visible()
        binding.selectAllBtn.visible()

        // Set up click listeners for audio selection
        setupSelectionClickListeners()
    }


    override fun onDeleteClicked(list: List<Audio>) {
        deleteFileProcessing(list)
    }


    override fun onStop() {
        super.onStop()
        unregisterReceiver(broadcastChange)
    }


    private fun deleteFileProcessing(list: List<Audio>) {
        try {
            val filePaths = list.map { it.mediaObject?.id ?: "" }
            val uris = mutableListOf<Uri>()
            val audioIds = mutableListOf<Int>()
            for (path in filePaths) {
                val id = path.toIntOrNull() ?: return
                audioIds.add(id)
                uris.add(MusicUtil.getSongFileUri(id))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pendingIntent = MediaStore.createDeleteRequest(
                    this.contentResolver, uris
                )
                uris.onEach {
                    println("onDeleteClicked uris: $it")
                }
                deleteResultLauncher.launch(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                )
            } else {
                audioIds.onEach { id ->
                    removeOrRenameFile.deleteAudio(this, id)
                    MusicPlayerRemote.checkAfterDeletePlaying()
                    removeAudioNotExist(this)
                }
                sendBroadcast(Intent(Utils.ACTION_FINISH_DELETE))
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }

    }

    override fun onSelectFolder() {
        binding.searchBar.gone()
        binding.searchText.hint = resources.getString(R.string.search_folder_name)
        binding.allFolderSelected.visible()
        binding.selectFolderTitle.visible()
        binding.selectAllFolderBtn.visible()

        binding.allSelected.gone()
        binding.selectAllTitle.gone()
        binding.selectAllBtn.gone()

        // Set up click listeners for folder selection
        setupSelectionClickListeners()
    }

    override fun onDeleteFolderClicked(list: List<Audio>) {
        deleteFileProcessing(list)
    }

    private fun setupSelectionClickListeners() {
        // Set up click listeners for select all functionality based on current display mode
        when (displayMode) {
            DisplayMode.AUDIO -> {
                if (mainViewModel.originSongs.isNotEmpty()) {
                    binding.selectAllBtn.setOnClickListener {
                        if (mainViewModel.allSelectedAudio.value?.size == mainViewModel.originSongs.size) {
                            mainViewModel.getAllSelectedAudios(listOf())
                        } else {
                            mainViewModel.getAllSelectedAudios(mainViewModel.originSongs)
                        }
                    }
                    binding.selectAllTitle.setOnClickListener {
                        if (mainViewModel.allSelectedAudio.value?.size == mainViewModel.originSongs.size) {
                            mainViewModel.getAllSelectedAudios(listOf())
                        } else {
                            mainViewModel.getAllSelectedAudios(mainViewModel.originSongs)
                        }
                    }
                }
            }

            DisplayMode.FOLDER -> {
                if (mainViewModel.originFolders.isNotEmpty()) {
                    binding.selectAllFolderBtn.setOnClickListener {
                        if (mainViewModel.allSelectedFolder.value?.size == mainViewModel.originFolders.size) {
                            mainViewModel.getAllSelectedFolders(listOf())
                        } else {
                            mainViewModel.getAllSelectedFolders(mainViewModel.originFolders)
                        }
                    }
                    binding.selectFolderTitle.setOnClickListener {
                        if (mainViewModel.allSelectedFolder.value?.size == mainViewModel.originFolders.size) {
                            mainViewModel.getAllSelectedFolders(listOf())
                        } else {
                            mainViewModel.getAllSelectedFolders(mainViewModel.originFolders)
                        }
                    }
                }
            }

            else -> {
                // Handle other display modes if needed
            }
        }
    }

    override fun onMoveScreenClicked() {
        moveToPlayerActivity(this, true)
    }

    override fun onOpenFolderClicked(folder: Folder) {
        FolderFragment.moveToFolderDetail(this, folder = folder)
    }

    override fun onOpenPlaylistDetail(playlist: Playlist) {
        PlaylistFragment.openPlaylist(this, playlist)
    }

    override fun onOpenArtistDetail(artist: Artist) {
        ArtistFragment.openArtist(this, artist)
    }

    override fun onOpenAlbumDetail(album: Album) {
        AlbumFragment.openAlbum(this, album)
    }

    override fun onDisplayCustomAdsListener(frameLayout: FrameLayout) {
        println("onDisplayCustomAdsListener: ${RemoteConfig.NATIVE_CUSTOM_HOME_070625}")
        if (RemoteConfig.NATIVE_CUSTOM_HOME_070625 != "0") {
            frameLayout.visible()
            AdsManager.loadAndShowNative2(
                this@MainActivity,
                frameLayout,
                true,
                AdsManager.NATIVE_CUSTOM_HOME
            ) {}
        }
    }
}

interface OnDisplayAdsListener {
    fun onDisplayCustomAdsListener(frameLayout: FrameLayout)
}
