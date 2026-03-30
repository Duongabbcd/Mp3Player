package com.musicplayer.mp3.playeroffline.screen.playlist

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract.Contacts.Photo
import android.provider.MediaStore
import android.provider.Settings
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.admob.max.dktlibrary.AppOpenManager
import com.bumptech.glide.Glide
import com.musicplayer.mp3.playeroffline.base.BaseActivity
import com.musicplayer.mp3.playeroffline.databinding.ActivityPhotoBinding
import com.musicplayer.mp3.playeroffline.databinding.ItemPhotoBinding
import com.musicplayer.mp3.playeroffline.screen.setting.SettingActivity
import com.musicplayer.mp3.playeroffline.utils.Common
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible

class PhotoActivity : BaseActivity<ActivityPhotoBinding>(ActivityPhotoBinding::inflate) {

    private lateinit var imageAdapter: ImageAdapter
    private var imageUri = Uri.EMPTY
    private var returnedFromSettings = false


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding.apply {
            backBtn.setOnClickListener { cancelAndExit() }
            applyBtn.gone()
            applyBtn.setOnClickListener { acceptAndExit() }
        }

        checkPermissions()
    }

    override fun onResume() {
        super.onResume()
        AppOpenManager.getInstance().enableAppResumeWithActivity(PhotoActivity::class.java)

        if (returnedFromSettings) {
            returnedFromSettings = false
            checkPermissions()
        }
    }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                loadImages()
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val permission = Manifest.permission.READ_MEDIA_IMAGES
                    // Check if the system will no longer show the permission dialog
                    if (!shouldShowRequestPermissionRationale(permission)) {
                        // User selected "Don't ask again"
                        openSetting()
                    } else {
                        // User simply denied without "Don't ask again"
                        Toast.makeText(this, "Permission denied", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                } else {
                    // User simply denied without "Don't ask again"
                    Toast.makeText(this, "Permission denied", Toast.LENGTH_SHORT).show()
                    finish()
                }


            }
        }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = Manifest.permission.READ_MEDIA_IMAGES
            if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
                loadImages()
            } else {
                requestPermissionLauncher.launch(permission)
            }
        } else {
            loadImages()
        }
    }

    private fun openSetting() {
        AppOpenManager.getInstance().disableAppResumeWithActivity(PhotoActivity::class.java)
        Common.showDialogGoToSetting(this@PhotoActivity) { result ->
            if (result) {
                returnedFromSettings = true
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = Uri.fromParts("package", packageName, null)
                startActivity(intent)
            } else {
                Toast.makeText(this, "Permission denied", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun loadImages() {
        val images = getAllPhotos()
        imageAdapter = ImageAdapter(this, images) { uri ->
            binding.applyBtn.visible()
            imageUri = uri
            imageAdapter.setSelected(uri)
        }
        binding.allPhotos.layoutManager = GridLayoutManager(this, 3)
        binding.allPhotos.adapter = imageAdapter
    }

    private fun getAllPhotos(): List<Uri> {
        val imageList = mutableListOf<Uri>()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        val cursor = contentResolver.query(collection, projection, null, null, sortOrder)
        cursor?.use {
            val idColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (it.moveToNext()) {
                val id = it.getLong(idColumn)
                val contentUri = ContentUris.withAppendedId(collection, id)
                imageList.add(contentUri)
            }
        }
        return imageList
    }

    private fun acceptAndExit() {
        val data = Intent().putExtra(EXTRA_URI, imageUri)
        setResult(Activity.RESULT_OK, data)
        finish()
    }

    private fun cancelAndExit() {
        setResult(Activity.RESULT_CANCELED)
        finish()
    }

    companion object {
        const val EXTRA_URI = "playlist_Uri"
    }
}

class ImageAdapter(private val context: Context, private val images: List<Uri>, private val onSelectPhotoListener : (Uri) -> Unit) :
    RecyclerView.Adapter<ImageAdapter.ImageViewHolder>() {
        private var selectedUri = Uri.EMPTY
    inner class ImageViewHolder(private val binding: ItemPhotoBinding) : RecyclerView.ViewHolder(binding.root) {
       fun bind(position: Int) {
           val photo = images[position]
           Glide.with(context).load(photo).into(binding.iconDrag)

           if(selectedUri == photo) {
               binding.selected.visible()
           } else {
               binding.selected.gone()
           }
           binding.root.setOnClickListener {
               onSelectPhotoListener(photo)
               (bindingAdapter as? ImageAdapter)?.setSelected(photo)
           }
       }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ImageViewHolder {
        val itemSongBinding =
            ItemPhotoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ImageViewHolder(itemSongBinding)
    }

    override fun onBindViewHolder(holder: ImageViewHolder, position: Int) {
        val itemView = holder.itemView
        // Set item height = width to make it square
        itemView.post {
            val width = itemView.width
            val layoutParams = itemView.layoutParams
            layoutParams.height = width
            itemView.layoutParams = layoutParams
        }
        holder.bind(position)

    }


    override fun getItemCount(): Int = images.size

    fun setSelected(uri: Uri) {
        val oldIndex = images.indexOf(selectedUri)
        val newIndex = images.indexOf(uri)
        selectedUri = uri

        if (oldIndex != -1) notifyItemChanged(oldIndex)
        if (newIndex != -1) notifyItemChanged(newIndex)
    }
}