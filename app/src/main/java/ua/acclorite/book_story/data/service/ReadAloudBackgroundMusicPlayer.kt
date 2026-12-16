package ua.acclorite.book_story.data.service

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ua.acclorite.book_story.R
import ua.acclorite.book_story.data.model.file.CachedFile
import ua.acclorite.book_story.data.model.file.CachedFileCompat
import ua.acclorite.book_story.data.settings.SettingsManager
import ua.acclorite.book_story.domain.service.FileProvider
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ReadAloudBgMusicPlayer"

data class BgMusicTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val uriString: String?
)

@Singleton
class ReadAloudBackgroundMusicPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsManager: SettingsManager,
    private val fileProvider: FileProvider
) {
    companion object {
        const val BUILTIN_TRACK_ID = "__builtin__"
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val playerMutex = Mutex()
    private val scanMutex = Mutex()

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var shouldBePlaying = false

    private var currentQueue: List<BgMusicTrack> = emptyList()
    private var currentQueueIndex: Int = 0

    private val _tracks = MutableStateFlow<List<BgMusicTrack>>(emptyList())
    val tracks: StateFlow<List<BgMusicTrack>> = _tracks.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _currentTrackTitle = MutableStateFlow<String?>(null)
    val currentTrackTitle: StateFlow<String?> = _currentTrackTitle.asStateFlow()

    init {
        scope.launch {
            settingsManager.initialized.first { it }
            val scanned = scanTracksInternal()
            updateCurrentTrackTitleFromSelection(scanned)

            launch {
                settingsManager.readAloudBgMusic.flow.collectLatest { enabled ->
                    if (!enabled) {
                        pauseInternal()
                    } else if (shouldBePlaying) {
                        startInternal()
                    }
                }
            }

            launch {
                settingsManager.readAloudBgMusicVolume.flow.collectLatest { volumePercent ->
                    applyVolume(volumePercent)
                }
            }

            launch {
                settingsManager.readAloudBgMusicFolderUri.flow.drop(1).collectLatest {
                    val refreshed = scanTracksInternal()
                    playerMutex.withLock {
                        releasePlayerLocked()
                        if (shouldBePlaying && settingsManager.readAloudBgMusic.lastValue) {
                            startPlaybackLocked(refreshed)
                        } else {
                            updateCurrentTrackTitleFromSelection(refreshed)
                        }
                    }
                }
            }

            launch {
                settingsManager.readAloudBgMusicTrackUri.flow.drop(1).collectLatest {
                    val currentTracks = _tracks.value
                    playerMutex.withLock {
                        releasePlayerLocked()
                        if (shouldBePlaying && settingsManager.readAloudBgMusic.lastValue) {
                            startPlaybackLocked(currentTracks)
                        } else {
                            updateCurrentTrackTitleFromSelection(currentTracks)
                        }
                    }
                }
            }
        }
    }

    fun refreshTracks() {
        scope.launch {
            val scanned = scanTracksInternal()
            if (mediaPlayer == null) {
                updateCurrentTrackTitleFromSelection(scanned)
            }
        }
    }

    @Synchronized
    fun onReadAloudPlay() {
        shouldBePlaying = true
        if (settingsManager.readAloudBgMusic.lastValue) {
            startInternal()
        }
    }

    @Synchronized
    fun onReadAloudPause() {
        shouldBePlaying = false
        pauseInternal()
    }

    @Synchronized
    fun onReadAloudStop() {
        shouldBePlaying = false
        stopInternal()
    }

    private fun startInternal() {
        scope.launch {
            playerMutex.withLock {
                if (!shouldBePlaying || !settingsManager.readAloudBgMusic.lastValue) {
                    return@withLock
                }
                if (mediaPlayer == null) {
                    val scanned = scanTracksInternal()
                    startPlaybackLocked(scanned)
                } else {
                    try {
                        mediaPlayer?.let { player ->
                            if (!player.isPlaying) {
                                applyVolume(settingsManager.readAloudBgMusicVolume.lastValue)
                                player.start()
                                Log.d(TAG, "Background music resumed successfully")
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to resume background music", e)
                        releasePlayerLocked()
                        val scanned = scanTracksInternal()
                        startPlaybackLocked(scanned)
                    }
                }
            }
        }
    }

    private fun pauseInternal() {
        scope.launch {
            playerMutex.withLock {
                try {
                    mediaPlayer?.let { player ->
                        if (player.isPlaying) {
                            player.pause()
                            Log.d(TAG, "Background music paused successfully")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to pause background music", e)
                }
            }
        }
    }

    private fun stopInternal() {
        scope.launch {
            playerMutex.withLock {
                releasePlayerLocked()
            }
        }
    }

    private suspend fun scanTracksInternal(): List<BgMusicTrack> = scanMutex.withLock {
        _isScanning.value = true
        return try {
            val customFolderUri = settingsManager.readAloudBgMusicFolderUri.lastValue
            val roots: List<CachedFile> = if (customFolderUri.isNotBlank()) {
                val customRoot = try {
                    CachedFileCompat.fromUri(context, Uri.parse(customFolderUri))
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to open custom music folder URI: $customFolderUri", e)
                    null
                }
                if (customRoot != null && customRoot.isDirectory) listOf(customRoot) else emptyList()
            } else {
                fileProvider.getStorageFiles().getOrDefault(emptyList())
            }

            val found = mutableListOf<CachedFile>()
            val seenPaths = mutableSetOf<String>()

            for (root in roots) {
                if (!root.isDirectory) continue
                try {
                    root.walk { file ->
                        if (!file.isDirectory && file.name.endsWith(".mp3", ignoreCase = true)) {
                            val key = file.path.ifBlank { file.uri.toString() }.lowercase()
                            if (seenPaths.add(key)) {
                                found.add(file)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Error scanning directory for MP3s: ${root.path}", e)
                }
            }

            val tracks = found
                .sortedBy { it.name.lowercase() }
                .map { file ->
                    val folderLabel = file.path.substringBeforeLast('/', "")
                        .substringAfterLast('/', "")
                        .ifBlank { context.getString(R.string.read_aloud_bg_music_folder) }
                    BgMusicTrack(
                        id = file.uri.toString(),
                        title = file.name,
                        subtitle = folderLabel,
                        uriString = file.uri.toString()
                    )
                }

            _tracks.value = tracks
            tracks
        } catch (e: Exception) {
            Log.e(TAG, "Failed to scan MP3 tracks", e)
            _tracks.value
        } finally {
            _isScanning.value = false
        }
    }

    private fun builtInTrack(): BgMusicTrack = BgMusicTrack(
        id = BUILTIN_TRACK_ID,
        title = context.getString(R.string.read_aloud_bg_music_track),
        subtitle = context.getString(R.string.default_string),
        uriString = null
    )

    private fun resolveQueue(availableTracks: List<BgMusicTrack>): List<BgMusicTrack> {
        val selectedTrackId = settingsManager.readAloudBgMusicTrackUri.lastValue
        return when {
            selectedTrackId == BUILTIN_TRACK_ID -> listOf(builtInTrack())
            selectedTrackId.isNotBlank() -> {
                val matched = availableTracks.firstOrNull { it.id == selectedTrackId }
                if (matched != null) {
                    listOf(matched)
                } else {
                    val directUri = Uri.parse(selectedTrackId)
                    val directFile = CachedFileCompat.fromUri(context, directUri)
                    if (directFile.canAccess()) {
                        listOf(
                            BgMusicTrack(
                                id = selectedTrackId,
                                title = directFile.name,
                                subtitle = directFile.path.substringBeforeLast('/', ""),
                                uriString = selectedTrackId
                            )
                        )
                    } else if (availableTracks.isNotEmpty()) {
                        availableTracks
                    } else {
                        listOf(builtInTrack())
                    }
                }
            }
            availableTracks.isNotEmpty() -> availableTracks
            else -> listOf(builtInTrack())
        }
    }

    private fun updateCurrentTrackTitleFromSelection(availableTracks: List<BgMusicTrack>) {
        val queue = resolveQueue(availableTracks)
        _currentTrackTitle.value = if (queue.size > 1 && settingsManager.readAloudBgMusicTrackUri.lastValue.isBlank()) {
            context.getString(R.string.read_aloud_bg_music_auto_all, queue.size)
        } else {
            queue.firstOrNull()?.title
        }
    }

    private fun startPlaybackLocked(availableTracks: List<BgMusicTrack>) {
        currentQueue = resolveQueue(availableTracks)
        currentQueueIndex = 0
        if (prepareAndStartAtLocked(0)) {
            Log.d(TAG, "Background music started: ${currentQueue.getOrNull(0)?.title}")
        }
    }

    private fun prepareAndStartAtLocked(index: Int): Boolean {
        releasePlayerLocked()
        if (currentQueue.isEmpty()) return false

        val safeIndex = index.coerceIn(0, currentQueue.lastIndex)
        currentQueueIndex = safeIndex
        val track = currentQueue[safeIndex]
        val loopSingle = currentQueue.size <= 1

        val prepared = tryCreateAndPreparePlayer(track, loopSingle)
        if (prepared != null) {
            mediaPlayer = prepared
            _currentTrackTitle.value = track.title
            applyVolume(settingsManager.readAloudBgMusicVolume.lastValue)
            if (shouldBePlaying && settingsManager.readAloudBgMusic.lastValue) {
                prepared.start()
            }
            return true
        }

        // If external track failed, try fallback to built-in track
        if (track.uriString != null) {
            Log.w(TAG, "Falling back to built-in background music after failure on ${track.title}")
            val fallback = builtInTrack()
            currentQueue = listOf(fallback)
            currentQueueIndex = 0
            val fallbackPlayer = tryCreateAndPreparePlayer(fallback, loopSingle = true)
            if (fallbackPlayer != null) {
                mediaPlayer = fallbackPlayer
                _currentTrackTitle.value = fallback.title
                applyVolume(settingsManager.readAloudBgMusicVolume.lastValue)
                if (shouldBePlaying && settingsManager.readAloudBgMusic.lastValue) {
                    fallbackPlayer.start()
                }
                return true
            }
        }

        return false
    }

    private fun tryCreateAndPreparePlayer(track: BgMusicTrack, loopSingle: Boolean): MediaPlayer? {
        var player: MediaPlayer? = null
        return try {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )

                val uriString = track.uriString
                if (uriString == null) {
                    val afd: AssetFileDescriptor = context.resources.openRawResourceFd(R.raw.read_aloud_bg_music)
                    afd.use {
                        setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                } else {
                    val uri = Uri.parse(uriString)
                    if (uri.scheme == "file" && uri.path != null) {
                        setDataSource(uri.path)
                    } else {
                        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                        if (pfd != null) {
                            pfd.use { setDataSource(it.fileDescriptor) }
                        } else {
                            setDataSource(context, uri)
                        }
                    }
                }

                isLooping = loopSingle
                if (!loopSingle) {
                    setOnCompletionListener {
                        scope.launch {
                            playerMutex.withLock {
                                if (shouldBePlaying && settingsManager.readAloudBgMusic.lastValue && currentQueue.isNotEmpty()) {
                                    val nextIndex = (currentQueueIndex + 1) % currentQueue.size
                                    prepareAndStartAtLocked(nextIndex)
                                }
                            }
                        }
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error on ${track.title}: what=$what, extra=$extra")
                    scope.launch {
                        playerMutex.withLock {
                            releasePlayerLocked()
                        }
                    }
                    false
                }
                prepare()
            }
            player
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare MediaPlayer for ${track.title}", e)
            try {
                player?.release()
            } catch (_: Exception) {}
            null
        }
    }

    private fun releasePlayerLocked() {
        try {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to release MediaPlayer", e)
        } finally {
            mediaPlayer = null
            Log.d(TAG, "Background music MediaPlayer released")
        }
    }

    private fun applyVolume(volumePercent: Int) {
        try {
            val vol = (volumePercent.coerceIn(0, 100) / 100f)
            mediaPlayer?.setVolume(vol, vol)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set volume: $volumePercent", e)
        }
    }
}
