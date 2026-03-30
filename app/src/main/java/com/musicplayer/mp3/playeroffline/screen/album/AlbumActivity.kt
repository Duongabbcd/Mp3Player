package com.musicplayer.mp3.playeroffline.screen.album

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.TextView
import androidx.activity.result.IntentSenderRequest
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.admob.max.dktlibrary.AppOpenManager
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivityAlbumBinding
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter
import com.musicplayer.mp3.playeroffline.screen.home.bottomsheet.SortBottomSheet
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.utils.Constant
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import com.example.service.model.Album
import com.example.service.model.Audio
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.MusicService
import com.example.service.service.MusicService.Companion.REPEAT_MODE_NONE
import com.example.service.service.MusicService.Companion.SHUFFLE_MODE_SHUFFLE
import com.example.service.utils.DisplayMode
import com.example.service.utils.MusicUtil
import com.example.service.utils.PreferenceUtil
import com.example.service.utils.Utils
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.screen.folder.FolderDetailActivity
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity
import com.musicplayer.mp3.playeroffline.screen.home.bottomsheet.BottomSheetActionListener
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.abs


@SuppressLint("SetTextI18n")
@AndroidEntryPoint
class AlbumActivity : BaseActivity<ActivityAlbumBinding>(ActivityAlbumBinding::inflate), BottomSheetActionListener {


    private val mainViewModel: MainViewModel by viewModels()
    private val allSongAdapter = SongAdapter(displayMode = DisplayMode.ALBUM, onSelectListener = {     item ->  mainViewModel.getSelectedAudios(item)}, onPlayerActivity = {
        MainActivity.moveToPlayerActivity(this@AlbumActivity)
    })  {
        AppOpenManager.getInstance().disableAppResumeWithActivity(AlbumActivity::class.java)
    }
    private val listData = mutableListOf<Audio>()

    private var isMarqueeStarted = false

    private val broadcastChange = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == Utils.ACTION_FINISH_DOWNLOAD) {
                reloadData()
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
        allSongAdapter.notifyItemRangeChanged(0, listData.size)

        binding.shuffleBtn.setOnClickListener {
            artistShuffleMode = 1
            MusicPlayerRemote.openAndShuffleQueue(ArrayList(listData),false)
            checkShuffle()
            val x: ArrayList<Any> = MusicPlayerRemote.getPlayingQueue()
            listData.clear()
            listData.addAll(x as ArrayList<Audio>)
            allSongAdapter.updateData(x)
            MainActivity.moveToPlayerActivity(this)
        }

        setupPlayingSongController()
    }

    private fun setupPlayingSongController() {
        artistShuffleMode = 0
    }

    private fun checkShuffle() {
        val resource = if(artistShuffleMode == REPEAT_MODE_NONE)
            R.drawable.icon_no_shuffle
        else R.drawable.icon_shuffle
        binding.shuffleIcon.setImageResource(resource).also {
            sendBroadcast(
                Intent(
                    MusicService.PLAY_STATE_CHANGED.replace(
                        MusicService.MUSIC_PLAYER_PACKAGE_NAME, MusicService.MUSIC_PACKAGE_NAME
                    )) )
        }
    }

    private fun reloadData() {
        try {
            val albumId =  album.albumName
            mainViewModel.getAllAlbumSong( albumId = albumId)

        } catch (e: Exception) {
            e.printStackTrace()
        }

    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)


        binding.albumDetailRV.adapter = allSongAdapter

        binding.apply {

            mainViewModel.isLoading.observe(this@AlbumActivity) { input ->
                if (input) {
                    progressBar.visible()
                } else {
                    progressBar.gone()
                }
            }

            reloadData()
            val quantityString = if (album.songs.isEmpty()) {
                "0 ".plus(this@AlbumActivity.getString(R.string.one_song))
            } else {
                if (album.numberSong.toInt() in listOf(
                        0, 1
                    )
                ) this@AlbumActivity.getString(R.string.one_song) else
                    this@AlbumActivity.getString(R.string.many_songs)
            }
            val firstAlbumName = album.albumName[0]
            val artistName = if (!firstAlbumName.isLetter() || album.albumName.contains(
                    Constant.UNKNOWN_STRING,
                    true
                )
            ) this@AlbumActivity.resources.getString(R.string.unknown_artist) else album.albumName
            println("On create: ${album.albumName}")

            numberSong.text = if (album.songs.isEmpty()) {
                quantityString
            } else album.numberSong.toString().plus(" $quantityString")
            setMarquee(albumFullName, artistName)

            backBtn.setOnClickListener {
                finish()
                overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
            }


            appBarLayout.addOnOffsetChangedListener { appBarLayout, verticalOffset ->
                val isCollapsed = abs(verticalOffset) >= appBarLayout.totalScrollRange
                expandLayout.isVisible = !isCollapsed

                if (isCollapsed && !isMarqueeStarted) {
                    FolderDetailActivity.setMarquee(binding.albumFullName, artistName)
                    isMarqueeStarted = true
                } else if (!isCollapsed && isMarqueeStarted) {
                    // Stop marquee when expanded
                    binding.albumFullName.isSelected = false
                    isMarqueeStarted = false
                }

                if (isCollapsed) {
                    toolbar.setBackgroundColor(Color.TRANSPARENT)
                }
            }

            binding.scrollToTop.setOnClickListener {
                binding.albumDetailRV.smoothScrollToPosition(0)
            }

            albumDetailRV.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    super.onScrolled(recyclerView, dx, dy)
                    val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                    val firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition()
                    val lastVisibleItemPosition = layoutManager.findLastVisibleItemPosition()
                    allSongAdapter.lastVisibleItemPosition = lastVisibleItemPosition

                    scrollToTop.isVisible = firstVisibleItemPosition > 0
                }
            })

            filter.setOnClickListener {
                val dialog = SortBottomSheet(this@AlbumActivity, false) { string ->
                    PreferenceUtil.getInstance(this@AlbumActivity)?.setSongSortOrder(string)
                    reloadData()
                }
                dialog.show()
            }


            mainViewModel.isShowSelection.observe(this@AlbumActivity) { input ->
                println("displaySelection 1: $input")
                allSongAdapter.displaySelection(input)
                if (input) {
                    deleteLayout.visible()
                } else {
                    deleteLayout.gone()
                }
            }

            mainViewModel.allAlbumSong.observe(this@AlbumActivity) { items ->
                println("items: $items")
                allSongAdapter.updateData(items)

                listData.addAll(items)
                binding.shuffleBtn.setOnClickListener {
                    MusicPlayerRemote.openAndShuffleQueue(ArrayList(items), false)
                    MusicPlayerRemote.toggleShuffleMode(SHUFFLE_MODE_SHUFFLE)
                    MusicPlayerRemote.cycleRepeatMode(REPEAT_MODE_NONE)
                    val result = MusicPlayerRemote.getPlayingQueue() as ArrayList<Audio>
                    mainViewModel.getAllSongs(result)
                    MainActivity.moveToPlayerActivity(this@AlbumActivity)
                }

                binding.playAllBtn.setOnClickListener {
                    MusicPlayerRemote.openQueue(ArrayList(items), 0, false)
                    mainViewModel.getCurrentSong(items[0])
                    MainActivity.moveToPlayerActivity(this@AlbumActivity)
                }
            }

            mainViewModel.allSelectedAudio.observe(this@AlbumActivity) { items ->
                if(items.isNullOrEmpty()) {
                    return@observe
                }

                allSongAdapter.displayAllSelected(items)

                deleteButton.setOnClickListener {
                    deleteSelectedAudios(items)
                }
            }
        }
    }


    private fun deleteSelectedAudios(items: MutableList<Audio>) {
        val filePaths = items.map { it.mediaObject?.id ?: "" }
        val uris = mutableListOf<Uri>()
        val audioIds = mutableListOf<Int>()
        for(path in filePaths) {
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

        }
        sendBroadcast(Intent(Utils.ACTION_FINISH_DOWNLOAD))
    }

    override fun setUpMiniPlayer() {
        super.setUpMiniPlayer()
        allSongAdapter.notifyItemRangeChanged(0, listData.size)
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(broadcastChange)
    }

    override fun onResume() {
        super.onResume()
        allSongAdapter.notifyItemRangeChanged(0, listData.size)
        AppOpenManager.getInstance().enableAppResumeWithActivity(AlbumActivity::class.java)
        if(RemoteConfig.BANNER_COLLAP_ALL_070625 in listOf("1", "3") && !AppOpenManager.getInstance().isDismiss) {
            AdsManager.showAdBannerCollapsible(this@AlbumActivity,  AdsManager.BANNER_COLLAP_HOME, binding.frameLayout, binding.view)
        }
    }

    override fun onBackPressed() {
        finish()
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
    }


    companion object {
        var album = Album()
        var artistShuffleMode = 0

        fun setMarquee(textView: TextView, text: String) {
            textView.text = text
            textView.isSelected = true
            textView.isFocusable = true
            textView.isFocusableInTouchMode = true
            textView.ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            textView.marqueeRepeatLimit = -1
            textView.setSingleLine(true)
            textView.requestFocus()
        }
    }

    override fun onItemAction() {
        TODO("Not yet implemented")
    }
}