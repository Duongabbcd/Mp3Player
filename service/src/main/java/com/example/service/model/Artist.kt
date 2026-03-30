package com.example.service.model

import android.os.Parcelable
import kotlinx.android.parcel.Parcelize
import java.io.Serializable


@Parcelize
data class Artist(
    val artistId: String = "",
    val nameArtist: String = "",
    val numberSong: List<Audio> = listOf(),
    val numberOfAlbum: String = "",
): Parcelable, Serializable, Cloneable {
    companion object {
        val ARTIST_EMPTY = Artist()
    }
}