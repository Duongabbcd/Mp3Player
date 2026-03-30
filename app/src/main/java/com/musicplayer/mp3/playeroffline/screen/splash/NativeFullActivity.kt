package com.musicplayer.mp3.playeroffline.screen.splash

import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.base.BaseActivity2
import com.musicplayer.mp3.playeroffline.databinding.ActivityNativeFullBinding
import com.musicplayer.mp3.playeroffline.screen.language.LanguageActivity
import com.musicplayer.mp3.playeroffline.utils.Common.visible

class NativeFullActivity : BaseActivity2<ActivityNativeFullBinding>(ActivityNativeFullBinding :: inflate ) {
    override fun initView() {
        Handler().postDelayed({
            if (RemoteConfig.NATIVE_FULL_SPLASH_070625 == "1") {
                AdsManager.showNativeFullScreen(this@NativeFullActivity,
                    AdsManager.NATIVE_FULL_SPLASH,binding.flNative, false)
            }
        },200)

        var count = 0
        val handler = Handler(Looper.getMainLooper())

        val countdownRunnable = object : Runnable {
            override fun run() {
                if (count > 0) {
                    count--
                    handler.postDelayed(this, 1000)
                } else {
                    binding.btnClose.visible()
                }
            }
        }
        handler.post(countdownRunnable)

        binding.btnClose.setOnClickListener {
            nextActivity()
        }
    }
    private fun nextActivity() {
        val intent = Intent(this, LanguageActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        intent.putExtra("fromSplash", true)
        startActivity(intent)
    }

    companion object {
        var inspirationScreen = -1
    }
}