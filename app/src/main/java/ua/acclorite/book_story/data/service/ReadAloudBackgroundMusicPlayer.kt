package ua.acclorite.book_story.data.service

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import android.util.Log
import androidx.documentfile.provider.DocumentFile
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
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "ReadAloudBgMusicPlayer"
private const val MAX_CUSTOM_SCAN_DEPTH = 3
private const val MAX_AUTO_MUSIC_SUBDIR_DEPTH = 2
private const val MAX_SCAN_DIRS_PER_ROOT = 60
private const val SCAN_TIME_BUDGET_MS = 4000L
private val AUTO_MUSIC_DIR_KEYWORDS = listOf("music", "audio", "sound", "ambient", "bgm", "nhac", "nhạc")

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

    @Volatile
    private var hasCompletedInitialScan = false

    @Volatile
    private var startedWithTempFallback = false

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

            launch {
                val scanned = scanTracksInternal()
                handleScanCompleted(scanned)
            }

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
                    hasCompletedInitialScan = true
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
            handleScanCompleted(scanned)
        }
    }

    private suspend fun handleScanCompleted(scanned: List<BgMusicTrack>) {
        hasCompletedInitialScan = true
        playerMutex.withLock {
            if (
                startedWithTempFallback &&
                shouldBePlaying &&
                settingsManager.readAloudBgMusic.lastValue &&
                settingsManager.readAloudBgMusicTrackUri.lastValue.isBlank() &&
                scanned.isNotEmpty()
            ) {
                startedWithTempFallback = false
                startPlaybackLocked(scanned)
            } else if (mediaPlayer == null) {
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
            val needBackgroundScan = playerMutex.withLock {
                if (!shouldBePlaying || !settingsManager.readAloudBgMusic.lastValue) {
                    return@withLock false
                }
                if (mediaPlayer == null) {
                    // Start immediately from cached tracks / direct selection / built-in fallback;
                    // never block audio startup waiting for directory tree traversal.
                    startPlaybackLocked(_tracks.value)
                    !hasCompletedInitialScan && !_isScanning.value
                } else {
                    try {
                        mediaPlayer?.let { player ->
                            if (!player.isPlaying) {
                                applyVolume(settingsManager.readAloudBgMusicVolume.lastValue)
                                player.start()
                                Log.d(TAG, "Background music resumed successfully")
                            }
                        }
                        false
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to resume background music", e)
                        releasePlayerLocked()
                        startPlaybackLocked(_tracks.value)
                        !hasCompletedInitialScan && !_isScanning.value
                    }
                }
            }
            if (needBackgroundScan) {
                refreshTracks()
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
            val isCustomFolder = customFolderUri.isNotBlank()
            val roots: List<CachedFile> = if (isCustomFolder) {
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

            val tracks = collectMp3TracksFast(roots, isCustomFolder)
            _tracks.value = tracks
            tracks
        } catch (e: Exception) {
            Log.e(TAG, "Failed to scan MP3 tracks", e)
            _tracks.value
        } finally {
            _isScanning.value = false
        }
    }

    private fun collectMp3TracksFast(roots: List<CachedFile>, isCustomFolder: Boolean): List<BgMusicTrack> {
        val deadlineMs = SystemClock.elapsedRealtime() + SCAN_TIME_BUDGET_MS
        val seenKeys = mutableSetOf<String>()
        val results = mutableListOf<BgMusicTrack>()
        val fallbackLabel = context.getString(R.string.read_aloud_bg_music_folder)

        fun addTrack(name: String, folderLabel: String, uriString: String, dedupeKey: String) {
            if (seenKeys.add(dedupeKey.lowercase())) {
                results.add(
                    BgMusicTrack(
                        id = uriString,
                        title = name,
                        subtitle = folderLabel.ifBlank { fallbackLabel },
                        uriString = uriString
                    )
                )
            }
        }

        fun isMusicLikeFolder(name: String): Boolean {
            val lower = name.lowercase()
            return AUTO_MUSIC_DIR_KEYWORDS.any { lower.contains(it) }
        }

        fun shouldEnterSubdir(dirName: String, currentDepth: Int): Boolean {
            if (dirName.equals("Android", ignoreCase = true) || dirName.startsWith(".")) return false
            return if (isCustomFolder) {
                currentDepth < MAX_CUSTOM_SCAN_DEPTH
            } else {
                // In shared book storage roots, avoid crawling deep multi-thousand-file ebook trees;
                // inspect depth 0 and enter music/audio subdirectories only.
                currentDepth < MAX_AUTO_MUSIC_SUBDIR_DEPTH && isMusicLikeFolder(dirName)
            }
        }

        fun scanPosixDir(dir: File) {
            val queue = ArrayDeque<Pair<File, Int>>()
            queue.addLast(dir to 0)
            var visited = 0
            while (queue.isNotEmpty() && visited < MAX_SCAN_DIRS_PER_ROOT && SystemClock.elapsedRealtime() < deadlineMs) {
                val (current, depth) = queue.removeFirst()
                visited++
                val children = current.listFiles() ?: continue
                val folderLabel = current.name
                for (child in children) {
                    val name = child.name
                    if (name.startsWith(".")) continue
                    if (child.isDirectory) {
                        if (shouldEnterSubdir(name, depth)) {
                            queue.addLast(child to (depth + 1))
                        }
                    } else if (name.endsWith(".mp3", ignoreCase = true)) {
                        addTrack(
                            name = name,
                            folderLabel = folderLabel,
                            uriString = Uri.fromFile(child).toString(),
                            dedupeKey = child.absolutePath
                        )
                    }
                }
            }
        }

        fun scanSafTree(rootUri: Uri, rootLabel: String) {
            val rootDocId = try {
                if (DocumentsContract.isDocumentUri(context, rootUri)) {
                    DocumentsContract.getDocumentId(rootUri)
                } else {
                    DocumentsContract.getTreeDocumentId(rootUri)
                }
            } catch (_: Exception) {
                null
            }

            if (rootDocId != null && DocumentsContract.isTreeUri(rootUri)) {
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                )
                val queue = ArrayDeque<Triple<String, String, Int>>()
                queue.addLast(Triple(rootDocId, rootLabel, 0))
                var visited = 0

                while (queue.isNotEmpty() && visited < MAX_SCAN_DIRS_PER_ROOT && SystemClock.elapsedRealtime() < deadlineMs) {
                    val (docId, folderLabel, depth) = queue.removeFirst()
                    visited++
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(rootUri, docId)
                    try {
                        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                            val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                            val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                            val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                            while (cursor.moveToNext() && SystemClock.elapsedRealtime() < deadlineMs) {
                                val childId = if (idCol >= 0) cursor.getString(idCol) else null
                                val childName = if (nameCol >= 0) cursor.getString(nameCol) else null
                                if (childId.isNullOrBlank() || childName.isNullOrBlank()) continue
                                if (childName.startsWith(".")) continue
                                val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                    if (shouldEnterSubdir(childName, depth)) {
                                        queue.addLast(Triple(childId, childName, depth + 1))
                                    }
                                } else if (childName.endsWith(".mp3", ignoreCase = true)) {
                                    val childUri = DocumentsContract.buildDocumentUriUsingTree(rootUri, childId)
                                    addTrack(
                                        name = childName,
                                        folderLabel = folderLabel,
                                        uriString = childUri.toString(),
                                        dedupeKey = "$childId|$childName"
                                    )
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Fast SAF query failed for $docId", e)
                    }
                }
                return
            }

            // Fallback for non-tree document URIs
            val doc = DocumentFile.fromTreeUri(context, rootUri) ?: DocumentFile.fromSingleUri(context, rootUri)
            val children = try {
                doc?.listFiles().orEmpty()
            } catch (_: Exception) {
                emptyArray()
            }
            for (child in children) {
                val childName = child.name ?: continue
                if (!child.isDirectory && childName.endsWith(".mp3", ignoreCase = true)) {
                    addTrack(
                        name = childName,
                        folderLabel = rootLabel,
                        uriString = child.uri.toString(),
                        dedupeKey = child.uri.toString()
                    )
                }
            }
        }

        for (root in roots) {
            if (SystemClock.elapsedRealtime() >= deadlineMs) break
            if (!root.isDirectory) continue
            val directPath = (if (root.uri.scheme == "file") root.uri.path else null) ?: root.path
            val directDir = if (directPath.isNotBlank()) File(directPath) else null
            if (directDir != null && directDir.isDirectory && directDir.canRead()) {
                scanPosixDir(directDir)
            } else {
                val label = root.name.ifBlank { fallbackLabel }
                scanSafTree(root.uri, label)
            }
        }

        return results.sortedBy { it.title.lowercase() }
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
        val selectedTrackId = settingsManager.readAloudBgMusicTrackUri.lastValue
        startedWithTempFallback = selectedTrackId.isBlank() && availableTracks.isEmpty() && !hasCompletedInitialScan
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
