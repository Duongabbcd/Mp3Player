package com.musicplayer.mp3.playeroffline.screen.detail

import android.os.Bundle
import android.os.Handler
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivityResultBinding

class ResultActivity: BaseActivity<ActivityResultBinding>(ActivityResultBinding::inflate) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Handler().postDelayed({ finish()}, 500)
    }
}