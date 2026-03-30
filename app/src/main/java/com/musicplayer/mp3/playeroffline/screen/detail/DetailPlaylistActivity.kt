package com.musicplayer.mp3.playeroffline.screen.detail

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.admob.max.dktlibrary.AppOpenManager
import com.bumptech.glide.Glide
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivityDetailPlaylistBinding
import com.musicplayer.mp3.playeroffline.screen.detail.bottomsheet.EditPlaylistBottomSheet
import com.musicplayer.mp3.playeroffline.screen.detail.bottomsheet.PlaylistInfoBottomSheet
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import com.example.service.model.Audio
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.MusicService
import com.example.service.service.MusicService.Companion.REPEAT_MODE_NONE
import com.example.service.service.MusicService.Companion.SHUFFLE_MODE_SHUFFLE
import com.example.service.utils.DisplayMode
import com.example.service.utils.PlaylistUtils
import com.example.service.utils.Utils
import com.example.service.utils.Utils.ACTION_FINISH_DOWNLOAD
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.screen.album.AlbumActivity
import com.musicplayer.mp3.playeroffline.screen.player.PlayerActivity
import com.musicplayer.mp3.playeroffline.screen.playlist.PhotoActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DetailPlaylistActivity :
    BaseActivity<ActivityDetailPlaylistBinding>(ActivityDetailPlaylistBinding::inflate) {
    private val mainViewModel: MainViewModel by viewModels()

    private val songAdapter by lazy {
        SongAdapter(isPlaylist = true, displayMode = DisplayMode.PLAYLIST, onSelectListener = {},  onPlayerActivity = {
            MainActivity.moveToPlayerActivity(this@DetailPlaylistActivity)
        }) {
            AppOpenManager.getInstance().disableAppResumeWithActivity(DetailPlaylistActivity::class.java)
        }
    }
    private var editSheet: EditPlaylistBottomSheet? = null

    private fun moveToPlayerSong(isMoveToPlay: Boolean = false) {
        if(RemoteConfig.INTER_HOME_070625 != "0" && isMoveToPlay) {
            AdsManager.loadAndShowInterSP2(this@DetailPlaylistActivity, AdsManager.INTER_HOME, "INTER_HOME", object : AdsManager.AdListenerWithNative{
                override fun onAdClosedOrFailed() {
                    startActivity(Intent(this@DetailPlaylistActivity, PlayerActivity::class.java))
                    overridePendingTransition(R.anim.enter_from_bot, R.anim.fade_out)
                }

                override fun onAdClosedOrFailedWithNative() {
                    startActivity(Intent(this@DetailPlaylistActivity, PlayerActivity::class.java))
                    overridePendingTransition(R.anim.enter_from_bot, R.anim.fade_out)
                }

            })
        } else {
            startActivity(Intent(this@DetailPlaylistActivity, PlayerActivity::class.java))
            overridePendingTransition(R.anim.enter_from_bot, R.anim.fade_out)
        }
    }
    private val broadcastChange = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == BaseActivity.ACTION_DELETE_FILE) {
               startActivity(Intent(this@DetailPlaylistActivity, MainActivity::class.java))
                finish()
            }
            if(action == ACTION_FINISH_DOWNLOAD) {
                mainViewModel.getPlaylist(idPlaylist)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.apply {
            backBtn.setOnClickListener {
                startActivity(Intent(this@DetailPlaylistActivity, MainActivity::class.java))
                finish()
            }
            allSongs.adapter = songAdapter

            mainViewModel.getPlaylist(idPlaylist)

            mainViewModel.isLoading.observe(this@DetailPlaylistActivity) { result ->
                progressBar.isVisible = result
            }

            mainViewModel.currentPlaylist.observe(this@DetailPlaylistActivity) { item ->
                if (item.id == -1) {
                    binding.moreIcon.gone()
                }

                // “more” → info bottom‑sheet
                binding.moreIcon.setOnClickListener {
                    val infoSheet = PlaylistInfoBottomSheet(
                        context = this@DetailPlaylistActivity,
                        chooseImage = { openPhotoPicker() },        // pass image‑picker down the chain
                        onUpdateInfoListener = { updated, image, title ->
                            if (updated) {
                                Glide.with(this@DetailPlaylistActivity).load(Uri.parse(item.thumbUri))
                                    .placeholder(R.drawable.icon_avt_song).error(R.drawable.icon_avt_song)
                                    .into(binding.playlistAvatar)

                                playlistName.text = item.title
                                mainViewModel.updatePlaylistInfo(item, image, title)
//                                startActivity(Intent(this@DetailPlaylistActivity, ResultActivity::class.java))
                            }
                        }
                    )
                    infoSheet.updatePlaylist(item)
                    infoSheet.show()
                }


                Glide.with(this@DetailPlaylistActivity).load(Uri.parse(item.thumbUri))
                    .placeholder(R.drawable.icon_avt_song).error(R.drawable.icon_avt_song)
                    .into(binding.playlistAvatar)

                playlistName.text = item.title
                playlistName.isSelected = true

                val size = item.tracks.size
                val title = if (size <= 1) {
                    resources.getString(R.string.one_song)
                } else {
                    resources.getString(R.string.many_songs)
                }
                playlistSongCount.text = "($size) $title"

                if (size == 0) {
                    allSongs.gone()
                    controllerLayout.gone()
                    emptyTitle.visible()
                    if(idPlaylist == -1) {
                        emptyTitle.text = resources.getString(R.string.empty_playlist_desc)
                    } else {
                        emptyTitle.text = resources.getString(R.string.empty_playlist_desc_1, item.title)
                    }
                    return@observe
                } else {
                    allSongs.visible()
                    controllerLayout.visible()
                    emptyTitle.gone()
                }
            }

            mainViewModel.allPlaylistSong.observe(this@DetailPlaylistActivity) { items ->
                songAdapter.updateData(items)
                shuffleBtn.setOnClickListener {
                    MusicPlayerRemote.openAndShuffleQueue(ArrayList(items), false)
                    MusicPlayerRemote.cycleRepeatMode(REPEAT_MODE_NONE)
                    MusicPlayerRemote.toggleShuffleMode(SHUFFLE_MODE_SHUFFLE)
                    val result = MusicPlayerRemote.getPlayingQueue() as ArrayList<Audio>
                    mainViewModel.getAllSongs(result)

                    moveToPlayerSong()
                }

                playAllBtn.setOnClickListener {
                    MusicPlayerRemote.openQueue(ArrayList(items), 0, false)
                    moveToPlayerSong()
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
        intentFilter.addAction(BaseActivity.ACTION_DELETE_FILE)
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
        startActivity(Intent(this@DetailPlaylistActivity, MainActivity::class.java))
        finish()
    }

    private fun openPhotoPicker() {
        editSheet = EditPlaylistBottomSheet.currentInstance
        val intent = Intent(this, PhotoActivity::class.java)
        println("openPhotoPicker is here")
        pickImageLauncher.launch(intent)
    }

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            println("pickImageLauncher: ${result.resultCode}")
            if (result.resultCode == Activity.RESULT_OK) {
                val uri = result.data?.getParcelableExtra<Uri>(PhotoActivity.EXTRA_URI)

                uri?.let {
                    println("pickImageLauncher: $uri and ${editSheet}")
                    editSheet?.applyNewImage(it) }
            }
        }


    override fun onResume() {
        super.onResume()
        AppOpenManager.getInstance().enableAppResumeWithActivity(DetailPlaylistActivity::class.java)
    }
    companion object {
        var idPlaylist = -1
    }
}