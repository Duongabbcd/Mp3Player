package com.musicplayer.mp3.playeroffline.screen.detail.bottomsheet

import android.content.Context
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.base.BaseBottomSheetDialog
import com.musicplayer.mp3.playeroffline.databinding.BottomSheetEditPlaylistBinding
import com.example.service.model.Playlist
import com.musicplayer.mp3.playeroffline.screen.home.MainActivity.Companion.displayMode
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.musicplayer.mp3.playeroffline.utils.Utils.hideKeyBoard

class EditPlaylistBottomSheet(
    private val context: Context,
    private val chooseImage: () -> Unit,
    private val onUpdateInfoListener: (Boolean, Uri, String) -> Unit,
) : BaseBottomSheetDialog<BottomSheetEditPlaylistBinding>(context) {

    private lateinit var currentPlaylist: Playlist
    private var selectedThumb: Uri = Uri.EMPTY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.closeButton.setOnClickListener { dismiss() }
        binding.cancelBtn.setOnClickListener { dismiss() }

        binding.createBtn.setOnClickListener {
            val newTitle = binding.editTextName.text.toString().trim()
            val isTitleSame = newTitle.equals(currentPlaylist.title, true)
            val isThumbSame = selectedThumb.toString() == currentPlaylist.thumbUri

            println("createBtn 1: $isTitleSame")
            println("createBtn 2: $isThumbSame")

            if (!isTitleSame || !isThumbSame) {
                onUpdateInfoListener(true, selectedThumb, newTitle)
                dismiss()
            }
        }
        binding.editTextName.requestFocus()

        binding.editTextName.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = updateCreateButtonState()
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        binding.editTextName.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val input = binding.editTextName.text.toString().trim()
                // Handle the tick press
                context.hideKeyBoard(binding.editTextName)
                true // return true to consume the event
            } else {
                false
            }
        }


        binding.playlistAvatar.setOnClickListener { chooseImage() }
        binding.changeAvatar.setOnClickListener { chooseImage() }
    }

    fun updatePlaylist(playlist: Playlist) {
        currentPlaylist = playlist
        selectedThumb = Uri.parse(playlist.thumbUri)

        binding.apply {
            editTextName.setText(playlist.title)
            changeAvatar.isVisible = selectedThumb != Uri.EMPTY

            Glide.with(context).load(selectedThumb)
                .placeholder(R.drawable.background_radius_8_darker)
                .error(R.drawable.background_radius_8_darker)
                .into(currentPhoto)

            if (selectedThumb == Uri.EMPTY) {
                defaultPhoto.visible()
            } else {
                defaultPhoto.gone()
            }

            updateCreateButtonState()
        }
    }

    fun applyNewImage(uri: Uri) {
        selectedThumb = uri
        showThumbnail(uri)
        updateCreateButtonState()
    }

    private fun showThumbnail(uri: Uri) {
        binding.apply {
            if (uri != Uri.EMPTY && uri.toString() != currentPlaylist.thumbUri) {
                defaultPhoto.gone()
                changeAvatar.visible()
                Glide.with(context).load(uri)
                    .placeholder(R.drawable.icon_avt_song)
                    .into(currentPhoto)
            } else {
                defaultPhoto.visible()
            }
        }
    }

    private fun updateCreateButtonState() {
        val newTitle = binding.editTextName.text.toString().trim()
        val isChanged = newTitle.isNotBlank() &&
                (!newTitle.equals(currentPlaylist.title, true) ||
                        selectedThumb.toString() != currentPlaylist.thumbUri)

        binding.createBtn.isEnabled = isChanged
        if (isChanged) {
            binding.createBtn.setTextColor(context.getColor(R.color.white))
            binding.createBtn.backgroundTintList =
                ColorStateList.valueOf(context.getColor(R.color.button_language))
        } else {
            binding.createBtn.setTextColor(context.getColor(R.color.unselect_playlist))
            binding.createBtn.backgroundTintList =
                ColorStateList.valueOf(context.getColor(R.color.unselect_button))
        }
    }

    override fun getViewBinding(): BottomSheetEditPlaylistBinding {
        return BottomSheetEditPlaylistBinding.inflate(layoutInflater)
    }

    override fun initViews() {
        setContentView(binding.root)
    }

    override fun onStart() {
        super.onStart()
        currentInstance = this
    }

    override fun dismiss() {
        super.dismiss()
        if (currentInstance === this) currentInstance = null
    }

    companion object {
        @JvmStatic
        var currentInstance: EditPlaylistBottomSheet? = null
            private set
    }
}
