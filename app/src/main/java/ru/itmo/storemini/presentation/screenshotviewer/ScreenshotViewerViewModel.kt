package ru.itmo.storemini.presentation.screenshotviewer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.itmo.storemini.domain.appdetails.AppDetailsRepository

@HiltViewModel
class ScreenshotViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val appDetailsRepository: AppDetailsRepository,
) : ViewModel() {

    private val appId: String = checkNotNull(savedStateHandle["appId"])
    private val startIndex: Int = checkNotNull(savedStateHandle["index"])

    private val _state = MutableStateFlow<ScreenshotViewerState>(ScreenshotViewerState.Loading)
    val state = _state.asStateFlow()

    init {
        loadScreenshots()
    }

    fun loadScreenshots() {
        viewModelScope.launch {
            try {
                val urls = (
                    appDetailsRepository.getCachedAppById(appId)
                        ?: appDetailsRepository.getAppById(appId)
                    )?.screenshotUrls.orEmpty()
                _state.value = if (urls.isEmpty()) {
                    ScreenshotViewerState.Error
                } else {
                    ScreenshotViewerState.Content(
                        urls = urls,
                        index = startIndex.coerceIn(0, urls.lastIndex),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = ScreenshotViewerState.Error
            }
        }
    }

    fun onPrevious() {
        _state.update { currentState ->
            (currentState as? ScreenshotViewerState.Content)
                ?.let { it.copy(index = (it.index - 1).coerceAtLeast(0)) }
                ?: currentState
        }
    }

    fun onNext() {
        _state.update { currentState ->
            (currentState as? ScreenshotViewerState.Content)
                ?.let { it.copy(index = (it.index + 1).coerceAtMost(it.urls.lastIndex)) }
                ?: currentState
        }
    }
}
