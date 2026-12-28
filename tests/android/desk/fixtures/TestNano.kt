package com.google.mlkit.genai.common

// Keep the app's status handling intact without installing Google Play Services.
object FeatureStatus {
    const val UNAVAILABLE = 0
    const val DOWNLOADABLE = 1
    const val DOWNLOADING = 2
    const val AVAILABLE = 3
}

sealed class DownloadStatus {
    data class DownloadProgress(val totalBytesDownloaded: Long) : DownloadStatus()
    data class DownloadFailed(val e: Exception) : DownloadStatus()
    object DownloadCompleted : DownloadStatus()
}
