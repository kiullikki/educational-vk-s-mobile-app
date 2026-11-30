package ru.itmo.storemini.presentation.appdetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.BUFFERED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import ru.itmo.storemini.domain.appdetails.AppDetailsRepository
import ru.itmo.storemini.domain.catalog.AppSummary
import ru.itmo.storemini.domain.favorites.FavoritesRepository

@HiltViewModel
class AppDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val appDetailsRepository: AppDetailsRepository,
    private val favoritesRepository: FavoritesRepository,
) : ViewModel() {

    private val appId: String = checkNotNull(savedStateHandle["appId"])

    private val _state = MutableStateFlow<AppDetailsState>(AppDetailsState.Loading)
    val state = _state.asStateFlow()

    private val _events = Channel<AppDetailsEvent>(BUFFERED)
    val events = _events.receiveAsFlow()

    private var loadJob: Job? = null
    private var installJob: Job? = null

    private var showcaseApps: List<AppSummary> = emptyList()
    private var showcaseError: Boolean = false

    init {
        observeAppDetails()
        loadApp()
        observeFavoriteIds()
    }

    fun loadApp() {
        installJob?.cancel()
        installJob = null
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { current ->
                (current as? AppDetailsState.Content) ?: AppDetailsState.Loading
            }
            try {
                supervisorScope {
                    val appDeferred = async { appDetailsRepository.getAppById(appId) }
                    val showcaseDeferred = async { appDetailsRepository.getShowcaseApps(appId) }

                    val app = appDeferred.await()
                    if (app == null) {
                        showcaseDeferred.cancel()
                        _state.value = AppDetailsState.NotFound
                        return@supervisorScope
                    }

                    val showcase = try {
                        showcaseDeferred.await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }

                    val favoriteIds = favoritesRepository.favoriteIds.value
                    showcaseApps = showcase.orEmpty().map {
                        it.copy(isFavorite = it.id in favoriteIds)
                    }
                    showcaseError = showcase == null
                    updateContent {
                        it.copy(showcaseApps = showcaseApps, showcaseError = showcaseError)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = AppDetailsState.Error
            }
        }
    }

    fun onInstallClick() {
        val current = _state.value as? AppDetailsState.Content ?: return

        if (current.installState is InstallState.Installing) {
            installJob?.cancel()
            installJob = null
            updateContent { it.copy(installState = InstallState.NotInstalled) }
        } else if (current.installState == InstallState.NotInstalled) {
            val job = viewModelScope.launch {
                emulateInstall()
            }
            installJob = job
            job.invokeOnCompletion {
                if (installJob === job) installJob = null
            }
        }
    }

    private suspend fun emulateInstall() {
        updateContent { it.copy(installState = InstallState.Installing(progress = 0)) }
        for (progress in 5..100 step 5) {
            delay(150)
            updateContent {
                it.copy(installState = InstallState.Installing(progress))
            }
        }
        updateContent { it.copy(installState = InstallState.Installed) }
    }

    fun toggleFavorite(appId: String) {
        viewModelScope.launch {
            try {
                favoritesRepository.toggleFavorite(appId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(AppDetailsEvent.Error)
            }
        }
    }

    fun toggleWishlist() {
        viewModelScope.launch {
            try {
                appDetailsRepository.toggleWishlist(appId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(AppDetailsEvent.Error)
            }
        }
    }

    private fun observeAppDetails() {
        viewModelScope.launch {
            appDetailsRepository.observeAppDetails(appId)
                .catch { _state.value = AppDetailsState.Error }
                .collect { appDetails ->
                    _state.update { current ->
                        when {
                            current is AppDetailsState.NotFound -> current
                            current is AppDetailsState.Content ->
                                current.copy(app = appDetails)
                            else -> AppDetailsState.Content(
                                app = appDetails,
                                showcaseApps = showcaseApps,
                                showcaseError = showcaseError,
                            )
                        }
                    }
                }
        }
    }

    private fun observeFavoriteIds() {
        viewModelScope.launch {
            favoritesRepository.favoriteIds.collect(::applyFavoriteIds)
        }
    }

    private fun applyFavoriteIds(favoriteIds: Set<String>) {
        showcaseApps = showcaseApps.map {
            it.copy(isFavorite = it.id in favoriteIds)
        }
        updateContent { it.copy(showcaseApps = showcaseApps) }
    }

    private fun updateContent(
        transform: (AppDetailsState.Content) -> AppDetailsState.Content,
    ) {
        _state.update { currentState ->
            (currentState as? AppDetailsState.Content)?.let(transform) ?: currentState
        }
    }
}
