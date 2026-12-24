package ru.itmo.storemini.presentation.screenshotviewer

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ScreenshotViewerState {
    data object Loading : ScreenshotViewerState

    data object Error : ScreenshotViewerState

    data class Content(
        val urls: List<String>,
        val index: Int,
    ) : ScreenshotViewerState
}
