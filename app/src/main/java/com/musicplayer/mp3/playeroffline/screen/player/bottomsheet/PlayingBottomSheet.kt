package com.musicplayer.mp3.playeroffline.screen.player.bottomsheet

import android.app.AlertDialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseBottomSheetDialog
import com.musicplayer.mp3.playeroffline.databinding.BottomSheetPlayingBinding
import com.musicplayer.mp3.playeroffline.screen.home.dialog.DeleteSongDialog
import com.musicplayer.mp3.playeroffline.screen.player.PlayingArtistActivity
import com.musicplayer.mp3.playeroffline.utils.Constant
import com.musicplayer.mp3.playeroffline.utils.Utils
import com.example.service.model.Artist
import com.example.service.model.Audio
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.SongLoader
import com.example.service.utils.MDManager
import com.example.service.utils.PlaylistUtils
import com.musicplayer.mp3.playeroffline.screen.playlist.PlaylistActivity.Companion.ACTION_UPDATE_DATA_PLAYLIST
import com.musicplayer.mp3.playeroffline.utils.Utils.hideKeyboardAndShowBottomSheet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PlayingBottomSheet(private val context: Context, private val onDisableAdListener: () -> Unit) :
    BaseBottomSheetDialog<BottomSheetPlayingBinding>(context) {

    private var song: Audio = Audio.EMPTY_SONG
    private var listArtist: List<Artist>? = null

    override fun getViewBinding(): BottomSheetPlayingBinding {
        return BottomSheetPlayingBinding.inflate(layoutInflater)
    }

    override fun initViews() {
        setContentView(binding.root)
    }

    fun setPlayingAudio(currentAudio: Audio) {
        song = currentAudio
        binding.apply {
            CoroutineScope(Dispatchers.IO).launch {
                updateFavourite(song)
                listArtist = SongLoader.getArtistLocal(context) // ✅ suspend function safely called
            }

            val string = song.mediaObject?.path?.substringAfterLast('/') ?: ""
            val songTitle = song.mediaObject?.title
            val songPath = song.mediaObject?.path
            val title = if (songTitle.isNullOrEmpty()) string else songTitle

            val songArt = Utils.getAlbumArt(context, song.mediaObject?.path ?: "")
            if (songArt != null) {
                songAvatar.setImageBitmap(songArt)
            } else {
                songAvatar.setImageResource(R.drawable.app_logo)
            }

            numberSong.text = if (song.artistName.isBlank() || !song.artistName.firstOrNull()?.isLetter()!! || song.artistName.contains(Constant.UNKNOWN_STRING, true)
            ) {
                context.getString(R.string.unknown_artist)
            } else {
                song.artistName
            }

            songName.text = title

            songFavourite.setOnClickListener {
                CoroutineScope(Dispatchers.IO).launch {
                    val isFavourite = PlaylistUtils.getInstance(context)?.checkIsFavourite(song)
                    if (isFavourite == true) {
                        PlaylistUtils.getInstance(context)?.removeFromFavourite(song)
                    } else {
                        PlaylistUtils.getInstance(context)?.addToFavourite(song)
                    }
                    updateFavourite(song)
                    context.sendBroadcast(Intent(ACTION_UPDATE_DATA_PLAYLIST))
                }
            }

            delete.setOnClickListener {
                val deleteDialog = DeleteSongDialog(context)
                deleteDialog.deleteAudioFromDevice(song)
                deleteDialog.show()
                dismiss()
            }

            ringTone.setOnClickListener {
                val path = song.mediaObject?.path ?: return@setOnClickListener
                onDisableAdListener()
                if (path.startsWith("content://")) {
                    checkAndSetRingtoneFromContentUri(context, Uri.parse(path))
                } else {
                    checkAndSetRingtone(context, File(path))
                }
            }

            share.setOnClickListener {
                onDisableAdListener()
                com.example.service.utils.Utils.shareVideoOrAudio(context, songTitle, songPath)
                dismiss()
            }

            checkArtist.setOnClickListener {
                CoroutineScope(Dispatchers.Main).launch {
                    if (listArtist == null) {
                        Toast.makeText(context, "Please wait, loading artist info...", Toast.LENGTH_SHORT).show()
                        return@launch
                    }

                    val artistOfSong = listArtist?.filter { it.nameArtist == currentAudio.artistName }.orEmpty()
                    if (artistOfSong.isEmpty()) {
                        MDManager.getInstance(context)
                            ?.showMessage(context, "Cannot find the artist of this song!")
                    } else {
                        val intent = Intent(context, PlayingArtistActivity::class.java)
                        PlayingArtistActivity.artist = artistOfSong.first()
                        context.startActivity(intent)
                    }
                }
            }

            speed.setOnClickListener {
                context.hideKeyboardAndShowBottomSheet(binding.root) {
                    val dialog = SpeedBottomSheet(context) { result ->
                        MusicPlayerRemote.setSpeed(context, result)
                        MusicPlayerRemote.getSettingSpeed(result)
                    }
                    dialog.show()
                    dismiss()
                }
            }

            playlist.setOnClickListener {
                if (song != Audio.EMPTY_SONG) {
                    context.hideKeyboardAndShowBottomSheet(binding.root) {
                        val addPlaylistBottomSheet = AddPlaylistBottomSheet(context)
                        addPlaylistBottomSheet.setData(song)
                        addPlaylistBottomSheet.show()
                    }
                }
            }
        }
    }

    private suspend fun updateFavourite(data: Audio) {
        val isFavourite = PlaylistUtils.getInstance(context)?.checkIsFavourite(data) ?: false
        withContext(Dispatchers.Main) {
            binding.songFavourite.setImageResource(
                if (isFavourite) R.drawable.icon_favourite
                else R.drawable.icon_unfavourite
            )
        }
    }

    private fun checkAndSetRingtoneFromContentUri(context: Context, uri: Uri) {
        try {
            val fileName = getFileNameFromUri(context, uri) ?: "temp_ringtone.mp3"
            val tempFile = File(context.cacheDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            }
            checkAndSetRingtone(context, tempFile)
        } catch (e: Exception) {
            Log.e("Ringtone", "Failed to set ringtone from content URI", e)
            Toast.makeText(context, "Failed to set ringtone", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getFileNameFromUri(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIndex != -1) cursor.getString(nameIndex) else null
        } ?: uri.lastPathSegment
    }

    private fun checkAndSetRingtone(context: Context, audioFile: File) {
        if (!Settings.System.canWrite(context)) {
            AlertDialog.Builder(context)
                .setTitle("Permission Required")
                .setMessage("Please allow the app to modify system settings to set the ringtone.")
                .setPositiveButton("Allow") { _, _ ->
                    val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                .setNegativeButton("Cancel", null)
                .show()
        } else {
            setAsRingtoneScoped(context, audioFile)
        }
    }

    private fun setAsRingtoneScoped(context: Context, sourceFile: File) {
        if (!sourceFile.exists() || !sourceFile.name.endsWith(".mp3", true)) {
            Toast.makeText(context, "Invalid MP3 file", Toast.LENGTH_SHORT).show()
            return
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, sourceFile.nameWithoutExtension)
            put(MediaStore.MediaColumns.MIME_TYPE, "audio/mpeg")
            put(MediaStore.Audio.Media.IS_RINGTONE, true)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES)
        }

        val resolver = context.contentResolver
        val audioCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        var newUri: Uri? = null
        try {
            newUri = resolver.insert(audioCollection, values)
            if (newUri == null) {
                Toast.makeText(context, "Failed to insert into MediaStore", Toast.LENGTH_SHORT).show()
                return
            }

            resolver.openOutputStream(newUri)?.use { output ->
                sourceFile.inputStream().use { input -> input.copyTo(output) }
            }

            RingtoneManager.setActualDefaultRingtoneUri(
                context,
                RingtoneManager.TYPE_RINGTONE,
                newUri
            )

            Toast.makeText(context, "Ringtone set successfully!", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Log.e("Ringtone", "Failed to set ringtone", e)
            Toast.makeText(context, "Error setting ringtone: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            newUri?.let { resolver.delete(it, null, null) }
        }
    }
}
