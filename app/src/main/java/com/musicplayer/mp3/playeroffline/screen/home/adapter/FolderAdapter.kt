package com.musicplayer.mp3.playeroffline.screen.home.adapter

import android.content.Context
import android.content.Intent
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.musicplayer.mp3.playeroffline.R
import com.musicplayer.mp3.playeroffline.databinding.ItemFolderBinding
import com.musicplayer.mp3.playeroffline.utils.Common.gone
import com.musicplayer.mp3.playeroffline.utils.Common.visible
import com.example.service.model.Folder
import com.example.service.utils.Utils.findOriginalIndex
import com.example.service.utils.Utils.removeDiacritics
import com.musicplayer.mp3.playeroffline.databinding.ItemSongHeaderBinding
import com.musicplayer.mp3.playeroffline.screen.home.adapter.SongAdapter.OnPlaylistClickListener

class FolderAdapter(private val listener: OnPlaylistClickListener? = null,private val onClickListener: (Folder) -> Unit, private val onOpenListener: (Folder) -> Unit) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var items: ArrayList<Folder> = arrayListOf()
    private var keys = ""
    private lateinit var context: Context
    private var isShowSelection = false
    private var selectedItems: MutableList<Folder> = mutableListOf()
    var lastVisibleItemPosition = -1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        context = parent.context
        if(viewType == PlaylistAdapter.VIEW_TYPE_HEADER) {
          val itemFolderBinding =
              ItemSongHeaderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
          return FolderHeaderViewHolder(itemFolderBinding)
      }
        val itemFolderBinding =
            ItemFolderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return FolderViewHolder(itemFolderBinding)
    }

    fun updateData(list: List<Folder>) {
        println("updateData: $list")
        lastVisibleItemPosition = 9999
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun getSearchInput(input: String?) {
        keys = input ?: ""
    }

    override fun getItemViewType(position: Int): Int {
        val folder = items[position]
        return if(folder == Folder.FOLDER_EMPTY) PlaylistAdapter.VIEW_TYPE_HEADER else PlaylistAdapter.VIEW_TYPE_ITEM
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        onBindViewHolder(holder, position, mutableListOf())
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (holder is FolderViewHolder) {
            if (payloads.contains(PAYLOAD_SELECTION)) {
                holder.updateSelectionUI(items[position])
            } else {
                holder.bind(position)
            }
        }
        else if(holder is FolderHeaderViewHolder) {
            holder.bind()
        }
    }

    fun displaySelection(input: Boolean = false) {
        isShowSelection = input
        println("displaySelection 2: $isShowSelection")
        notifyDataSetChanged()
    }

    fun displayAllSelected(input: List<Folder>) {
        val oldSelected = selectedItems.toSet()
        val newSelected = input.toSet()

        selectedItems.clear()
        selectedItems.addAll(input)

        // Calculate which positions to update (only those where selection changed)
        val changedPositions = mutableSetOf<Int>()
        items.forEachIndexed { index, folder ->
            val wasSelected = oldSelected.contains(folder)
            val isSelected = newSelected.contains(folder)
            if (wasSelected != isSelected) {
                changedPositions.add(index)
            }
        }

        changedPositions.forEach { pos ->
            notifyItemChanged(pos, PAYLOAD_SELECTION)
        }
    }

    inner class FolderViewHolder(private val binding: ItemFolderBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(position: Int) {
            val folder = items[position]
            val title = folder.name
            binding.apply {
                folderSize.text = "(${folder.tracks.size})"

                if (isShowSelection) {
                    root.setOnClickListener { onClickListener(folder) }
                    selectButton.visible()
                } else {
                    selectButton.gone()
                    root.setOnClickListener {
                        onOpenListener(folder)
                    }
                }

                updateSelectionUI(folder)

                try {
                    val spannable = SpannableString(title)
                    val normalizedTitle = title.removeDiacritics() ?: ""
                    val normalizedKey = keys.removeDiacritics().trim()
                    println("spannable: $title and $keys")
                    val startIndex = normalizedTitle.indexOf(normalizedKey, ignoreCase = true) ?: 0
                    if (startIndex >= 0) {
                        val originalStart = findOriginalIndex(title, normalizedTitle, startIndex)
                        val originalEnd = originalStart + keys.length


                        spannable.setSpan(
                            ForegroundColorSpan(context.getColor(R.color.high_light)),
                            originalStart,
                            originalEnd.coerceAtMost(title.length), // Prevent IndexOutOfBounds
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                    folderName.text = spannable
                } catch (e: Exception) {
                    e.printStackTrace()

                }


            }
        }

        fun updateSelectionUI(folder: Folder) {
            if (selectedItems.contains(folder)) {
                binding.selectBackground.visible()
                binding.selectButton.setImageResource(R.drawable.checkbox_sorting_select)
            } else {
                binding.selectBackground.gone()
                binding.selectButton.setImageResource(R.drawable.checkbox_un_select)
            }
        }


    }

    inner class FolderHeaderViewHolder(private val binding: ItemSongHeaderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind() {
            binding.apply {

                listener?.onShowAds(binding.customFrame)
            }

        }
    }

    companion object {
        private const val PAYLOAD_SELECTION = "payload_selection"
    }
}
 