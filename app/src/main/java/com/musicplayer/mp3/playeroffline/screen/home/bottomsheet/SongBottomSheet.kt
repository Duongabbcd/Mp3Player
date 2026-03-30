package com.musicplayer.mp3.playeroffline.screen.home.bottomsheet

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
import androidx.core.view.isVisible
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseBottomSheetDialog
import com.musicplayer.mp3.playeroffline.databinding.BottomSheetMoreBinding
import com.musicplayer.mp3.playeroffline.utils.Constant
import com.musicplayer.mp3.playeroffline.utils.Utils
import com.example.service.model.Audio
import com.example.service.utils.PlaylistUtils
import com.musicplayer.mp3.playeroffline.screen.detail.bottomsheet.DeleteSongBottomSheet
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SongBottomSheet (private val context: Context, private val onDisableAdsListener: () -> Unit ) :
    BaseBottomSheetDialog<BottomSheetMoreBinding>(context) {

       private  var song: Audio = Audio.EMPTY_SONG

    fun setAudio(currentAudio: Audio, isAlbumMode: Boolean = false) {
        song = currentAudio
        binding.apply {
            CoroutineScope(Dispatchers.IO).launch {
                updateFavourite(song)
            }

            val string =
                song.mediaObject?.path?.let { it.substring(it.lastIndexOf('/') + 1, it.length) }
            val songTitle = song.mediaObject?.title
            val songPath = song.mediaObject?.path
            val title = if (songTitle.isNullOrEmpty()) string else songTitle

            val songArt =
                Utils.getAlbumArt(context,song.mediaObject?.path ?: "")


            if (songArt != null) {
                binding.songAvatar.setImageBitmap(songArt)
            } else {
                binding.songAvatar.setImageResource(R.drawable.app_logo)
            }

            binding.deleteFromDevice.isVisible = !isAlbumMode

            binding.numberSong.text =
                if (song.artistName.isEmpty() || !song.artistName[0].isLetter() || song.artistName.contains(
                        Constant.UNKNOWN_STRING,
                        true
                    )
                ) context.resources.getString(R.string.unknown_artist) else song.artistName


            binding.songName.text = title

            songFavourite.setOnClickListener {
                CoroutineScope(Dispatchers.IO).launch {
                    val isFavourite = PlaylistUtils.getInstance(context)
                        ?.checkIsFavourite(song)
                    if (isFavourite == true) {
                        PlaylistUtils.getInstance(context)
                            ?.removeFromFavourite(song)
                    } else {
                        PlaylistUtils.getInstance(context)?.addToFavourite(song)
                    }
                    updateFavourite(song)
                    context.sendBroadcast(Intent(com.example.service.utils.Utils.ACTION_FINISH_DOWNLOAD))
                }
            }

            deleteFromDevice.setOnClickListener {
                val deleteDialog = DeleteSongBottomSheet(context)
                deleteDialog.deleteAudioFromDevice(song)
                deleteDialog.show()
                dismiss()
            }

            ringTone.setOnClickListener {
                val path = song.mediaObject?.path ?: return@setOnClickListener
                onDisableAdsListener()
                if (path.startsWith("content://")) {
                    val uri = Uri.parse(path)
                    checkAndSetRingtoneFromContentUri(context, uri)
                } else {
                    val file = File(path)
                    checkAndSetRingtone(context, file)
                }
            }

            share.setOnClickListener {
                onDisableAdsListener()
                com.example.service.utils.Utils.shareVideoOrAudio(context, songTitle, songPath)
                dismiss()
            }
        }
    }

    override fun getViewBinding(): BottomSheetMoreBinding {
        println("currentAudio: $song")
        return BottomSheetMoreBinding.inflate(layoutInflater)
    }

    override fun initViews() {
        setContentView(binding.root)
    }

    private fun checkAndSetRingtone(context: Context, audioFile: File) {
        if (!Settings.System.canWrite(context)) {
            // Ask for WRITE_SETTINGS permission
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
        if (!Settings.System.canWrite(context)) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return
        }

        // Ensure the file is an MP3
        if (!sourceFile.exists() || !sourceFile.name.endsWith(".mp3", true)) {
            Toast.makeText(context, "Invalid MP3 file", Toast.LENGTH_SHORT).show()
            return
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, sourceFile.nameWithoutExtension)
            put(MediaStore.MediaColumns.MIME_TYPE, "audio/mpeg") // ✅ Correct MIME type
            put(MediaStore.Audio.Media.IS_RINGTONE, true)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES)
        }

        val audioCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val resolver = context.contentResolver
        var newUri: Uri? = null

        try {
            newUri = resolver.insert(audioCollection, values)

            if (newUri == null) {
                Toast.makeText(context, "Failed to insert into MediaStore", Toast.LENGTH_SHORT).show()
                return
            }

            resolver.openOutputStream(newUri)?.use { outputStream ->
                sourceFile.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            }

            // Now set as default ringtone
            RingtoneManager.setActualDefaultRingtoneUri(
                context,
                RingtoneManager.TYPE_RINGTONE,
                newUri
            )

            Toast.makeText(context, "Ringtone set successfully!", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Log.e("Ringtone", "Failed to set ringtone", e)
            Toast.makeText(context, "Error setting ringtone: ${e.localizedMessage}", Toast.LENGTH_LONG).show()

            // Optional: Clean up if write partially succeeded
            newUri?.let {
                resolver.delete(it, null, null)
            }
        }
    }

    private fun checkAndSetRingtoneFromContentUri(context: Context, uri: Uri) {
        try {
            val fileName = getFileNameFromUri(context, uri) ?: "temp_ringtone.mp3"
            val tempFile = File(context.cacheDir, fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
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
            if (cursor.moveToFirst() && nameIndex != -1) {
                cursor.getString(nameIndex)
            } else null
        } ?: uri.lastPathSegment
    }


    private suspend fun updateFavourite(data: Audio) {
        try {
            val isFavourite = PlaylistUtils.getInstance(context)?.checkIsFavourite(data) ?: false
            withContext(Dispatchers.Main) {
                if (isFavourite) {
                    binding.songFavourite.setImageResource(R.drawable.icon_favourite)
                } else {
                    binding.songFavourite.setImageResource(R.drawable.icon_unfavourite)

                }
            }
        } catch( e: Exception) {
            e.printStackTrace()
        }

    }


}

interface BottomSheetActionListener {
    fun onItemAction()
}