package com.musicplayer.mp3.playeroffline.screen.theme

import android.os.Bundle
import androidx.viewpager2.widget.ViewPager2
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.ads.AdsManager
import com.musicplayer.mp3.playeroffline.ads.RemoteConfig
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivityThemeBinding
import com.musicplayer.mp3.playeroffline.screen.theme.adapter.ImageCarouselAdapter
import com.musicplayer.mp3.playeroffline.utils.Common

class ThemeActivity : BaseActivity<ActivityThemeBinding>(ActivityThemeBinding::inflate) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val imageList = listOf(
            R.drawable.image1,
            R.drawable.image2,
            R.drawable.image3,
            R.drawable.image4,
            R.drawable.image5,
            R.drawable.image6,
        )

        val viewPager = findViewById<ViewPager2>(R.id.viewPager)
        val adapter = ImageCarouselAdapter(imageList)

        viewPager.adapter = adapter

// Center start to allow both backward/forward scroll
        val middle = Int.MAX_VALUE / 2
        val offset = middle - (middle % imageList.size)
        viewPager.setCurrentItem(offset, false)

        val currentTheme = viewPager.currentItem
        println("currentTheme: $currentTheme")

        binding.apply {
            backButton.setOnClickListener {
                finish()
            }

            applyButton.setOnClickListener {
                Common.setTheme(this@ThemeActivity, currentTheme)
                finish()
            }

            if(RemoteConfig.BANNER_COLLAP_ALL_070625 in listOf("2", "3")) {
                AdsManager.showAdBannerCollapsible(this@ThemeActivity,  AdsManager.BANNER_COLLAP_HOME, frameLayout, view)
            }
        }
    }
}