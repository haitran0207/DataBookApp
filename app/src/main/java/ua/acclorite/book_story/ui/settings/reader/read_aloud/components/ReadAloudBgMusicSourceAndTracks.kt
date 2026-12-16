package ua.acclorite.book_story.ui.settings.reader.read_aloud.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.anggrayudi.storage.file.DocumentFileCompat
import com.anggrayudi.storage.file.getBasePath
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import ua.acclorite.book_story.R
import ua.acclorite.book_story.data.service.BgMusicTrack
import ua.acclorite.book_story.data.service.ReadAloudBackgroundMusicPlayer
import ua.acclorite.book_story.ui.common.components.common.StyledText
import ua.acclorite.book_story.ui.common.components.progress_indicator.CircularProgressIndicator
import ua.acclorite.book_story.ui.common.helpers.LocalSettings
import ua.acclorite.book_story.ui.common.helpers.showToast
import ua.acclorite.book_story.ui.settings.components.SettingsSubcategoryTitle

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReadAloudBgMusicEntryPoint {
    fun bgMusicPlayer(): ReadAloudBackgroundMusicPlayer
}

@Composable
fun rememberReadAloudBgMusicPlayer(): ReadAloudBackgroundMusicPlayer {
    val context = LocalContext.current
    return remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ReadAloudBgMusicEntryPoint::class.java
        ).bgMusicPlayer()
    }
}

@Composable
fun ReadAloudBgMusicFolderOption() {
    val context = LocalContext.current
    val settings = LocalSettings.current
    val bgMusicPlayer = rememberReadAloudBgMusicPlayer()

    val customFolderUri = settings.readAloudBgMusicFolderUri.value
    val customFolderName = settings.readAloudBgMusicFolderName.value

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult

        val uriString = uri.toString()
        val alreadyPersisted = context.contentResolver?.persistedUriPermissions?.any {
            it.uri == uri
        } ?: false

        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Release previously owned music-only URI if we are replacing it
        val previousOwnedUri = settings.readAloudBgMusicOwnedUri.lastValue
        if (
            previousOwnedUri.isNotBlank() &&
            previousOwnedUri != uriString &&
            previousOwnedUri != settings.customCacheUri.lastValue
        ) {
            try {
                context.contentResolver.releasePersistableUriPermission(
                    previousOwnedUri.toUri(),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }

        if (!alreadyPersisted) {
            settings.readAloudBgMusicOwnedUri.update(uriString)
        } else if (previousOwnedUri == uriString) {
            // Keep existing ownership unchanged
        } else {
            settings.readAloudBgMusicOwnedUri.update("")
        }

        val displayPath = try {
            DocumentFileCompat.fromUri(context, uri)?.getBasePath(context).orEmpty()
        } catch (_: Exception) {
            ""
        }.ifBlank { uri.lastPathSegment ?: uriString }

        settings.readAloudBgMusicFolderUri.update(uriString)
        settings.readAloudBgMusicFolderName.update(displayPath)
        settings.readAloudBgMusicTrackUri.update("")
        bgMusicPlayer.refreshTracks()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        SettingsSubcategoryTitle(
            title = stringResource(id = R.string.read_aloud_bg_music_folder),
            padding = 0.dp
        )
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                StyledText(
                    text = if (customFolderUri.isBlank()) {
                        stringResource(id = R.string.read_aloud_bg_music_folder_default)
                    } else {
                        customFolderName.ifBlank { customFolderUri }
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 2
                )
                IconButton(
                    onClick = { bgMusicPlayer.refreshTracks() },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(id = R.string.read_aloud_bg_music_refresh),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            try {
                                folderPickerLauncher.launch(null)
                            } catch (e: Exception) {
                                e.printStackTrace()
                                context
                                    .getString(R.string.error_no_file_manager_app)
                                    .showToast(context, longToast = false)
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    StyledText(
                        text = stringResource(id = R.string.read_aloud_bg_music_choose_folder),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                if (customFolderUri.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val ownedUri = settings.readAloudBgMusicOwnedUri.lastValue
                                if (
                                    ownedUri.isNotBlank() &&
                                    ownedUri == customFolderUri &&
                                    ownedUri != settings.customCacheUri.lastValue
                                ) {
                                    try {
                                        context.contentResolver.releasePersistableUriPermission(
                                            ownedUri.toUri(),
                                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        )
                                    } catch (_: Exception) {
                                    }
                                }
                                settings.readAloudBgMusicOwnedUri.update("")
                                settings.readAloudBgMusicFolderUri.update("")
                                settings.readAloudBgMusicFolderName.update("")
                                settings.readAloudBgMusicTrackUri.update("")
                                bgMusicPlayer.refreshTracks()
                            }
                            .padding(vertical = 4.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Clear,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StyledText(
                            text = stringResource(id = R.string.read_aloud_bg_music_reset_folder),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReadAloudBgMusicTrackSelector() {
    val settings = LocalSettings.current
    val bgMusicPlayer = rememberReadAloudBgMusicPlayer()

    val tracks by bgMusicPlayer.tracks.collectAsState()
    val isScanning by bgMusicPlayer.isScanning.collectAsState()
    val selectedTrackUri = settings.readAloudBgMusicTrackUri.value

    LaunchedEffect(Unit) {
        bgMusicPlayer.refreshTracks()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SettingsSubcategoryTitle(
                title = stringResource(id = R.string.read_aloud_bg_music_tracks),
                padding = 0.dp
            )
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        if (tracks.isEmpty()) {
            StyledText(
                text = stringResource(id = R.string.read_aloud_bg_music_no_mp3_hint),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            BgMusicTrackItem(
                title = stringResource(id = R.string.read_aloud_bg_music_builtin),
                subtitle = stringResource(id = R.string.default_string),
                selected = true,
                onClick = {
                    settings.readAloudBgMusicTrackUri.update("")
                }
            )
        } else {
            BgMusicTrackItem(
                title = stringResource(id = R.string.read_aloud_bg_music_auto_all, tracks.size),
                subtitle = null,
                selected = selectedTrackUri.isBlank(),
                onClick = {
                    settings.readAloudBgMusicTrackUri.update("")
                }
            )

            tracks.forEach { track: BgMusicTrack ->
                BgMusicTrackItem(
                    title = track.title,
                    subtitle = track.subtitle,
                    selected = selectedTrackUri == track.id,
                    onClick = {
                        settings.readAloudBgMusicTrackUri.update(track.id)
                    }
                )
            }

            BgMusicTrackItem(
                title = stringResource(id = R.string.read_aloud_bg_music_builtin),
                subtitle = stringResource(id = R.string.default_string),
                selected = selectedTrackUri == ReadAloudBackgroundMusicPlayer.BUILTIN_TRACK_ID,
                onClick = {
                    settings.readAloudBgMusicTrackUri.update(
                        ReadAloudBackgroundMusicPlayer.BUILTIN_TRACK_ID
                    )
                }
            )
        }
    }
}

@Composable
private fun BgMusicTrackItem(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick
        )
        Icon(
            imageVector = Icons.Outlined.MusicNote,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(modifier = Modifier.weight(1f)) {
            StyledText(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                ),
                maxLines = 1
            )
            if (!subtitle.isNullOrBlank()) {
                StyledText(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1
                )
            }
        }
    }
}
