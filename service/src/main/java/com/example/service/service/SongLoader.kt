package com.example.service.service

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.service.model.Album
import com.example.service.model.Artist
import com.example.service.model.Audio
import com.example.service.model.Folder
import com.example.service.model.MediaObject
import com.example.service.utils.PreferenceUtil
import com.example.service.utils.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SongLoader {

    private const val AUDIO_SELECTION =
        MediaStore.Audio.Media.IS_MUSIC + "!= 0 AND " + MediaStore.Audio.Media.MIME_TYPE + " LIKE 'audio/%'"

    private val AUDIO_PROJECTION = arrayOf(
        MediaStore.Audio.Media._ID, // 0
        MediaStore.Audio.Media.TITLE, // 1,
        MediaStore.Audio.Media.TRACK, // 2,
        MediaStore.Audio.Media.YEAR, // 3,
        MediaStore.Audio.Media.DURATION, // 4, // 5,
        MediaStore.Audio.Media.DATE_MODIFIED, // 6,
        MediaStore.Audio.Media.ALBUM_ID, // 7,
        MediaStore.Audio.Media.ALBUM, // 8,
        MediaStore.Audio.Media.ARTIST_ID, // 9,
        MediaStore.Audio.Media.ARTIST, // 10
        MediaStore.Audio.Media.DISPLAY_NAME, // 10
        MediaStore.Audio.Media.SIZE, // 10
        MediaStore.Audio.Media.DATE_ADDED, // 10
    )
    private const val UNKNOWN = "Unknown"


    suspend fun getAllSongs(context: Context): ArrayList<Audio> = withContext(Dispatchers.IO) {
        val cursor = makeSongCursor(context, null, null)
        return@withContext getSongsFromCursor(context, cursor)
    }

    private fun getSongsFromCursor(context: Context, cursor: Cursor?): ArrayList<Audio> {
        val songs = arrayListOf<Audio>()
        println("getSongs: ${cursor == null}")
        println("getSongs: ${cursor?.moveToFirst()}")
        if (cursor != null && cursor.moveToFirst()) {
            do {
                val song = getSongFromCursorImpl(cursor)
                val path = song.mediaObject?.path
                if (song.timeSong != "00:00" && !song.mediaObject?.title.isNullOrBlank()) {
                    if (isUriPlayable(context, path)) {
                        songs.add(song)
                    } else {
                        // Remove from device if not playable
                        deleteSongFromMediaStore(context, path)
                    }
                }
            } while (cursor.moveToNext())
        }

        cursor?.close()
        return songs
    }

    fun isUriPlayable(context: Context, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.use {
                // If we can open and close the stream, it's accessible
                true
            } ?: false
        } catch (e: Exception) {
            false
        }
    }

    fun deleteSongFromMediaStore(context: Context, uriString: String?) {
        if (uriString.isNullOrBlank()) return
        try {
            val uri = Uri.parse(uriString)
            context.contentResolver.delete(uri, null, null)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun getSongFromCursorImpl(cursor: Cursor): Audio {
        try {
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val durationIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateModifiedIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val albumIdIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val albumNameIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val artistIdIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
            val artistNameIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val fileSizeIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

            val id = cursor.getLong(idIndex)
            val title = cursor.getString(titleIndex)
            val duration = cursor.getLong(durationIndex)
            val dateModified = cursor.getLong(dateModifiedIndex)
            val albumId = cursor.getInt(albumIdIndex)
            val albumName = cursor.getString(albumNameIndex)
            val artistId = cursor.getInt(artistIdIndex)
            val artistName = cursor.getString(artistNameIndex)
            val size = cursor.getLong(fileSizeIndex)

            // ✅ Get content URI
            val contentUri = ContentUris.withAppendedId(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toLong()
            )
            println("getSongFromCursorImpl: $duration")
            return Audio(
                albumId = albumId.toString(),
                albumName = albumName,
                timeSong = Utils.getDuration(duration),
                artistId = artistId.toString(),
                artistName = artistName,
                timeCount = duration,
                mediaObject = MediaObject(
                    id.toString(),
                    title,
                    "",
                    fileSize = size ,
                    path = contentUri.toString(),
                    timeModified = dateModified
                )
            ).also {
                println("audio: $it")
            }

        } catch (e: Exception) {
            e.printStackTrace()
            return Audio.EMPTY_SONG
        }

    }

    fun makeSongCursor(
        context: Context,
        selection: String?,
        selectionValues: Array<String>?
    ): Cursor? {
        return makeSongCursor(
            context,
            selection,
            selectionValues,
            PreferenceUtil.getInstance(context)?.getSongSortOrder()
        )
    }

    private fun makeSongCursor(
        context: Context,
        selection: String?,
        selectionValues: Array<String>?,
        sortOrder: String?
    ): Cursor? {
        val customSelection = if (selection != null && selection.trim() != "") {
            "$AUDIO_SELECTION AND $selection"
        } else AUDIO_SELECTION

        return try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                null, null, null, sortOrder
            )
        } catch (e: SecurityException) {
            null
        }
    }

    suspend fun getAlbumsLocal(context: Context, songs: List<Audio>? = null): List<Album> {
        val albumMap = mutableMapOf<String, MutableList<Audio>>()

        val allSongs = songs ?: getAllSongs(context)
        for (song in allSongs) {
            if (song.albumName.isBlank() || song.timeSong == "00:00") continue
            albumMap.getOrPut(song.albumId) { mutableListOf() }.add(song)
        }

        return albumMap.map { (albumId, albumSongs) ->
            Album(
                albumId    = albumId,
                albumName  = albumSongs.first().albumName,
                songs      = albumSongs,                        // ✅ pass list
                artistKey  = albumSongs.first().artistId       // or whatever key
            )
        }
    }

    suspend fun getArtistLocal(context: Context, songs: List<Audio>? = null): List<Artist> {
        val artistMap = mutableMapOf<Long, MutableList<Audio>>()
        println("getArtistLocal: $songs")
        val allSongs = songs ?: getAllSongs(context)
        for (song in allSongs) {
            val artistIdLong = song.artistId.toLongOrNull() ?: continue
            if (song.artistName.isBlank() || song.timeSong == "00:00") continue

            val list = artistMap.getOrPut(artistIdLong) { mutableListOf() }
            list.add(song)
        }

        return artistMap.map { (artistId, artistSongs) ->
            Artist(
                artistId = artistId.toString(),
                nameArtist = artistSongs.first().artistName,
                numberSong = artistSongs,
                numberOfAlbum = artistSongs.map { it.albumId }.distinct().size.toString()
            )
        }
    }

    fun getSongByArtistId(artistId: String, context: Context): List<Audio> {
        val songs = mutableListOf<Audio>()
        try {
            val selection = "${MediaStore.Audio.Media.ARTIST}=? AND ${MediaStore.Audio.Media.DURATION}>0"
            val selectionArgs = arrayOf(artistId) // ✅ NOT artistId

            val AUDIO_BY_ARTIST_PROJECTION = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ARTIST_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DATE_MODIFIED,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.RELATIVE_PATH,
            )

            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                AUDIO_BY_ARTIST_PROJECTION,
                selection,
                selectionArgs,
                PreferenceUtil.getInstance(context)?.getSongSortOrder()
            )?.use { cursor ->

                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateModCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val albumNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)

                while (cursor.moveToNext()) {

                    val songId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId
                    )

                    val title = cursor.getString(nameCol)
                    val artistName = cursor.getString(artistNameCol)
                    val duration = cursor.getLong(durationCol)
                    val size = cursor.getLong(sizeCol)
                    val dateMod = cursor.getLong(dateModCol)
                    val albumId = cursor.getLong(albumIdCol).toString()
                    val albumName = cursor.getString(albumNameCol)
                    val timeSongTxt = Utils.getDuration(duration)

                    if (timeSongTxt != "00:00" && !title.isNullOrBlank()) {
                        songs += Audio(
                            artistId = artistId,
                            artistName = artistName,
                            albumId = albumId,
                            albumName = albumName,
                            timeSong = timeSongTxt,
                            timeCount = duration,
                            mediaObject = MediaObject(
                                id = songId.toString(),
                                title = title,
                                imageThumb = "",
                                path = contentUri.toString(),
                                fileSize = size,
                                timeModified = dateMod
                            )
                        )
                    }
                }
            }


        } catch (e: Exception) {
            e.printStackTrace()
        }
        return songs
    }


    suspend fun getAllAudioFolders(context: Context): List<Folder> = withContext(Dispatchers.IO) {
        println("getAllAudioFolders is here")
        val allSongs = getAllSongs(context)
        val filteredSongs = allSongs.filter { !it.mediaObject?.path.isNullOrEmpty() }

        // Extract unique paths for folder name resolution
        val uniquePaths = filteredSongs.mapNotNull { it.mediaObject?.path }.toSet()

        // Cache folder names per path
        println("getAllAudioFolders is here 1")
        val folderNameMap = mutableMapOf<String, String>()
        uniquePaths.forEach { path ->
            val uri = Uri.parse(path)
            folderNameMap[path] = getFolderNameFromUriBlocking(context, uri)
        }
        println("getAllAudioFolders is here 2")

        // Group by cached folder names (cheap map lookups)
        val grouped = filteredSongs.groupBy { audio ->
            val path = audio.mediaObject?.path ?: ""
            folderNameMap[path] ?: "Unknown"
        }

        println("getAllAudioFolders is here3")

        // Build Folder objects
        grouped.map { (folderName, tracks) ->
            Folder(name = folderName, path = "", tracks = tracks.toMutableList())
        }.also {
            println("getAllAudioFolders is here 4")
        }

    }


    private fun getFolderNameFromUriBlocking(context: Context, uri: Uri): String {
        // Try DocumentFile parent folder
        val docFile = DocumentFile.fromSingleUri(context, uri)
        val parentDoc = docFile?.parentFile
        if (parentDoc != null) {
            return parentDoc.name ?: "Unknown"
        }

        // Query MediaStore album (as fallback)
        val projection = arrayOf(MediaStore.Audio.Media.ALBUM)
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val albumIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumName = cursor.getString(albumIndex)
                if (!albumName.isNullOrEmpty()) {
                    return albumName
                }
            }
        }

        return "Unknown"
    }

}
