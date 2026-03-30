package com.musicplayer.mp3.playeroffline.base

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentTransaction
import androidx.viewbinding.ViewBinding
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity
import com.musicplayer.mp3.playeroffline.screen.player.PlayerActivity
import com.musicplayer.mp3.playeroffline.utils.Common
import com.musicplayer.mp3.playeroffline.utils.Constant
import com.example.service.model.Audio
import com.example.service.model.Playlist
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.MusicService
import com.example.service.service.SongLoader
import com.example.service.utils.MusicUtil
import com.example.service.utils.PlaylistUtils
import com.example.service.utils.RemoveOrRenameFile
import com.example.service.utils.Utils
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

typealias Inflate<T> = (LayoutInflater) -> T

abstract class BaseActivity<T : ViewBinding>(private val inflater: Inflate<T>) :
    AppCompatActivity() {
    protected val binding: T by lazy { inflater(layoutInflater) }
    val removeOrRenameFile = RemoveOrRenameFile()
    private var pendingDeleteId: Int? = null

    val deleteResultLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            sendBroadcast(Intent(Constant.ACTION_FINISH_DOWNLOAD))
            if (result.resultCode == RESULT_OK) {
                val totalSong = MusicPlayerRemote.getPlayingQueue().size
                MusicPlayerRemote.checkAfterDeletePlaying()
                removeAudioNotExist(this)
                isDisabled = true
                setUpMiniPlayer()
                if(totalSong == 1) {
                    sendBroadcast(Intent(Utils.ACTION_FINISH_ONE_DELETE))
                } else {
                    sendBroadcast(Intent(Utils.ACTION_FINISH_DELETE))
                }

            }
        }

    private lateinit var progressBar: ProgressBar

    private var totalSeconds = 0
    private var currentSecond = 0L
    private var isPlaying = false

    private var progressJob: Job? = null

    private var previousAudio : Audio = Audio.EMPTY_SONG


    private val broadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action
            when (action) {
                MusicService.META_CHANGED, MusicService.PLAY_STATE_CHANGED  -> {
                    setUpMiniPlayer()
                }

                ACTION_RECREATE -> {
                    MainActivity.isChangeTheme = false
                    recreate()
                }

                ACTION_DELETE_FILE -> {
                    try {
                        CoroutineScope(Dispatchers.IO). launch {
                            val path = intent.getStringExtra(KEY_ID_SONG)
                            val deletedAudio = SongLoader.getAllSongs(this@BaseActivity)
                                .find { it.mediaObject!!.path == path }
                            val id = deletedAudio?.mediaObject?.id?.toIntOrNull() ?: return@launch
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val pendingIntent = MediaStore.createDeleteRequest(
                                    contentResolver, mutableListOf(MusicUtil.getSongFileUri(id))
                                )
                                pendingDeleteId = id
                                deleteResultLauncher.launch(
                                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                                )
                            } else {
                                val playingQueue = MusicPlayerRemote.getPlayingQueue().size
                                removeOrRenameFile.deleteAudio(this@BaseActivity, id)
                                MusicPlayerRemote.checkAfterDeletePlaying()
                                removeAudioNotExist(this@BaseActivity).also {
                                   if(playingQueue == 1) {
                                       sendBroadcast(Intent(Utils.ACTION_FINISH_ONE_DELETE))
                                   } else {
                                       sendBroadcast(Intent(Utils.ACTION_FINISH_ALL_DELETE))
                                   }
                                }
                            }
                            sendBroadcast(Intent(Utils.ACTION_FINISH_DOWNLOAD))
                        }

                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                ACTION_RENAME_FILE -> {
                    val id = intent.getIntExtra(KEY_ID_SONG, 0)
                    val pathSong = intent.getStringExtra(KEY_PATH_SONG) ?: ""
                    val newName = intent.getStringExtra(KEY_NAME_SONG) ?: ""
                    removeOrRenameFile.renameAudio(this@BaseActivity, id, pathSong, newName)
                }
            }

        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        val isDarkMode = true
        val flag: Int
        println("isDarkMode $isDarkMode and ${Common.getPreLanguage(this)}")
        Common.setLocale(this@BaseActivity, Common.getPreLanguage(this))
        if (isDarkMode) {
            setTheme(R.style.MusicPlayerTheme)
            flag =
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } else {
            setTheme(R.style.MusicPlayerTheme)
            flag =
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        super.onCreate(savedInstanceState)

        window.decorView.systemUiVisibility = flag

        window.decorView.setOnSystemUiVisibilityChangeListener { visibility ->
            if ((visibility and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION) == 0) {
                CoroutineScope(Dispatchers.Main).launch {
                    delay(1000)
                    window.decorView.systemUiVisibility = (
                            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            )

                    val isInDarkMode = true
                    val fl = if (isInDarkMode) {
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    } else {
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    }
                    window.decorView.systemUiVisibility = fl
                }
            }
        }

        window.navigationBarColor = Color.TRANSPARENT
        window.statusBarColor = Color.TRANSPARENT
        setContentView(binding.root)
    }

    override fun onResume() {
        super.onResume()
        setUpMiniPlayer()
    }

    override fun onStart() {
        super.onStart()
        val intentFilter = IntentFilter()

        intentFilter.addAction(MusicService.PLAY_STATE_CHANGED)
        intentFilter.addAction(ACTION_DELETE_FILE)
        intentFilter.addAction(ACTION_RECREATE)
        intentFilter.addAction(ACTION_RENAME_FILE)
        intentFilter.addAction(MusicService.META_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(
                broadcastReceiver, intentFilter, RECEIVER_EXPORTED
            )
        } else {
            ContextCompat.registerReceiver(
                this,
                broadcastReceiver,
                intentFilter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(broadcastReceiver)
    }

    protected open fun setUpMiniPlayer() {
        val currentSong = MusicPlayerRemote.getCurrentSong()
        println("setUpMiniPlayer: $currentSong")
        try {
            val imageSongAvt = findViewById<ImageView>(R.id.miniAvatar)
            val imagePlayPause = findViewById<ImageView>(R.id.miniPlayBtn)
            val textSongTitle = findViewById<TextView>(R.id.miniSongName)
            val textArtist = findViewById<TextView>(R.id.miniArtist)
            val nextButton = findViewById<ImageView>(R.id.miniNextBtn)
            val prevButton = findViewById<ImageView>(R.id.miniPrevBtn)
            val layoutMiniPlayer = findViewById<ConstraintLayout>(R.id.layout_mini_player)
            progressBar = findViewById(R.id.progress)
            val songArt =
                com.musicplayer.mp3.playeroffline.utils.Utils.getAlbumArtBitmap(this, Uri.parse(currentSong.mediaObject?.path) )
            println("currentAudio: $songArt")
            if (songArt != null) {
                imageSongAvt.setImageBitmap(songArt)
            } else {
                imageSongAvt.setImageResource(R.drawable.icon_avt_song)
            }


            // Only show mini player if there is a valid song and the queue is not empty
            if (currentSong == Audio.EMPTY_SONG || MusicPlayerRemote.getPlayingQueue().isEmpty()) {
                layoutMiniPlayer.gone()
                return
            }
            layoutMiniPlayer.visible()

            val res: Int
            if (MusicPlayerRemote.isPlaying()) {
                res = R.drawable.icon_mini_pause
            } else {
                res = R.drawable.icon_mini_play
                pauseProgress()
            }
            imagePlayPause.setImageResource(res)

            if(previousAudio != currentSong) {
                previousAudio = currentSong
                val songArt =
                    com.musicplayer.mp3.playeroffline.utils.Utils.getAlbumArtBitmap(this, Uri.parse(currentSong.mediaObject?.path) )
                println("currentAudio: $songArt")
                if (songArt != null) {
                    imageSongAvt.setImageBitmap(songArt)
                } else {
                    imageSongAvt.setImageResource(R.drawable.icon_avt_song)
                }
            }
            val check = fileExists(this@BaseActivity, Uri.parse(currentSong.mediaObject?.path))
            println("getCurrentSong 123: $check")
            releaseTheService(check)
            findViewById<View>(R.id.layout_mini_player).isVisible = true

            totalSeconds = MusicPlayerRemote.getSongDurationMillis()
            progressBar.max = totalSeconds

            startOrResumeProgress()

            val artist = if (!currentSong.artistName[0].isLetter() || currentSong.artistName.contains(
                    Constant.UNKNOWN_STRING,
                    true
                )
            ) this.resources.getString(R.string.unknown_artist) else currentSong.artistName

            println("Song name: ${currentSong.mediaObject?.title} and $artist")
            textSongTitle.text =
                currentSong.mediaObject?.title ?: resources.getString(R.string.unknown_artist)
            textSongTitle.isSelected = true
            textArtist.text = artist

            imagePlayPause.setOnClickListener {
                if (MusicPlayerRemote.isPlaying()) {
                    MusicPlayerRemote.pauseSong()
                } else {
                    MusicPlayerRemote.resumePlaying()
                }
                setUpMiniPlayer()
            }
            layoutMiniPlayer.setOnSWipeListener(this@BaseActivity)

            layoutMiniPlayer.setOnClickListener {
                startActivity(Intent(this@BaseActivity, PlayerActivity::class.java))
                overridePendingTransition(R.anim.enter_from_bot, R.anim.fade_out)
            }

            nextButton.setOnClickListener {
                MusicPlayerRemote.playNextSong()
            }
            prevButton.setOnClickListener {
                MusicPlayerRemote.playPreviousSong()
            }
        } catch (e: Exception) {
            Log.e("BaseActivity", "exception: $e")
        }
    }

    private fun releaseTheService(check: Boolean) {

        if (!check) {
            println("=== FILE DOES NOT EXIST - STARTING AGGRESSIVE STOP ===")
            try {
                // First pause the playback
                if (MusicPlayerRemote.isPlaying()) {
                    MusicPlayerRemote.pauseSong()
                }

                // Clear the queue to stop any further playback
                MusicPlayerRemote.clearQueue()
                // Force stop the ExoPlayer directly if service is available
                if (MusicPlayerRemote.musicService != null) {
                    try {
                        val playback = MusicPlayerRemote.musicService?.playback
                        if (playback != null) {
                            println("✓ ExoPlayer found, attempting to stop")
                            playback.stop()
                            playback.release()

                            // Force set playback to null
                            try {
                                val field = MusicPlayerRemote.musicService?.javaClass?.getDeclaredField("playback")
                                field?.isAccessible = true
                                field?.set(MusicPlayerRemote.musicService, null)
                                println("✓ Forced playback field to null")
                            } catch (e: Exception) {
                                println("✗ Could not force playback to null: ${e.message}")
                            }
                        } else {
                            println("✗ ExoPlayer is null")
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }

                    // Then release resources
                    MusicPlayerRemote.releaseResource()
                    println("✓ releaseResource called successfully")
                } else {
                    println("✗ musicService is null, cannot call releaseResource")
                }

                // Always send quit intent to ensure service stops completely
                val intent = Intent(this@BaseActivity, MusicService::class.java)
                intent.action = MusicService.ACTION_QUIT
                startService(intent)

                // Also try to stop the service completely
                try {
                    stopService(Intent(this@BaseActivity, MusicService::class.java))
                    println("✓ Called stopService")
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                // Force kill the service process
                try {
                    val am = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                    val runningServices = am.getRunningServices(Integer.MAX_VALUE)
                    for (service in runningServices) {
                        if (service.service.className.contains("MusicService")) {
                            am.killBackgroundProcesses(service.service.packageName)
                            break
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                // Nuclear option: Unbind from service completely
                try {
                    // Find the service token and unbind
                    val field = MusicPlayerRemote::class.java.getDeclaredField("mConnectionMap")
                    field.isAccessible = true
                    val connectionMap = field.get(MusicPlayerRemote) as? java.util.WeakHashMap<*, *>
                    if (connectionMap != null) {
                        connectionMap.clear()
                        println("✓ Cleared service connection map")
                    }

                    // Force set musicService to null
                    val musicServiceField = MusicPlayerRemote::class.java.getDeclaredField("musicService")
                    musicServiceField.isAccessible = true
                    musicServiceField.set(MusicPlayerRemote, null)
                    println("✓ Forced musicService to null")
                } catch (e: Exception) {
                    println("✗ Error in nuclear option: ${e.message}")
                }

                // Check if there are other audio sources
                try {
                    val audioManager = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                    val isMusicActive = audioManager.isMusicActive

                    if (isMusicActive) {
                        // Try to abandon audio focus
                        audioManager.abandonAudioFocus(null)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                // Explicitly cancel the notification
                try {
                    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    notificationManager.cancel(1) // NOTIFICATION_ID = 1 from PlayingNotification
                    // Also try to cancel by tag
                    notificationManager.cancel("playing_notification", 1)
                    // Cancel all notifications from this app
                    notificationManager.cancelAll()

                    // Try to stop foreground service if it's running
                    if (MusicPlayerRemote.musicService != null) {
                        try {
                            MusicPlayerRemote.musicService?.stopForeground(true)

                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                // Add a small delay to ensure operations complete
                Handler(Looper.getMainLooper()).postDelayed({
                    println("=== CHECKING SERVICE STATUS AFTER 500MS ===")
                    // Double-check if service is stopped
                    if (MusicPlayerRemote.musicService == null) {
                        println("✓ Service successfully stopped")
                    } else {
                        println("✗ Service still running, trying one more time")
                        try {
                            stopService(Intent(this@BaseActivity, MusicService::class.java))
                            println("✓ Final stopService attempt completed")
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    // Check if still playing
                    if (MusicPlayerRemote.isPlaying()) {
                        println("✗ STILL PLAYING - This is very strange!")
                    } else {
                        println("✓ No longer playing")
                    }
                }, 500) // 500ms delay

            } catch (e: Exception) {
                e.printStackTrace()
                // Fallback: Send intent to service to quit completely
                try {
                    val intent = Intent(this@BaseActivity, MusicService::class.java)
                    intent.action = MusicService.ACTION_QUIT
                    startService(intent)
                } catch (fallbackException: Exception) {
                    e.printStackTrace()
                }
            }
            findViewById<View>(R.id.layout_mini_player).isVisible = false
            return
        }
    }

    private fun fileExists(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.close()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun startOrResumeProgress() {
        progressJob?.cancel()
        progressJob = CoroutineScope(Dispatchers.Main).launch {
            while (MusicPlayerRemote.isPlaying()) {
                val position = MusicPlayerRemote.getSongProgressMillis()
                progressBar.progress = position.toInt()
                delay(1000L)
            }
        }
    }


    private fun pauseProgress() {
        isPlaying = false

        // Cancel the job to stop progress
        progressJob?.cancel()
        progressJob = null
    }

    override fun onDestroy() {
        super.onDestroy()
        progressJob?.cancel()
    }

    class SwipeGestureListener(private val activity: Activity) :
        GestureDetector.SimpleOnGestureListener() {
        private val SWIPE_THRESHOLD = 100
        private val SWIPE_VELOCITY_THRESHOLD = 100

        override fun onFling(
            e1: MotionEvent?,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            try {
                val diffY = e2.y.minus(e1!!.y)
                val diffX = e2.x.minus(e1.x)

                if (abs(diffX) > abs(diffY)) {
                    if (abs(diffX) > SWIPE_THRESHOLD && abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                        if (diffX > 0) {
                            onSwipeRight()
                        } else {
                            onSwipeLeft()
                        }
                        return true
                    }
                } else if (abs(diffY) > SWIPE_THRESHOLD && abs(velocityY) > SWIPE_VELOCITY_THRESHOLD) {
                    if (diffY <= 0) {
                        onSwipeUp()
                    }
                    return true
                }
            } catch (ex: Exception) {
                ex.printStackTrace()
            }

            return false
        }

        private fun onSwipeUp() {
            activity.startActivity(Intent(activity, PlayerActivity::class.java))
            activity.overridePendingTransition(R.anim.enter_from_bot, R.anim.fade_out)
        }

        private fun onSwipeLeft() {
            MusicPlayerRemote.playNextSong()
        }

        private fun onSwipeRight() {
            MusicPlayerRemote.playPreviousSong()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun View.setOnSWipeListener(activity: Activity) {
        val gestureDetector = GestureDetector(activity, SwipeGestureListener(activity))
        this.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
        }
    }

    open fun openFragment(fragment: Fragment) {
        println("fragment: $fragment")
        val manager: FragmentManager = supportFragmentManager
        val transaction: FragmentTransaction = manager.beginTransaction()
        transaction.replace(R.id.frameLayout, fragment)
        transaction.addToBackStack(null)
        transaction.commit()
    }

    private fun createRotateAnimation(playingSongIcon: ImageView): ObjectAnimator {
        return ObjectAnimator.ofFloat(playingSongIcon, "rotation", 0f, 360f).apply {
            duration = 10000 //Time for each completed round.
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.RESTART
            interpolator = LinearInterpolator()
            start()
        }

    }


    companion object {
        private var isDisabled = false
        fun removeAudioNotExist(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val playLists: List<Playlist>? = PlaylistUtils.getInstance(context)?.getPlaylists()
                playLists?.forEach { playlist ->
                    var isChange = false
                    val tempTrack = playlist.tracks.toMutableList()

                    tempTrack.forEach { audio ->
                        val path = audio.mediaObject?.path ?: return@forEach
                        val exists = if (path.startsWith("content://")) {
                            try {
                                context.contentResolver.openInputStream(Uri.parse(path))?.close()
                                true
                            } catch (e: Exception) {
                                false
                            }
                        } else {
                            File(path).exists()
                        }

                        if (!exists) {
                            isChange = true
                            playlist.tracks.remove(audio)
                        }
                    }

                    if (isChange) {
                        PlaylistUtils.getInstance(context)?.savePlaylist(playlist)
                    }
                }
            }
        }


        const val ACTION_DELETE_FILE = "ACTION_DELETE_FILE"
        const val ACTION_RENAME_FILE = "ACTION_RENAME_FILE"
        const val KEY_ID_SONG = "KEY_ID_SONG"
        const val KEY_PATH_SONG = "KEY_PATH_SONG"
        const val KEY_NAME_SONG = "KEY_NAME_SONG"
        const val ACTION_RECREATE = "ACTION_RECREATE"
    }
}