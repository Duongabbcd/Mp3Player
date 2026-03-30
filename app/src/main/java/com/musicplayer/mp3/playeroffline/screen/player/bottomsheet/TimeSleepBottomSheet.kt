package com.musicplayer.mp3.playeroffline.screen.player.bottomsheet

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.cheonjaeung.powerwheelpicker.android.SampleItemEffector
import com.cheonjaeung.powerwheelpicker.android.WheelPicker
import com.cheonjaeung.powerwheelpicker.android.sample.TimePickerAdapter
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseBottomSheetDialog
import com.musicplayer.mp3.playeroffline.databinding.BottomSheetTimeSleepBinding
import com.musicplayer.mp3.playeroffline.utils.Common
import com.musicplayer.mp3.playeroffline.utils.Utils
import com.example.service.service.MusicPlayerRemote

@SuppressLint("ClickableViewAccessibility")
class TimeSleepBottomSheet (private val context: Context) :
    BaseBottomSheetDialog<BottomSheetTimeSleepBinding>(context) {

    private lateinit var hourAdapter: TimePickerAdapter
    private lateinit var minuteAdapter: TimePickerAdapter

    override fun getViewBinding(): BottomSheetTimeSleepBinding {
        return BottomSheetTimeSleepBinding.inflate(layoutInflater)
    }

    override fun initViews() {
        setContentView(binding.root)
    }

    private var hour = 0
    private var minute = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.apply {
            hourAdapter = TimePickerAdapter(0, 23)
            minuteAdapter = TimePickerAdapter(0, 59)
            displayButtonByCondition(0,0)

            hourWheelPicker.adapter = hourAdapter
            minuteWheelPicker.adapter = minuteAdapter

            behavior.isDraggable = false
            root.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        behavior.isDraggable = true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        behavior.isDraggable = false
                    }
                }
                false
            }

            hourWheelPicker.addItemEffector(
                SampleItemEffector(
                    hourWheelPicker,
                    ContextCompat.getColor(context,R.color.white),
                    ContextCompat.getColor(context,R.color.gray),  36f, 1f
                )
            )
            minuteWheelPicker.addItemEffector(
                SampleItemEffector(
                    minuteWheelPicker,
                    ContextCompat.getColor(context,R.color.white),
                    ContextCompat.getColor(context,R.color.gray), 36f, 1f
                )
            )

            hourWheelPicker.addOnItemSelectedListener {picker, position ->
                hour = position
                displayButtonByCondition(minute, position)
            }

            hourWheelPicker.addOnScrollListener(object : WheelPicker.OnScrollListener() {
                override fun onScrollStateChanged(wheelPicker: WheelPicker, newState: Int) {
                    super.onScrollStateChanged(wheelPicker, newState)
                    when (newState) {
                        WheelPicker.SCROLL_STATE_DRAGGING -> {
                            // User started scrolling
                            Log.d("WheelPicker", "User is actively scrolling")
                        }
                        WheelPicker.SCROLL_STATE_IDLE -> {
                            // Scrolling has stopped, item has settled
                            Log.d("WheelPicker", "Scroll stopped. Center item is at position ${hourWheelPicker.currentPosition}")
                            hour = hourWheelPicker.currentPosition
                            displayButtonByCondition(hour, hourWheelPicker.currentPosition)
                            when(hourWheelPicker.currentPosition) {
                                1 -> Utils.setBackgroundColor(context,listOf(button60m), listOf(button15m,button30m, button45m ),
                                    context.resources.getColor(R.color.select_button),
                                    context.resources.getColor(R.color.bottom_sheet_content),
                                )
                                else -> {
                                    Utils.setBackgroundColor(context,listOf(), listOf(button15m,button30m, button45m, button60m),
                                        context.resources.getColor(R.color.select_button),
                                        context.resources.getColor(R.color.bottom_sheet_content),
                                    )
                                }
                            }
                        }
                    }
                }
            })

            minuteWheelPicker.addOnItemSelectedListener {picker, position ->
                minute = position
                displayButtonByCondition(hour, position)

            }

            minuteWheelPicker.addOnScrollListener(object : WheelPicker.OnScrollListener() {
                override fun onScrollStateChanged(wheelPicker: WheelPicker, newState: Int) {
                    super.onScrollStateChanged(wheelPicker, newState)
                    when (newState) {
                        WheelPicker.SCROLL_STATE_DRAGGING -> {
                            // User started scrolling
                            Log.d("WheelPicker", "User is actively scrolling")

                        }
                        WheelPicker.SCROLL_STATE_IDLE -> {
                            // Scrolling has stopped, item has settled
                            Log.d("WheelPicker", "Scroll stopped. Center item is at position ${minuteWheelPicker.currentPosition}")
                            minute = minuteWheelPicker.currentPosition
                            displayButtonByCondition(minute, minuteWheelPicker.currentPosition)
                            when(minuteWheelPicker.currentPosition) {
                                15 -> {
                                    Utils.setBackgroundColor(context,listOf(button15m), listOf(button30m, button45m, button60m),
                                        context.resources.getColor(R.color.select_button),
                                        context.resources.getColor(R.color.bottom_sheet_content),
                                    )
                                }

                                30 -> {
                                    Utils.setBackgroundColor(context,listOf(button30m), listOf(button15m, button45m, button60m),
                                        context.resources.getColor(R.color.select_button),
                                        context.resources.getColor(R.color.bottom_sheet_content),
                                    )
                                }

                                45 -> {
                                    Utils.setBackgroundColor(context,listOf(button45m), listOf(button15m, button30m, button60m),
                                        context.resources.getColor(R.color.select_button),
                                        context.resources.getColor(R.color.bottom_sheet_content),
                                    )
                                }
                                else -> {
                                    Utils.setBackgroundColor(context,listOf(), listOf(button15m,button30m, button45m, button60m),
                                        context.resources.getColor(R.color.select_button),
                                        context.resources.getColor(R.color.bottom_sheet_content),
                                    )
                                }
                            }
                        }
                    }
                }
            })

            textOk.setOnClickListener {
                val currentHour = hourWheelPicker.currentPosition
                val currentMinute  = minuteWheelPicker.currentPosition

                if(currentHour > 0) {
                    hour = currentHour
                }
                if(currentMinute > 0) {
                    minute = currentMinute
                }
                println("TimeSleepBottomSheet: $hour and $minute")
                val totalTime = hour * 3600000L  + minute * 60000L

                if(hour == 0 && minute == 0) {
                    Toast.makeText(context, "Time must be greater than 0", Toast.LENGTH_SHORT).show()
                } else {
                    Common.setCountDownTime(context, totalTime)
                    MusicPlayerRemote.startTimer(totalTime)
                    this@TimeSleepBottomSheet.dismiss()
                }

            }

            textCancel.setOnClickListener {
                dismiss()
            }

            button15m.setOnClickListener {
                hour = 0
                minute = 15
                displayButtonByCondition(minute)
                Utils.setBackgroundColor(context,listOf(button15m), listOf(button30m, button45m, button60m),
                    context.resources.getColor(R.color.select_button),
                    context.resources.getColor(R.color.bottom_sheet_content),
                )
                hourWheelPicker.smoothScrollToPosition(0)
                minuteWheelPicker.smoothScrollToPosition(15)
            }

            button30m.setOnClickListener {
                hour = 0
                minute = 30
                displayButtonByCondition(minute)
                Utils.setBackgroundColor(
                    context, listOf(button30m),
                    listOf(button15m, button45m, button60m),
                    context.resources.getColor(R.color.select_button),
                    context.resources.getColor(R.color.bottom_sheet_content),
                )
                hourWheelPicker.smoothScrollToPosition(0)
                minuteWheelPicker.smoothScrollToPosition(30)
            }

            button45m.setOnClickListener {
                hour = 0
                minute = 45
                displayButtonByCondition(minute)
                Utils.setBackgroundColor(
                    context, listOf(button45m),
                    listOf(button30m, button15m, button60m),
                    context.resources.getColor(R.color.select_button),
                    context.resources.getColor(R.color.bottom_sheet_content),
                )

                hourWheelPicker.smoothScrollToPosition(0)
                minuteWheelPicker.smoothScrollToPosition(45)
            }

            button60m.setOnClickListener {
                hour = 0
                minute = 60
                displayButtonByCondition(minute)
                Utils.setBackgroundColor(
                    context, listOf(button60m),
                    listOf(button30m, button45m, button15m),
                    context.resources.getColor(R.color.select_button),
                    context.resources.getColor(R.color.bottom_sheet_content),
                )

                hourWheelPicker.smoothScrollToPosition(1)
                minuteWheelPicker.smoothScrollToPosition(0)
            }

        }
    }

    private fun displayButtonByCondition(selectedMinute: Int,position: Int = 0 ) {
        binding.apply {
            if(hour == 0 && minute == 0) {
                textOk.setTextColor(context.resources.getColor(R.color.unselect_playlist))
                textOk.backgroundTintList =
                    ColorStateList.valueOf(context.resources.getColor(R.color.unselect_button))
            } else {
                textOk.setTextColor(context.resources.getColor(R.color.select_title))
                textOk.backgroundTintList =
                    ColorStateList.valueOf(context.resources.getColor(R.color.select_button))
            }
        }

    }


}