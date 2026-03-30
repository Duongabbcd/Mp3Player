package com.musicplayer.mp3.playeroffline.screen.playing_queue

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.SeekBar.OnSeekBarChangeListener
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.admob.max.dktlibrary.AppOpenManager
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivityPlayingQueueBinding
import com.musicplayer.mp3.playeroffline.screen.playing_queue.adapter.PlayingQueueAdapter
import com.musicplayer.mp3.playeroffline.utils.Utils.setOnSWipeListener
import com.musicplayer.mp3.playeroffline.viewmodel.MainViewModel
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.MusicService
import com.example.service.service.MusicService.Companion.REPEAT_MODE_ALL
import com.example.service.service.MusicService.Companion.REPEAT_MODE_NONE
import com.example.service.service.MusicService.Companion.REPEAT_MODE_THIS
import com.example.service.service.MusicService.Companion.SHUFFLE_MODE_SHUFFLE
import com.example.service.utils.Utils
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@AndroidEntryPoint
class PlayingQueueActivity  : BaseActivity<ActivityPlayingQueueBinding>(ActivityPlayingQueueBinding::inflate){
    private val playingAdapter = PlayingQueueAdapter {
        AppOpenManager.getInstance().disableAppResumeWithActivity(PlayingQueueActivity::class.java)
    }
    private val mainViewModel: MainViewModel by viewModels()


    private val broadcastChange = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent) {
            val action = intent.action
            println("onReceive: $action")
            if (action == MusicService.PLAY_STATE_CHANGED.replace(
                    MusicService.MUSIC_PLAYER_PACKAGE_NAME, MusicService.MUSIC_PACKAGE_NAME
                ) || action == Utils.ACTION_FINISH_DOWNLOAD
            ) {
                reloadData()
                mainViewModel.getCurrentSong()
            }
        }
    }


    private fun reloadData() {
        CoroutineScope(Dispatchers.IO).launch {
            val listSong = MusicPlayerRemote.getPlayingQueue()

            if (listSong.isEmpty()) return@launch

            // Make a copy that won't change even if another thread modifies listDataSong later
            val copiedList = listSong.toList()  // immutable copy


            withContext(Dispatchers.Main) {
                binding.playlistTitle.text = "(${copiedList.size}) song"
                binding.allSongs.adapter = playingAdapter
                playingAdapter.updateData(copiedList)
                controlNormalSong()
                mainViewModel.currentPlayingSong.observe(this@PlayingQueueActivity) { item ->
                    playingAdapter.updateSelectSong(item)
                    val index = listSong.indexOf(item)
                    binding.allSongs.scrollToPosition(index)

                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mainViewModel.getCurrentSong()
        val scope = CoroutineScope(Dispatchers.Main)
        if (Intent.ACTION_VIEW != intent.action) {
            scope.launch {
                while (isActive) {
                    val progress = MusicPlayerRemote.getSongProgressMillis()
                    val max = MusicPlayerRemote.getSongDurationMillis()
                    binding.currentTime.text =
                        com.musicplayer.mp3.playeroffline.utils.Utils.formatDuration(progress)
                    binding.totalTime.text =
                        com.musicplayer.mp3.playeroffline.utils.Utils.formatDuration(max.toLong())
                    binding.playingSeekbar.progress =
                        MusicPlayerRemote.getSongProgressMillis().toInt()
                    delay(100)
                }
            }
        }

        binding.backBtn.setOnClickListener {
            finish()
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        }

        reloadData()

        val currentSong = MusicPlayerRemote.getCurrentSong()
        val itemTouchHelper = ItemTouchHelper(DragManageAdapter(playingAdapter))
        itemTouchHelper.attachToRecyclerView(binding.allSongs)

        val layoutManager = LinearLayoutManager(this)
        val currentSongIndex =
            MusicPlayerRemote.getPlayingQueue().indexOf(currentSong)
        layoutManager.scrollToPositionWithOffset(currentSongIndex, 0)

        binding.allSongs.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                val customLayoutManager = recyclerView.layoutManager as LinearLayoutManager
                val firstVisibleItemPosition = customLayoutManager.findFirstVisibleItemPosition()
                val lastVisibleItemPosition = customLayoutManager.findLastVisibleItemPosition()
                playingAdapter.lastVisibleItemPosition = lastVisibleItemPosition

                binding.scrollToTop.isVisible =
                    firstVisibleItemPosition > 0 && recyclerView.scrollState == RecyclerView.SCROLL_STATE_DRAGGING
            }
        })

        binding.scrollToTop.setOnClickListener {
            binding.allSongs.smoothScrollToPosition(0)
        }

        binding.root.setOnSWipeListener(this)
        binding.root.setOnClickListener {

        }

        binding.playingSeekbar.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {

            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                MusicPlayerRemote.seekTo(seekBar?.progress ?: 0)
            }

        })

        controlNormalSong()
        binding.playingPower.setOnClickListener {
            if (MusicPlayerRemote.isPlaying()) {
                MusicPlayerRemote.pauseSong()
                binding.playingPower.setImageResource(R.drawable.icon_play)
            } else {
                MusicPlayerRemote.resumePlaying()
                binding.playingPower.setImageResource(R.drawable.icon_pause)
            }
        }

        binding.playingNext.setOnClickListener {
            MusicPlayerRemote.playNextSong()
        }

        binding.playingPrevious.setOnClickListener {
            MusicPlayerRemote.playPreviousSong()
        }

        binding.playingShuffle2.setOnClickListener {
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
                            MusicPlayerRemote.toggleShuffleMode(SHUFFLE_MODE_SHUFFLE)
                            MusicPlayerRemote.cycleRepeatMode(REPEAT_MODE_NONE)

                            val x: ArrayList<Any> = MusicPlayerRemote.getPlayingQueue().also {
                                println("displaySummaryPlayingQueue: ${it.first()}")
                            }

                            playingAdapter.updateData(x)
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

            binding.playingShuffle2.setImageResource(resourceRepeat)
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

    private fun displaySelectedOption(selected: LinearLayout, unselected: List<LinearLayout>) {
        selected.setBackgroundColor(resources.getColor(R.color.selected_0_8))
        unselected.onEach {
            it.setBackgroundColor(resources.getColor(R.color.transparent))
        }
    }



    private fun controlNormalSong() {
        val currentAudio = MusicPlayerRemote.getCurrentSong()
        MusicPlayerRemote.setCurrentAudio(currentAudio)


        val res = if (MusicPlayerRemote.isPlaying()) {
            R.drawable.icon_pause
        } else {
            R.drawable.icon_play
        }

        binding.playingPower.setImageResource(res)

        binding.playingSeekbar.max = MusicPlayerRemote.getSongDurationMillis()
        binding.playingSeekbar.progress = MusicPlayerRemote.getSongProgressMillis().toInt()

    }

    override fun onBackPressed() {
        finish()
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
    }

    inner class DragManageAdapter(
        private val adapter: RecyclerView.Adapter<RecyclerView.ViewHolder>
    ) : ItemTouchHelper.Callback() {
        override fun getMovementFlags(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder
        ): Int {
            //Allow drag upward or downward
            val dragFlags = ItemTouchHelper.UP or ItemTouchHelper.DOWN
            return makeMovementFlags(dragFlags, 0)
        }

        override fun onMove(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder
        ): Boolean {
            val fromPosition = viewHolder.adapterPosition
            val toPosition = target.adapterPosition
            println("fromPosition: $fromPosition and $toPosition" )
            adapter.notifyItemMoved(fromPosition, toPosition)
            MusicPlayerRemote.moveSong(fromPosition, toPosition)
            return true
        }

        override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            super.clearView(recyclerView, viewHolder)
            try {
                if (!recyclerView.isComputingLayout && !recyclerView.isAnimating) {
                    playingAdapter.updateData(MusicPlayerRemote.getPlayingQueue())
                }
            } catch (ex: Exception) {
                ex.printStackTrace()
            }
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {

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

    override fun onResume() {
        super.onResume()
        AppOpenManager.getInstance().enableAppResumeWithActivity(PlayingQueueActivity::class.java)
        println("onCreate 123: ${MusicPlayerRemote.getRepeatMode()}")
        val resRepeat = when (MusicPlayerRemote.getRepeatMode()) {
            REPEAT_MODE_ALL -> R.drawable.icon_all_duplicate_white
            REPEAT_MODE_THIS -> R.drawable.icon_one_duplicate_white
            else -> {
                checkShuffle()
            }
        }
        binding.playingShuffle2.setImageResource(resRepeat)
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(broadcastChange)
    }
}