package com.musicplayer.mp3.playeroffline.screen.player

import android.animation.ObjectAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.SeekBar.OnSeekBarChangeListener
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.admob.max.dktlibrary.AppOpenManager
import com.bumptech.glide.Glide
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.databinding.ActivityPlayerBinding
import com.musicplayer.mp3.playeroffline.screen.playlist.PlaylistActivity.Companion.ACTION_UPDATE_DATA_PLAYLIST
import com.musicplayer.mp3.playeroffline.utils.Constant
import com.musicplayer.mp3.playeroffline.utils.Utils
import com.musicplayer.mp3.playeroffline.utils.Utils.blurBitmap
import com.musicplayer.mp3.playeroffline.utils.Utils.setOnSWipeListener
import com.example.service.model.Audio
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.MusicService
import com.example.service.service.MusicService.Companion.REPEAT_MODE_ALL
import com.example.service.utils.PlaylistUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.media_player.MediaPlayerManager
import com.musicplayer.mp3.playeroffline.screen.player.bottomsheet.AddPlaylistBottomSheet
import com.musicplayer.mp3.playeroffline.screen.player.bottomsheet.CountDownBottomSheet
import com.musicplayer.mp3.playeroffline.screen.player.bottomsheet.PlayingBottomSheet
import com.musicplayer.mp3.playeroffline.screen.player.bottomsheet.TimeSleepBottomSheet
import com.musicplayer.mp3.playeroffline.screen.playing_queue.PlayingQueueActivity
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.example.service.service.MusicService.Companion.REPEAT_MODE_NONE
import com.example.service.service.MusicService.Companion.REPEAT_MODE_THIS
import com.example.service.service.MusicService.Companion.SHUFFLE_MODE_SHUFFLE
import com.example.service.utils.DisplayMode
import com.example.service.utils.Utils.ACTION_FINISH_ALL_DELETE
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class PlayerActivity : BaseActivity<ActivityPlayerBinding>(ActivityPlayerBinding::inflate) {
    private val broadcastPlayerMusic = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action
            println("PlayerActivity intent.action: $action")
            when (action) {
                MusicService.META_CHANGED, MusicService.PLAY_STATE_CHANGED -> {
                    setUpPlayer()
                }

                MusicService.NEW_SONG_CHANGED -> {
                    updateImage()
                }

                MusicService.ACTION_UPDATE_SLEEP_TIMER  -> {
                    updateUI()
                }
                MusicService.ACTION_PLAYBACK_ERROR  -> {
                  finish()
                }
                com.example.service.utils.Utils.ACTION_FINISH_ONE_DELETE  -> {
                  startActivity(Intent(this@PlayerActivity, MainActivity::class.java)).also {
                      MainActivity.selectedTab = 1
                  }
                }

                ACTION_UPDATE_DATA_PLAYLIST -> {
                    CoroutineScope(Dispatchers.IO).launch {
                        delay(100)
                        updateFavourite()
                    }
                }
            }
        }

    }

    private lateinit var externalPlayer: MediaPlayerManager
    private var isPlayingMode = false // Track if the song is playing or paused

    private var previousSong = Audio.EMPTY_SONG

    private fun setUpPlayer() {
        binding.songName.isSelected = true
        binding.songAuthor.isSelected = true
        // Handle the incoming intent (if any)
        if (Intent.ACTION_VIEW == intent.action) {
            try{
                playSongOutside()
            } catch (e: Exception) {
                e.printStackTrace()
            }

        } else {
            try{
                controlNormalSong()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

    }

    private fun checkShuffle(): Int {
        return if (MusicPlayerRemote.getShuffleMode() == SHUFFLE_MODE_SHUFFLE) {
            R.drawable.icon_no_shuffle.also {
                displaySelectedOption(binding.shuffleAll, listOf(binding.repeatAll, binding.repeatOne, binding.order))
            }
        } else {
            R.drawable.icon_order.also {
                displaySelectedOption(binding.order, listOf(binding.repeatAll, binding.repeatOne,binding.shuffleAll))
            }
        }
    }

    private suspend fun updateFavourite() {
        try {
            val isFavourite =
                PlaylistUtils.getInstance(this)?.checkIsFavourite(MusicPlayerRemote.getCurrentSong())
            println("updateFavourite: $isFavourite")
            val res = if (isFavourite == true) {
                R.drawable.icon_favourite
            } else {
                R.drawable.icon_unfavourite
            }
            withContext(Dispatchers.Main) {
                binding.playingFavourite.setImageResource(res)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

    }

    private val rotateAnimation: ObjectAnimator by lazy { createRotateAnimation(binding.playingSongAvatar) }

    private fun createRotateAnimation(playingSongIcon: View): ObjectAnimator {
        return ObjectAnimator.ofFloat(playingSongIcon, "rotation", 0f, 360f).apply {
            duration = 10000 //Time for each completed round.
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.RESTART
            interpolator = LinearInterpolator()
            start()
        }

    }

    private fun updateImage() {
        rotateAnimation.cancel()
        binding.playingSongAvatar.rotation = 0f
        if (!rotateAnimation.isRunning) {
            rotateAnimation.start()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scope = CoroutineScope(Dispatchers.Main)
        binding.backButton.setOnClickListener {
            if(intent.getBooleanExtra("isHome", false) || MainActivity.selectedTab in listOf(
                    1)) {
                finish()
            } else {
                startActivity(Intent(this, MainActivity::class.java))
            }
        }

        if (Intent.ACTION_VIEW != intent.action) {
            scope.launch {
                while (isActive) {
                    val progress = MusicPlayerRemote.getSongProgressMillis()
                    val max = MusicPlayerRemote.getSongDurationMillis()
                    binding.currentTime.text =
                       Utils.formatDuration(progress)
                    binding.totalTime.text =
                       Utils.formatDuration(max.toLong())
                    binding.playingSeekbar.progress =
                        MusicPlayerRemote.getSongProgressMillis().toInt()
                    delay(100)
                }
            }

            binding.morePlayer.setOnClickListener {
                println("PlayerActivity")
                val dialog = PlayingBottomSheet(this@PlayerActivity) {
                    AppOpenManager.getInstance().disableAppResumeWithActivity(PlayerActivity::class.java)
                }
                val current = MusicPlayerRemote.getCurrentSong()
                dialog.setPlayingAudio(current)
                dialog.show()
            }
        }

        binding.root.setOnSWipeListener(this)

        binding.playingSeekbar.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {

            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                MusicPlayerRemote.seekTo(seekBar?.progress ?: 0)
            }

        })

        binding.playingPower.setOnClickListener {
            if (MusicPlayerRemote.isPlaying()) {
                MusicPlayerRemote.pauseSong()
            } else {
                MusicPlayerRemote.resumePlaying()
            }
        }

        binding.playingNext.setOnClickListener {
            MusicPlayerRemote.playNextSong()
        }

        binding.playingPrevious.setOnClickListener {
            MusicPlayerRemote.playPreviousSong()
        }
        binding.playingAddPlaylist.setOnClickListener {
            val addPlaylistBottomSheet = AddPlaylistBottomSheet(this)
            addPlaylistBottomSheet.setData(MusicPlayerRemote.getCurrentSong())
            addPlaylistBottomSheet.show()
        }

    }

    private fun setupBackgroundForPlayerScreen(bitmap: Bitmap?) {
        println("setupBackgroundForPlayerScreen: ${bitmap == null}")
        if(bitmap == null) {
            return
        }
        val blurred = blurBitmap(this, bitmap, 20f)

        val drawable = BitmapDrawable(resources, blurred).apply {
            alpha = (255 * 0.2).toInt() // 20% transparency
        }

       binding.playerBackground.background = drawable
    }

    private fun playSongOutside() {
        val data = intent.data
        if (data != null) {
            binding.bonusFunction.visibility = View.GONE
            val bitmap = Utils.getBitmapFromUri(data, this)
            bitmap?.let {
                Glide.with(this).load(it).placeholder(R.drawable.icon_playing_song)
                    .error(R.drawable.icon_playing_song).into(
                        binding.playingSongAvatar2
                    )
                setupBackgroundForPlayerScreen(it)
            }

            binding.playingQueue.setImageResource(R.drawable.icon_open_queue)
            binding.playingShuffle.setImageResource(R.drawable.icon_no_shuffle)
            binding.playingPower.setImageResource(R.drawable.icon_pause)

            val info = Utils.getMP3Metadata(data, this)
            binding.songName.text = info.first
            binding.songAuthor.text = info.second

            // Example: Using MediaPlayer to play the MP3 file
            externalPlayer = MediaPlayerManager(this,
                onPrepared = { duration ->
                    updateImage()
                    binding.totalTime.text = Utils.formatDuration(duration.toLong())
                    binding.playingSeekbar.max = duration
                    updateSeekbar()
                },
                onCompletion = {
                    stopExternalPlayback()
                }
            )
            externalPlayer.load(data)
            isPlayingMode = true
            binding.playingPower.setImageResource(R.drawable.icon_pause)

            binding.playingPower.setOnClickListener {
                if (isPlayingMode) {
                    externalPlayer.pause()
                    isPlayingMode = false
                    rotateAnimation.pause()
                    binding.playingPower.setImageResource(R.drawable.icon_play)
                } else {
                    // Pause the song
                    externalPlayer.play()
                    isPlayingMode = true
                    rotateAnimation.resume()
                    updateSeekbar()
                    binding.playingPower.setImageResource(R.drawable.icon_pause)
                }
            }

            // Listen for SeekBar changes (user interaction)
            binding.playingSeekbar.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    if (fromUser) {
                        // If the user manually changes the SeekBar, update the media player position
                        externalPlayer.seekTo(progress)
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    // Optionally handle user starting to drag the SeekBar
                }

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    // Optionally handle user stopping to drag the SeekBar
                }
            })



        }
    }

    private fun stopExternalPlayback() {
        externalPlayer.pause()
        rotateAnimation.pause()
        binding.playingPower.setImageResource(R.drawable.icon_play)
        isPlayingMode = false
    }

    private fun updateSeekbar() {
        lifecycleScope.launch {
            try {
                while (true) {
                    try {
                        if (externalPlayer.isPlaying()) {
                            val currentPosition = externalPlayer.getCurrentPosition()
                            binding.playingSeekbar.progress = currentPosition
                            binding.currentTime.text =
                                Utils.formatDuration(
                                    currentPosition.toLong()
                                )

                        } else {
                            break
                        }
                    } catch (e: IllegalStateException) {
                        Log.e("Seekbar", "MediaPlayer is in an illegal state", e)
                        break // Exit loop if MediaPlayer is in a bad state

                    }
                }
                delay(1000)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun controlNormalSong() {
        val currentAudio = MusicPlayerRemote.getCurrentSong()
//        MusicPlayerRemote.setCurrentAudio(currentAudio)
        binding.bonusFunction.visibility = View.VISIBLE

        val songArt =
            Utils.getAlbumArt(this, currentAudio.mediaObject?.path ?: "")
        val backgroundBitmap = Utils.getAlbumArt(this,currentAudio.mediaObject?.path ?: "")
        println("controlNormalSong: $currentAudio")


        if(previousSong != currentAudio) {
            previousSong = currentAudio

            Glide.with(this).load(songArt)
                .placeholder(R.drawable.icon_playing_song).error(R.drawable.icon_playing_song)
                .into(binding.playingSongAvatar2)
            setupBackgroundForPlayerScreen(backgroundBitmap)
        }


        binding.songName.text = currentAudio.mediaObject?.title ?: ""
        binding.songAuthor.text =
            if (!currentAudio.artistName[0].isLetter() || currentAudio.artistName.contains(
                    Constant.UNKNOWN_STRING,
                    true
                )
            ) this.resources.getString(R.string.unknown_artist) else currentAudio.artistName


        val res = if (MusicPlayerRemote.isPlaying()) {
            rotateAnimation.resume()
            R.drawable.icon_pause
        } else {
            rotateAnimation.pause()
            R.drawable.icon_play
        }


        binding.playingFavourite.setOnClickListener {
            CoroutineScope(Dispatchers.IO).launch {
                val isFavourite = PlaylistUtils.getInstance(this@PlayerActivity)
                    ?.checkIsFavourite(MusicPlayerRemote.getCurrentSong())
                if (isFavourite == true) {
                    PlaylistUtils.getInstance(this@PlayerActivity)
                        ?.removeFromFavourite(MusicPlayerRemote.getCurrentSong())
                } else {
                    PlaylistUtils.getInstance(this@PlayerActivity)?.addToFavourite(
                        MusicPlayerRemote.getCurrentSong()
                    )
                }
                updateFavourite()
            }
        }

        CoroutineScope(Dispatchers.IO).launch {
            updateFavourite()
        }


        binding.playingShuffle.setOnClickListener {
            println("playingShuffle 1: ${MusicPlayerRemote.getRepeatMode()}")
            println("playingShuffle 2: ${MusicPlayerRemote.getShuffleMode()}")
            binding.allOptions.visible()
            val resourceRepeat = when (MusicPlayerRemote.getRepeatMode()) {
                REPEAT_MODE_ALL -> {
                    R.drawable.icon_one_duplicate.also {
                        MusicPlayerRemote.cycleRepeatMode(REPEAT_MODE_THIS)
                        MusicPlayerRemote.toggleShuffleMode(REPEAT_MODE_NONE)
                        displaySelectedOption(binding.repeatOne, listOf(binding.repeatAll, binding.order,binding.shuffleAll))
                        binding.allOptions.postDelayed({
                            binding.allOptions.gone() // Or: myView.visibility = View.GONE
                        }, 1000)
                    }
                }
                REPEAT_MODE_THIS -> {
                    R.drawable.icon_purple_order.also {
                        MusicPlayerRemote.cycleRepeatMode(REPEAT_MODE_NONE)
                        MusicPlayerRemote.toggleShuffleMode(REPEAT_MODE_NONE)
                        displaySelectedOption(binding.order, listOf(binding.repeatAll, binding.repeatOne,binding.shuffleAll))
                        binding.allOptions.postDelayed({
                            binding.allOptions.gone() // Or: myView.visibility = View.GONE
                        }, 1000)
                    }
                }

                else -> {
                    if(MusicPlayerRemote.getShuffleMode() == REPEAT_MODE_NONE) {
                        R.drawable.icon_shuffle.also {
                            MusicPlayerRemote.cycleRepeatMode(REPEAT_MODE_NONE)
                            MusicPlayerRemote.toggleShuffleMode(SHUFFLE_MODE_SHUFFLE)
                            displaySelectedOption(binding.shuffleAll, listOf(binding.order, binding.repeatOne,binding.repeatAll))
                            binding.allOptions.postDelayed({
                                binding.allOptions.gone() // Or: myView.visibility = View.GONE
                            }, 1000)
                        }
                    } else {
                        R.drawable.icon_all_duplicate.also {
                            MusicPlayerRemote.cycleRepeatMode(REPEAT_MODE_ALL)
                            MusicPlayerRemote.toggleShuffleMode(REPEAT_MODE_NONE)
                            displaySelectedOption(binding.repeatAll, listOf(binding.order, binding.repeatOne,binding.shuffleAll))
                            binding.allOptions.postDelayed({
                                binding.allOptions.gone() // Or: myView.visibility = View.GONE
                            }, 1000)
                        }
                    }

                }
            }

            binding.playingShuffle.setImageResource(resourceRepeat)
        }

        binding.playingSleepTimer.setOnClickListener {
            println("playingSleepTimer: here")
            val dialog = TimeSleepBottomSheet(context = this@PlayerActivity)
            dialog.show()
        }

        binding.playingPower.setImageResource(res)

        binding.playingSeekbar.max = MusicPlayerRemote.getSongDurationMillis()
        binding.playingSeekbar.progress = MusicPlayerRemote.getSongProgressMillis().toInt()

        binding.playingQueue.setOnClickListener {
            startActivity(Intent(this@PlayerActivity, PlayingQueueActivity::class.java))
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        }
    }

    private fun displaySelectedOption(selected: LinearLayout, unselected: List<LinearLayout>) {
        selected.setBackgroundColor(resources.getColor(R.color.selected_0_8))
        unselected.onEach {
            it.setBackgroundColor(resources.getColor(R.color.transparent))
        }
    }

    override fun onStart() {
        super.onStart()
        val intentFilter = IntentFilter()
        intentFilter.addAction(
            MusicService.PLAY_STATE_CHANGED
        )
        intentFilter.addAction(
            MusicService.META_CHANGED
        )
        intentFilter.addAction(
            MusicService.NEW_SONG_CHANGED
        )
        intentFilter.addAction(
            ACTION_UPDATE_DATA_PLAYLIST
        )
        intentFilter.addAction(
            ACTION_FINISH_ALL_DELETE
        )
        intentFilter.addAction(
            MusicService.ACTION_UPDATE_SLEEP_TIMER
        )
        intentFilter.addAction(
            MusicService.ACTION_PLAYBACK_ERROR
        )
        intentFilter.addAction(
            com.example.service.utils.Utils.ACTION_FINISH_ONE_DELETE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(broadcastPlayerMusic, intentFilter, Context.RECEIVER_EXPORTED)
        } else {
            ContextCompat.registerReceiver(
                this,
                broadcastPlayerMusic,
                intentFilter,
                ContextCompat.RECEIVER_EXPORTED
            )

        }
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(broadcastPlayerMusic)
        } catch (e: IllegalArgumentException) {
            Log.w("PlayerActivity", "Receiver not registered", e)
        }

        if (::externalPlayer.isInitialized) {
            externalPlayer.release()
        }
    }

    private fun updateUI() {
        binding.apply {
            if (MusicPlayerRemote.timeLeft() > 0) {
                playingSleepTimer.setOnClickListener {
                    val dialog = CountDownBottomSheet(context = this@PlayerActivity)
                    dialog.show()
                }

                println("updateUI: ${MusicPlayerRemote.timeLeft()}")
                playingIcon.setImageResource(R.drawable.icon_countdown)
                playingTitle.visible()
                playingTitle.text = com.example.service.utils.Utils.getDuration(MusicPlayerRemote.timeLeft())
            } else {
                playingSleepTimer.setOnClickListener {
                    val dialog = TimeSleepBottomSheet(context = this@PlayerActivity)
                    dialog.show()
                }
                playingIcon.setImageResource(R.drawable.icon_no_countdown)
                playingTitle.gone()
            }
        }
    }

    override fun onBackPressed() {
        if(intent.getBooleanExtra("isHome", false)) {
            finish()
        } else {
            startActivity(Intent(this, MainActivity::class.java))
        }

    }

    override fun onResume() {
        super.onResume()
        val playback = MusicPlayerRemote.musicService?.playback
        if (playback != null && !playback.isPlaying) {
            playback.play()
        }
        setUpPlayer()
        val resRepeat = when (MusicPlayerRemote.getRepeatMode()) {
            REPEAT_MODE_ALL -> R.drawable.icon_all_duplicate_white
            REPEAT_MODE_THIS -> R.drawable.icon_one_duplicate_white
            else -> {
                checkShuffle()
            }
        }
        binding.playingShuffle.setImageResource(resRepeat)
        println("RemoteConfig.REMOTE_ADS_PLAY_SONG_070625: ${RemoteConfig.REMOTE_ADS_PLAY_SONG_070625}")
        if(RemoteConfig.REMOTE_ADS_PLAY_SONG_070625 != "0" && !AppOpenManager.getInstance().isDismiss) {
            when(RemoteConfig.REMOTE_ADS_PLAY_SONG_070625) {
                "1" ->  {
                    AdsManager.showAdBanner(this@PlayerActivity, AdsManager.BANNER_PLAY_SONG, binding.frBanner, binding.view) {}
                }

                "2" -> {
                    AdsManager.showAdBannerCollapsible(this@PlayerActivity, AdsManager.BANNER_COLLAP_PLAY_SONG, binding.frBanner, binding.view, true)
                }

                "3" -> {
                    AdsManager.loadAndShowNativeCollapsible(this, AdsManager.NATIVE_COLLAP_PLAY_SONG, binding.frBanner, true) {

                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::externalPlayer.isInitialized) {
            externalPlayer.release()
        }
    }

    companion object {
        const val PLAY_SPEED = "PLAY_SPEED"
    }
}