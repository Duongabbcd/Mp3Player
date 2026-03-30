package com.musicplayer.mp3.playeroffline.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.service.model.Album
import com.example.service.model.Artist
import com.example.service.model.Audio
import com.example.service.model.Folder
import com.example.service.model.Playlist
import com.example.service.service.MusicPlayerRemote
import com.example.service.service.SongLoader
import com.example.service.service.SongLoader.getAllAudioFolders
import com.example.service.utils.DisplayMode
import com.example.service.utils.PlaylistUtils
import com.example.service.utils.PreferenceUtil
import com.example.service.utils.Utils.removeDiacritics
import com.musicplayer.mp3.playeroffline.utils.Constant.ODER_SORT_DATE_ADD_ASC
import com.musicplayer.mp3.playeroffline.utils.Constant.ODER_SORT_DATE_ADD_DESC
import com.musicplayer.mp3.playeroffline.utils.Constant.ODER_SORT_FILE_SIZE_ASC
import com.musicplayer.mp3.playeroffline.utils.Constant.ODER_SORT_FILE_SIZE_DESC
import com.musicplayer.mp3.playeroffline.utils.Constant.ODER_SORT_TITLE_ASC
import com.musicplayer.mp3.playeroffline.utils.Constant.ODER_SORT_TITLE_DESC
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
@SuppressLint("StaticFieldLeak")
class MainViewModel @Inject constructor(
    application: Application
) : AndroidViewModel(application) {


    private val context = getApplication<Application>().applicationContext

    private val _allSongs = MutableLiveData<MutableList<Audio>>()
    val allSongs: LiveData<MutableList<Audio>>
        get() = _allSongs

    private val _allArtists = MutableLiveData<MutableList<Artist>>()
    val allArtists: LiveData<MutableList<Artist>>
        get() = _allArtists


    private val _allAlbums = MutableLiveData<MutableList<Album>>()
    val allAlbums: LiveData<MutableList<Album>>
        get() = _allAlbums

    private val _allPlaylists = MutableLiveData<MutableList<Playlist>>()
    val allPlaylists: LiveData<MutableList<Playlist>>
        get() = _allPlaylists

    private var _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean>
        get() = _isLoading

    private val _allAlbumSong = MutableLiveData<MutableList<Audio>>()
    val allAlbumSong: LiveData<MutableList<Audio>>
        get() = _allAlbumSong

    private val _allFolderSong = MutableLiveData<MutableList<Audio>>()
    val allFolderSong: LiveData<MutableList<Audio>>
        get() = _allFolderSong

    private val _allArtistSong = MutableLiveData<MutableList<Audio>>()
    val allArtistSong: LiveData<MutableList<Audio>>
        get() = _allArtistSong

    private val _allPlaylistSong = MutableLiveData<MutableList<Audio>>()
    val allPlaylistSong: LiveData<MutableList<Audio>>
        get() = _allPlaylistSong

    private val _currentPlaylist = MutableLiveData<Playlist>()
    val currentPlaylist: LiveData<Playlist>
        get() = _currentPlaylist



    private val _allFolder = MutableLiveData<MutableList<Folder>>()
    val allFolder: LiveData<MutableList<Folder>>
        get() = _allFolder

    private val _searchInput = MutableLiveData<String>()
    val searchInput: LiveData<String> get() = _searchInput

    private fun loadingData(isLoading: Boolean) {
        _isLoading.value = isLoading
    }

    private val _allSelectedAudio = MutableLiveData<MutableList<Audio>>()
    val allSelectedAudio: LiveData<MutableList<Audio>>
        get() = _allSelectedAudio

    private val _allSelectedFolder = MutableLiveData<MutableList<Folder>>()
    val allSelectedFolder: LiveData<MutableList<Folder>>
        get() = _allSelectedFolder

    val hideKeyboard = MutableLiveData<Boolean>()
    val isShowSelection = MutableLiveData<Boolean>()
    val isShowSearch = MutableLiveData<Boolean>()

    val originSongs = mutableListOf<Audio>()
    val originArtistSongs = mutableListOf<Audio>()
    val originAlbumSongs = mutableListOf<Audio>()
    val originFolderSongs = mutableListOf<Audio>()
    private val originPlaylists = mutableListOf<Playlist>()
    val originFolders = mutableListOf<Folder>()

    private val originAlbums = mutableListOf<Album>()
    private val originArtists = mutableListOf<Artist>()
    val currentPlayingSong = MutableLiveData<Audio>()

    fun getAllSongs(input: List<Audio> = listOf()) {
        try {
            originSongs.clear()
            viewModelScope.launch {
                loadingData(true)
                val current = input.ifEmpty {
                    SongLoader.getAllSongs(context)
                }.toMutableList()
                println("current: $current")
                originSongs.addAll(current)
                _allSongs.postValue(current)
                loadingData(false)
            }
        } catch (e: Exception
        ) {
            e.printStackTrace()
        }

    }

    fun getAllAlbums() {
        try {
            originAlbums.clear()
            viewModelScope.launch {
                loadingData(true)
                val allAudios =     SongLoader.getAllSongs(context).also {
                    _allSongs.postValue(it.toMutableList())
                    originSongs.addAll(it)
                }

                val current = SongLoader.getAlbumsLocal(context, allAudios.toMutableList())
                originAlbums.addAll(current)
                _allAlbums.postValue(current.toMutableList())
                loadingData(false)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getAllArtists() {
        try {
            originArtists.clear()
            viewModelScope.launch {
                loadingData(true)
                val allAudios = SongLoader.getAllSongs(context).also {
                    _allSongs.postValue(it.toMutableList())
                    originSongs.addAll(it)
                }

                val current = SongLoader.getArtistLocal(context, allAudios)
                current.onEach {
                    println("getAllArtists: $it")
                }
                originArtists.addAll(current)
                _allArtists.postValue(current.toMutableList())
                loadingData(false)
            }
        } catch (e:Exception) {
            e.printStackTrace()
        }

    }

    fun getAllAlbumSong(albumId: String) {
        try {
            viewModelScope.launch {
                loadingData(true)
                val selectedAlbum = SongLoader.getAlbumsLocal(context).firstOrNull { it.albumName == albumId }
                if(selectedAlbum == null) {
                    return@launch
                }
                val current = selectedAlbum.songs
                originAlbumSongs.clear()
                originAlbumSongs.addAll(current)
                _allAlbumSong.postValue(current)
                loadingData(false)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getAllFolderSong(folderId: String) {
        try {
            viewModelScope.launch {
                loadingData(true)
                val selectedAlbum = getAllAudioFolders(context).firstOrNull { it.name == folderId }
                if(selectedAlbum == null) {
                    return@launch
                }
                val current = selectedAlbum.tracks
                originFolderSongs.clear()
                originFolderSongs.addAll(current)
                _allFolderSong.postValue(current)
                loadingData(false)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getAllArtistSong(artistName: String) {
        viewModelScope.launch {
            loadingData(true)
            val selectedArtist = SongLoader.getArtistLocal(context).firstOrNull { it.nameArtist == artistName }
            if(selectedArtist == null) {
                return@launch
            }
            val current = selectedArtist.numberSong
            originArtistSongs.clear()
            originArtistSongs.addAll(current)
            _allArtistSong.postValue(current.toMutableList())
            loadingData(false)
        }
    }

    fun getAllFolder() {
        originFolders.clear()
        viewModelScope.launch {
            loadingData(true)
            val folders = getAllAudioFolders(context)
            println("folders: ${folders.size}")
            originFolders.addAll(folders)
            _allFolder.postValue(folders.toMutableList())
            loadingData(false)
        }
    }

    fun getAllPlaylists() {
        try {
            originPlaylists.clear()
            viewModelScope.launch {
                loadingData(true)

                val playList = PlaylistUtils.getInstance(context)?.getPlaylists() ?: arrayListOf()
                println("getAllPlaylists: $playList")

                val sortOrder = PreferenceUtil.getInstance(context)?.getSongPlaylistSortOrder() ?: ""

                val sortedPlayList = when (sortOrder) {
                    ODER_SORT_TITLE_ASC -> playList.sortedBy { it.title }
                    ODER_SORT_TITLE_DESC -> playList.sortedByDescending { it.title }
                    ODER_SORT_FILE_SIZE_ASC -> playList.sortedBy { it.size }
                    ODER_SORT_FILE_SIZE_DESC -> playList.sortedByDescending { it.size }
                    ODER_SORT_DATE_ADD_ASC -> playList.sortedBy { it.dateModified }
                    ODER_SORT_DATE_ADD_DESC -> playList.sortedByDescending { it.dateModified }
                    else -> playList.sortedBy { it.title }
                }

                val updated = updateLastAddedPlaylist(sortedPlayList, originSongs)
                originPlaylists.addAll(updated)
                _allPlaylists.postValue(sortedPlayList.toMutableList())
                loadingData(false)
            }
        } catch (e:Exception) {
            e.printStackTrace()
        }
    }

    private fun getRecentlyAddedTracks(originSongs: MutableList<Audio>): List<Audio> {
        val threeDaysMillis = 3 * 24 * 60 * 60 * 1000L
        val now = System.currentTimeMillis()
        return originSongs.filter { audio ->
            val timeModified = audio.mediaObject?.timeModified ?: 0L
            println("Result 123456: ${(now - timeModified <= threeDaysMillis)}")
            timeModified != null && timeModified > 0 && (now - timeModified <= threeDaysMillis)
        }.also {
            println("getRecentlyAddedTracks: $it")
        }
    }

    private fun updateLastAddedPlaylist(playlists: List<Playlist>, originSongs: MutableList<Audio>): List<Playlist> {
        return playlists.map { playlist ->
            if (playlist.id == 1) { // id == 1 is "Last Added"
                playlist.copy(tracks = ArrayList(getRecentlyAddedTracks(originSongs))).also {
                    println("updateLastAddedPlaylist: $playlist")
                  CoroutineScope(Dispatchers.IO).launch {
                      PlaylistUtils.getInstance(context)?.savePlaylist(playlist)
                  }
                }
            } else {
                playlist
            }
        }
    }

    private fun String.containsWords(searchWords: List<String>): Boolean {
        println("containsWords: ${this.removeDiacritics()}")
        searchWords.onEach {
            println("containsWords 1:${it.removeDiacritics()}")
        }

        val titleWords = this.lowercase().split("\\s+".toRegex())
        return searchWords.all { searchWord ->
            titleWords.any { titleWord ->
                titleWord.contains(searchWord, ignoreCase = true) ||
                        titleWord.removeDiacritics().contains(searchWord.removeDiacritics(), ignoreCase = true)
            }
        }
    }

    fun searchText(input: String, displayMode: DisplayMode) {
        viewModelScope.launch {
            loadingData(true)
            _searchInput.postValue(input)
            println("searchText: ${_searchInput.value}")
            when (displayMode) {
                DisplayMode.AUDIO -> {
                    val result = withContext(Dispatchers.Default) {
                        if (input.isEmpty()) originSongs
                        else {
                            val searchWords = input.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
                            originSongs.filter { item -> val title = item.mediaObject?.title ?: ""
                                title.containsWords(searchWords)}
                        }
                    }
                    _allSongs.postValue(result.toMutableList())
                }
                DisplayMode.PLAYLIST -> {
                    val result = withContext(Dispatchers.Default) {
                        if (input.isEmpty()) originPlaylists
                        else {
                            val searchWords = input.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
                            originPlaylists.filter { item -> val title = item.title
                                title.containsWords(searchWords)}
                        }
                    }
                    _allPlaylists.postValue(result.toMutableList())
                }
                DisplayMode.FOLDER -> {
                    val result = withContext(Dispatchers.Default) {
                        if (input.isEmpty()) originFolders
                        else {
                            val searchWords = input.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
                            originFolders.filter { item -> val title = item.name
                                title.containsWords(searchWords)}
                        }
                    }
                    _allFolder.postValue(result.toMutableList())
                }
                DisplayMode.ALBUM -> {
                    val result = withContext(Dispatchers.Default) {
                        if (input.isEmpty()) originAlbums
                        else {
                            val searchWords = input.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
                            originAlbums.filter { item -> val title = item.albumName
                                title.containsWords(searchWords)}
                        }
                    }
                    _allAlbums.postValue(result.toMutableList())
                }
                DisplayMode.ARTIST -> {
                    val result = withContext(Dispatchers.Default) {
                        if (input.isEmpty()) originArtists
                        else {
                            val searchWords = input.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
                            originArtists.filter { item -> val title = item.nameArtist
                                title.containsWords(searchWords)}
                        }
                    }
                    _allArtists.postValue(result.toMutableList())
                }
                else -> {
                    val result = withContext(Dispatchers.Default) {
                        if (input.isEmpty()) originSongs
                        else originSongs.filter { it.albumName.contains(input, ignoreCase = true) }
                    }
                    _allSongs.postValue(result.toMutableList())
                }
            }
            loadingData(false)
        }
    }


    fun searchAlbumSong(input: String) {
        _searchInput.value = input
        if(input.isEmpty()) {
            _allAlbumSong.postValue(originAlbumSongs)
        } else {
            loadingData(true)
            val result = originAlbumSongs.filter { it.mediaObject?.title?.contains(input, ignoreCase = true) == true}
            _allSongs.postValue(result.toMutableList())
            loadingData(false)
        }

    }

    fun checkKeyboard(isHidden: Boolean = false) {
        hideKeyboard.value = isHidden
    }


    fun checkSelection(isShowing: Boolean = false) {
        isShowSelection.value = isShowing
    }

    fun checkSearching(isSearching: Boolean = false) {
        isShowSearch.value = isSearching
    }

    fun getSelectedAudios(audio: Audio) {
        val current = _allSelectedAudio.value ?: mutableListOf()
        if(!current.contains(audio)) {
            current.add(audio)
        } else {
            current.remove(audio)
        }

        _allSelectedAudio.postValue(current)
    }

    fun getSelectedFolders(folder: Folder) {
        val current = _allSelectedFolder.value ?: mutableListOf()
        if(!current.contains(folder)) {
            current.add(folder)
        } else {
            current.remove(folder)
        }

        _allSelectedFolder.postValue(current)
    }

    fun getAllSelectedAudios(audios : List<Audio>) {
        _allSelectedAudio.postValue(audios.toMutableList())
    }

    fun getAllSelectedFolders(folders : List<Folder>) {
        _allSelectedFolder.postValue(folders.toMutableList())
    }

    fun getPlaylist(id: Int) {

        CoroutineScope(Dispatchers.IO).launch {
            _isLoading.postValue(true)
            val current = PlaylistUtils.getInstance(context)?.getPlaylistById(id) ?: return@launch
            println("getPlaylist: $current")
            _currentPlaylist.postValue(current)
            _allPlaylistSong.postValue(current.tracks)
            _isLoading.postValue(false)
        }

    }

    fun updatePlaylistInfo(
        playlist: Playlist,
        newThumbUri: Uri,
        newTitle: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = playlist.copy(
                title    = newTitle,
                thumbUri = newThumbUri.toString()
            )

            val ok = PlaylistUtils.getInstance(context)
                ?.updatePlaylistInfo(playlist, newThumbUri, newTitle) ?: false

            if (ok) {
                _currentPlaylist.postValue(updated)
                _allPlaylistSong.postValue(updated.tracks.toMutableList())
            } else {
                Log.e("VM", "updatePlaylistInfo failed (rows=0)")
            }
        }
    }

    fun getCurrentSong(audio: Audio = Audio.EMPTY_SONG) {
        if(audio != Audio.EMPTY_SONG) {
            currentPlayingSong.postValue(audio)
        } else {
            currentPlayingSong.postValue(MusicPlayerRemote.getCurrentSong())
        }

    }

    val displayAllFunctions = MutableLiveData<Boolean>()
    fun displayFunctions(hidden: Boolean) {
        displayAllFunctions.value = hidden
    }

    fun removeArtist(artist: Artist) {
        val current = _allArtists.value ?: mutableListOf()
        val filter = current.filter { it != artist }
        _allArtists.postValue(filter.toMutableList())
    }

    fun searchArtistSong(input: String) {
        _searchInput.value = input
        if (input.isEmpty()) {
            _allArtistSong.postValue(originArtistSongs)
        } else {
            loadingData(true)
            val result =
                originArtistSongs.filter { it.mediaObject?.title?.contains(input, ignoreCase = true) == true }
            _allArtistSong.postValue(result.toMutableList())
            loadingData(false)
        }

    }

}