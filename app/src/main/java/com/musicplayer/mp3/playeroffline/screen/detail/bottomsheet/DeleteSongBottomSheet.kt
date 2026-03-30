package com.musicplayer.mp3.playeroffline.screen.detail.bottomsheet

import android.content.Context
import android.content.Intent
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.base.BaseBottomSheetDialog
import com.musicplayer.mp3.playeroffline.databinding.BottomSheetDeleteSongBinding
import com.example.service.model.Audio
import com.example.service.model.Folder
import com.example.service.model.Playlist
import com.example.service.utils.PlaylistUtils
import com.example.service.utils.Utils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DeleteSongBottomSheet (private val context: Context) :
    BaseBottomSheetDialog<BottomSheetDeleteSongBinding>(context) {
    override fun getViewBinding(): BottomSheetDeleteSongBinding {
        return BottomSheetDeleteSongBinding.inflate(layoutInflater)
    }

    // Define a coroutine scope tied to this dialog
    private val dialogScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)


    override fun initViews() {
        setContentView(binding.root)
    }

    fun deleteAudioFromDevice(data: Any) {
        println("deleteAudioFromDevice: $data")
        val audio = data as Audio
        val title = audio.mediaObject?.title ?: ""
        binding.apply {
            deleteQuestion.text = context.resources.getString(R.string.delete_question, title)
            cancelBtn.setOnClickListener {
                dismiss()
            }

            createBtn.setOnClickListener {
                val intent = Intent(BaseActivity.ACTION_DELETE_FILE)
                intent.putExtra(BaseActivity.KEY_ID_SONG, audio.mediaObject?.path)
                context.sendBroadcast(intent)
                dismiss()
            }
        }
    }

    fun deleteAudioFromPlaylist(song: Audio, idPlaylist: Int) {
        println("deleteAudioFromPlaylist: $song")
        val title = song.mediaObject?.title.orEmpty()

        binding.apply {
            // Set cancel button listener
            cancelBtn.setOnClickListener {
                dismiss()
            }

            // Launch coroutine to load playlist and handle button actions
            dialogScope.launch {
                try {
                    val currentPlaylist = PlaylistUtils.getInstance(context)
                        ?.getPlaylistById(idPlaylist)

                    if (currentPlaylist != null) {
                        deleteQuestion.text = context.getString(
                            R.string.delete_question_1,
                            title)

                        createBtn.setOnClickListener {
                            CoroutineScope(Dispatchers.IO).launch {
                                val index = currentPlaylist.tracks.indexOf(song)
                                if (index != -1) {
                                    currentPlaylist.tracks.removeAt(index)
                                    currentPlaylist.size = currentPlaylist.tracks.sumOf { item ->
                                        item.mediaObject?.fileSize ?: 0L
                                    }
                                }

                                PlaylistUtils.getInstance(context)?.savePlaylist(currentPlaylist)
                                context.sendBroadcast(Intent(Utils.ACTION_FINISH_DOWNLOAD))

                                withContext(Dispatchers.Main) {
                                    dismiss()
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Handle error appropriately
                    e.printStackTrace()
                }
            }
        }
    }


    fun deleteAudios(songCount: Int, onClickListener: (Boolean) -> Unit) {
        println("deleteAudioFromPlaylist: $songCount")
        val title = if(songCount <= 1) {
            context.resources.getString(R.string.delete_question_4)
        } else {
            context.resources.getString(R.string.delete_question_5)
        }
        binding.apply {
            deleteQuestion.text   = title
            createBtn.setOnClickListener {
                onClickListener(true)
                dismiss()
            }

            cancelBtn.setOnClickListener {
                onClickListener(false)
                dismiss()
            }
        }

    }

    fun deletePlaylist(currentPlaylist: Playlist) {
        binding.apply {
           deleteQuestion.text = context.getString(R.string.delete_question,currentPlaylist.title)
            createBtn.setOnClickListener {
                dialogScope.launch(Dispatchers.IO) {
                    PlaylistUtils.getInstance(context)
                        ?.dropPlaylist(currentPlaylist)
                    withContext(Dispatchers.Main) {
                        context.sendBroadcast(Intent(BaseActivity.ACTION_DELETE_FILE))
                        dismiss()
                    }
                }


            }
            cancelBtn.setOnClickListener {
                dismiss()
            }
        }
    }

    fun deleteFolders(folders: List<Folder>, isConfirmation: (Boolean) -> Unit) {
        val title = if(folders.size <= 1) {
            context.getString(R.string.delete_question_6)
        } else {
            context.getString(R.string.delete_question_7)
        }
        binding.apply {
            deleteQuestion.text = title
            createBtn.setOnClickListener {
                isConfirmation(true)
                dismiss()
            }
            cancelBtn.setOnClickListener {
                isConfirmation(false)
                dismiss()
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        dialogScope.cancel() // Clean up coroutines when dialog is dismissed
    }

}