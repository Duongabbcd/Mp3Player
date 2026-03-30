package com.musicplayer.mp3.playeroffline.screen.setting

import android.content.Intent
import android.os.Bundle
import com.admob.max.dktlibrary.AppOpenManager
import com.musicplayer.mp3.playeroffline.R

import com.musicplayer.mp3.playeroffline.databinding.ActivitySettingBinding
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity
import com.musicplayer.mp3.playeroffline.screen.language.LanguageActivity
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity_GeneratedInjector
import com.musicplayer.mp3.playeroffline.screen.theme.ThemeActivity
import com.musicplayer.mp3.playeroffline.utils.Common

class SettingActivity : BaseActivity<ActivitySettingBinding>(ActivitySettingBinding::inflate) {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.apply {
            language.setOnClickListener {
                startActivity(Intent(this@SettingActivity, LanguageActivity::class.java))
            }

            backBtn.setOnClickListener {
                startActivity(Intent(this@SettingActivity, MainActivity::class.java).apply {
                    putExtra("fromSplash", false)
                })
            }

            rate.setOnClickListener {
                AppOpenManager.getInstance().disableAppResumeWithActivity(SettingActivity::class.java)
                Common.showRate(this@SettingActivity)
            }

            theme.setOnClickListener {
               startActivity(Intent(this@SettingActivity, ThemeActivity::class.java))
               overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppOpenManager.getInstance().enableAppResumeWithActivity(SettingActivity::class.java)
    }

    override fun onBackPressed() {
        startActivity(Intent(this@SettingActivity, MainActivity::class.java))
    }
}