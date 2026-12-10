package com.sonorastream.app.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class LocalPlaylist(
    val id: String,
    val name: String,
    val tracks: List<PlayableItem>,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

enum class OfflineDownloadStatus {
    NONE,
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

@Immutable
data class OfflineDownloadItem(
    val item: PlayableItem,
    val status: OfflineDownloadStatus,
    val progressPercent: Int,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val localFilePath: String?
)

enum class PlaylistSortOrder {
    RECENT,
    TITLE,
    ARTIST,
    DURATION
}

enum class ShelfViewMode {
    COVERS,
    SPINES
}
