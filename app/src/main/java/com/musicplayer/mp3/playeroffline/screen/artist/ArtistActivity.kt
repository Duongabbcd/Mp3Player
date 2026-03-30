package com.musicplayer.mp3.playeroffline.screen.artist

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.admob.max.dktlibrary.AppOpenManager
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivityArtistBinding
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.utils.Constant
import com.musicplayer.mp3.playeroffline.utils.Utils.hideKeyBoard
import com.musicplayer.mp3.playeroffline.utils.Utils.showKeyboard
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import com.example.service.model.Artist
import com.example.service.model.Audio
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.MusicService
import com.example.service.service.MusicService.Companion.REPEAT_MODE_NONE
import com.example.service.service.MusicService.Companion.SHUFFLE_MODE_SHUFFLE
import com.example.service.utils.DisplayMode
import com.example.service.utils.MusicUtil
import com.example.service.utils.Utils
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity
import com.musicplayer.mp3.playeroffline.screen.home.fragment.SongFragment
import com.musicplayer.mp3.playeroffline.screen.player.PlayerActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs


@SuppressLint("SetTextI18n")
@AndroidEntryPoint
class ArtistActivity : BaseActivity<ActivityArtistBinding>(ActivityArtistBinding::inflate) {
    private val mainViewModel: MainViewModel by viewModels()
    private val allSongAdapter =
        SongAdapter(displayMode = DisplayMode.ARTIST, onSelectListener = {}, onPlayerActivity = {
            moveToPlayer(this@ArtistActivity)
        })
        {
            com.admob.max.dktlibrary.AppOpenManager.getInstance()
                .disableAppResumeWithActivity(ArtistActivity::class.java)
        }

    private val allSelectSongAdapter = SongAdapter(
        displayMode = DisplayMode.ARTIST,
        onSelectListener = { item -> mainViewModel.getSelectedAudios(item) },
        onPlayerActivity = {
            MainActivity.moveToPlayerActivity(this@ArtistActivity)
        }) {
        AppOpenManager.getInstance().disableAppResumeWithActivity(ArtistActivity::class.java)
    }
    private val listData = mutableListOf<Audio>()
    private var isSelection = false
    private var isSelectAll = false

    private val broadcastChange = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == Utils.ACTION_FINISH_DELETE) {
                CoroutineScope(Dispatchers.Main).launch {
                    mainViewModel.getAllSelectedAudios(listOf())
                    if (isSelectAll) {
                        mainViewModel.removeArtist(artist)
                        MainActivity.selectedTab = 4
                        startActivity(Intent(this@ArtistActivity, MainActivity::class.java))
                    } else {
                        reloadData()
                    }
                }
            }
            if (action == Utils.ACTION_FINISH_DOWNLOAD) {
                reloadData()
            }
        }
    }

    private fun setupPlayingSongController() {
        artistShuffleMode = 0
    }

    private fun checkShuffle() {
        val resource = if (artistShuffleMode == REPEAT_MODE_NONE)
            R.drawable.icon_no_shuffle
        else R.drawable.icon_shuffle
        binding.shuffleIcon.setImageResource(resource).also {
            sendBroadcast(
                Intent(
                    MusicService.PLAY_STATE_CHANGED.replace(
                        MusicService.MUSIC_PLAYER_PACKAGE_NAME, MusicService.MUSIC_PACKAGE_NAME
                    )
                )
            )
        }
    }

    private fun reloadData() {
        try {
            val artistId = artist.nameArtist
            mainViewModel.getAllArtistSong(artistName = artistId)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mainViewModel.getAllSelectedAudios(listOf())
        binding.artistDetailRV.adapter = allSongAdapter
        binding.allSelectSongs.adapter = allSelectSongAdapter

        binding.selectBackBtn.setOnClickListener {
            mainViewModel.checkSelection(false)
            mainViewModel.checkKeyboard(true)
            mainViewModel.getAllSelectedAudios(listOf())
        }

        binding.apply {
            artistFullName.isSelected = true


            mainViewModel.isLoading.observe(this@ArtistActivity) { input ->
                if (input) {
                    progressBar.visible()
                } else {
                    progressBar.gone()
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
                    val input = s.toString()
                    mainViewModel.searchArtistSong(input)
                }
            })

            reloadData()
            searchText.hint = resources.getString(R.string.search_artist_name)
            val firstArtistName = artist.nameArtist[0]
            val artistName = if (!firstArtistName.isLetter() || artist.nameArtist.contains(
                    Constant.UNKNOWN_STRING,
                    true
                )
            ) this@ArtistActivity.resources.getString(R.string.unknown_artist) else artist.nameArtist
            println("On create: ${artist.nameArtist}")

            artistFullName.text = artistName
            // Ensure marquee works
            artistFullName.isSelected = true
            artistFullName.isFocusable = true
            artistFullName.isFocusableInTouchMode = true
            artistFullName.ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            artistFullName.marqueeRepeatLimit = -1 // Infinite
            artistFullName.setSingleLine(true)
            artistFullName.requestFocus()

            backBtn.setOnClickListener {
                finish()
                overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
            }

            appBarLayout.addOnOffsetChangedListener { _, verticalOffset ->
                val isExpand = abs(verticalOffset) < appBarLayout.totalScrollRange
                expandLayout.isVisible = isExpand

                if (isExpand) {
                    artistFullName.text = artistName
                } else {
                    artistFullName.text = artistName
                    toolbar.setBackgroundColor(Color.TRANSPARENT)
                }
            }


            binding.scrollToTop.setOnClickListener {
                binding.artistDetailRV.smoothScrollToPosition(0)
            }

            artistDetailRV.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    super.onScrolled(recyclerView, dx, dy)
                    val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                    val firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition()
                    val lastVisibleItemPosition = layoutManager.findLastVisibleItemPosition()
                    allSongAdapter.lastVisibleItemPosition = lastVisibleItemPosition

                    scrollToTop.isVisible = firstVisibleItemPosition > 0
                }
            })

            select.setOnClickListener {
                isSelection = !isSelection
                mainViewModel.checkSelection(isSelection)
            }

            mainViewModel.isShowSelection.observe(this@ArtistActivity) { input ->
                println("displaySelection 1: $input")
                if (input) {
                    coordinator.gone()
                    selectSongToDelete.visible()
                    allSelectSongs.visible()
                    deleteLayout.visible()
                } else {
                    coordinator.visible()
                    selectSongToDelete.gone()
                    allSelectSongs.gone()
                    deleteLayout.gone()
                }
                allSelectSongAdapter.displaySelection(input)
            }

            mainViewModel.allArtistSong.observe(this@ArtistActivity) { items ->
                emptyLayout.gone()
                artistDetailRV.visible()
                allSelectSongs.visible()
                if (items.isEmpty()) {
                    emptyLayout.visible()
                    artistDetailRV.gone()
                    allSelectSongs.gone()
                    return@observe
                } else {
                    allSongAdapter.updateData(items)
                    allSelectSongAdapter.updateData(items).also {
                        items.onEach { println("allArtistSong: $it") }
                    }

                    val quantityString = if (items.size in listOf(
                            0, 1
                        )
                    ) this@ArtistActivity.getString(R.string.one_song) else
                        this@ArtistActivity.getString(R.string.many_songs)

                    numberSong.text = items.size.toString().plus(" $quantityString")

                    listData.clear()
                    listData.addAll(items)
                    binding.shuffleBtn.setOnClickListener {
                        MusicPlayerRemote.openAndShuffleQueue(ArrayList(items), false)
                        MusicPlayerRemote.cycleRepeatMode(REPEAT_MODE_NONE)
                        MusicPlayerRemote.toggleShuffleMode(SHUFFLE_MODE_SHUFFLE)
                        val result = MusicPlayerRemote.getPlayingQueue() as ArrayList<Audio>
                        mainViewModel.getAllSongs(result)
                        MainActivity.moveToPlayerActivity(this@ArtistActivity)
                    }

                    binding.playAllBtn.setOnClickListener {
                        println("playAllBtn clicked")
                        MusicPlayerRemote.openQueue(ArrayList(listData), 0, false)
                        mainViewModel.getCurrentSong(listData[0])
                        MainActivity.moveToPlayerActivity(this@ArtistActivity)
                    }
                }
            }

            binding.selectAllSongBtn.setOnClickListener {
                val isAllSelected =
                    mainViewModel.allSelectedAudio.value?.size == mainViewModel.originArtistSongs.size
                if (isAllSelected) {
                    mainViewModel.getAllSelectedAudios(listOf())
                } else {
                    mainViewModel.getAllSelectedAudios(mainViewModel.originArtistSongs)
                }
            }

            binding.selectAllSongsTitle.setOnClickListener {
                val isAllSelected =
                    mainViewModel.allSelectedAudio.value?.size == mainViewModel.originArtistSongs.size
                if (isAllSelected) {
                    mainViewModel.getAllSelectedAudios(listOf())
                } else {
                    mainViewModel.getAllSelectedAudios(mainViewModel.originArtistSongs)
                }
            }

            mainViewModel.hideKeyboard.observe(this@ArtistActivity) { result ->
                if (result) {
                    this@ArtistActivity.hideKeyBoard(binding.searchText)
                } else {
                    this@ArtistActivity.showKeyboard(binding.searchText)
                }
            }

            // For RecyclerView scroll
            allSelectSongs.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState != RecyclerView.SCROLL_STATE_IDLE) {
                        mainViewModel.checkKeyboard(true)
                    }
                }
            })

            mainViewModel.searchInput.observe(this@ArtistActivity) { text ->
                allSelectSongAdapter.getSearchInput(text)
            }

            mainViewModel.allSelectedAudio.observe(this@ArtistActivity) { items ->
                allSelectSongAdapter.displayAllSelected(items)
                allSelected.text =
                    items.size.toString().plus(" ${resources.getString(R.string.selected)}")

                if (items.isEmpty()) {
                    unselectedLayout.visible()
                    deleteButton.setTextColor(resources.getColor(R.color.unselect_sort))
                    deleteButton.backgroundTintList =
                        ColorStateList.valueOf(resources.getColor(R.color.unselect_button))
                    deleteButton.isEnabled = false
                } else {
                    unselectedLayout.gone()
                    deleteButton.setTextColor(resources.getColor(R.color.select_sort))
                    deleteButton.backgroundTintList =
                        ColorStateList.valueOf(resources.getColor(R.color.selected_language))
                    deleteButton.isEnabled = true
                }

                if (items.size == mainViewModel.originArtistSongs.size && items.size > 0) {
                    selectAllSongBtn.setImageResource(R.drawable.checkbox_sorting_select)
                    selectAllSongsTitle.text = resources.getString(R.string.unselect_all)
                    isSelectAll = true
                } else {
                    selectAllSongBtn.setImageResource(R.drawable.checkbox_un_select)
                    selectAllSongsTitle.text = resources.getString(R.string.select_all)
                    isSelectAll = false
                }

                deleteButton.setOnClickListener {
                    deleteSelectedAudios(items)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppOpenManager.getInstance().enableAppResumeWithActivity(ArtistActivity::class.java)

        if (RemoteConfig.BANNER_COLLAP_ALL_070625 in listOf(
                "1",
                "3"
            ) && !AppOpenManager.getInstance().isDismiss
        ) {
            AdsManager.showAdBannerCollapsible(
                this@ArtistActivity,
                AdsManager.BANNER_COLLAP_HOME,
                binding.frameLayout,
                binding.view
            )
        }
    }

    private fun deleteSelectedAudios(list: List<Audio>) {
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

    fun getMediaStoreUri(context: Context, filePath: String): Uri? {
        val projection = arrayOf(MediaStore.Audio.Media._ID)
        val selection = "${MediaStore.Audio.Media.DATA} = ?"
        val selectionArgs = arrayOf(filePath)

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID))
                return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
            }
        }
        return null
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
        allSongAdapter.notifyItemRangeChanged(0, listData.size)

        binding.shuffleBtn.setOnClickListener {
            artistShuffleMode = 1
            MusicPlayerRemote.openAndShuffleQueue(ArrayList(listData), false)
            checkShuffle()
            moveToPlayer(this@ArtistActivity)
        }

        setupPlayingSongController()
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(broadcastChange)
    }

    override fun onBackPressed() {
        finish()
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
    }

    private fun moveToPlayer(context: Context) {
        if (RemoteConfig.INTER_HOME_070625 != "0") {
            AdsManager.loadAndShowInterSP2(
                context,
                AdsManager.INTER_HOME,
                "INTER_HOME",
                object : AdsManager.AdListenerWithNative {
                    override fun onAdClosedOrFailed() {
                        context.startActivity(Intent(context, PlayerActivity::class.java).apply {
                            putExtra("isHome", true)
                        })
                    }

                    override fun onAdClosedOrFailedWithNative() {
                        context.startActivity(Intent(context, PlayerActivity::class.java).apply {
                            putExtra("isHome", true)
                        })
                    }

                })
        } else {
            context.startActivity(Intent(context, PlayerActivity::class.java).apply {
                putExtra("isHome", true)
            })
        }
    }

    companion object {
        var artist = Artist()
        var artistShuffleMode = 0
    }
}