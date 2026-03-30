package com.example.service.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import java.io.Serializable

@Parcelize
data class Album(
    val albumId: String       = "",
    val albumName: String     = "",
    val songs: MutableList<Audio> = mutableListOf(),   // ✅ keeps tracks
    val artistKey: String     = "",
) : Parcelable, Serializable
{
    /** Convenience getter */
    val numberSong: Int
        get() = songs.size

    companion object {
         val ALBUM_EMPTY = Album()
    }
}