package com.musicplayer.mp3.playeroffline.screen.playlist

import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivityPlaylistBinding

class PlaylistActivity  : BaseActivity<ActivityPlaylistBinding>(ActivityPlaylistBinding::inflate){

    companion object {
        const val ACTION_UPDATE_DATA_PLAYLIST = "ACTION_UPDATE_DATA_PLAYLIST"
    }
}