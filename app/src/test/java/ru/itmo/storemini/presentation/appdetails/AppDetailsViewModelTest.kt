package ru.itmo.storemini.presentation.appdetails

import androidx.lifecycle.SavedStateHandle
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.Answers
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import ru.itmo.storemini.MainDispatcherRule
import ru.itmo.storemini.appDetails
import ru.itmo.storemini.appSummary
import ru.itmo.storemini.domain.appdetails.AppDetails
import ru.itmo.storemini.domain.appdetails.AppDetailsRepository
import ru.itmo.storemini.domain.favorites.FavoritesRepository

@OptIn(ExperimentalCoroutinesApi::class)
class AppDetailsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val appDetailsRepository = mock<AppDetailsRepository>()
    private val favoritesRepository =
        mock<FavoritesRepository>(defaultAnswer = Answers.RETURNS_MOCKS).apply {
            whenever(favoriteIds).thenReturn(MutableStateFlow(emptySet()))
        }

    private fun viewModel(): AppDetailsViewModel = AppDetailsViewModel(
        savedStateHandle = SavedStateHandle(mapOf("appId" to "app-1")),
        appDetailsRepository = appDetailsRepository,
        favoritesRepository = favoritesRepository,
    )

    private suspend fun stubContent(details: AppDetails = appDetails("app-1")) {
        whenever(appDetailsRepository.getAppById("app-1")).thenReturn(details)
        whenever(appDetailsRepository.getShowcaseApps("app-1")).thenReturn(emptyList())
        whenever(appDetailsRepository.observeAppDetails("app-1")).thenReturn(flowOf(details))
    }

    @Test
    fun `loadApp shows loaded app test`() = runTest(mainDispatcherRule.testDispatcher) {
        stubContent()

        val state = viewModel().state.value as AppDetailsState.Content

        assertEquals("app-1", state.app.id)
    }

    @Test
    fun `loadApp shows loaded showcase apps test`() = runTest(mainDispatcherRule.testDispatcher) {
        stubContent()
        whenever(appDetailsRepository.getShowcaseApps("app-1"))
            .thenReturn(listOf(appSummary("s-1"), appSummary("s-2")))

        val state = viewModel().state.value as AppDetailsState.Content

        assertEquals(listOf("s-1", "s-2"), state.showcaseApps.map { it.id })
    }

    @Test
    fun `loadApp keeps content when showcase loading fails test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubContent()
            whenever(appDetailsRepository.getShowcaseApps("app-1"))
                .thenAnswer { throw IOException("showcase unavailable") }

            val state = viewModel().state.value as AppDetailsState.Content

            assertTrue(state.showcaseError)
        }

    @Test
    fun `loadApp shows error when details request fails test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            whenever(appDetailsRepository.getAppById("app-1"))
                .thenAnswer { throw IOException("unavailable") }
            whenever(appDetailsRepository.observeAppDetails("app-1")).thenReturn(emptyFlow())

            assertEquals(AppDetailsState.Error, viewModel().state.value)
        }

    @Test
    fun `loadApp shows not found for missing app test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            whenever(appDetailsRepository.getAppById("app-1")).thenReturn(null)
            whenever(appDetailsRepository.observeAppDetails("app-1")).thenReturn(emptyFlow())

            assertEquals(AppDetailsState.NotFound, viewModel().state.value)
        }

    @Test
    fun `cached details do not overwrite not found state test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val detailsFlow = MutableSharedFlow<AppDetails>()
            whenever(appDetailsRepository.observeAppDetails("app-1")).thenReturn(detailsFlow)
            whenever(appDetailsRepository.getAppById("app-1")).thenReturn(null)
            val viewModel = viewModel()
            assertEquals(AppDetailsState.NotFound, viewModel.state.value)

            detailsFlow.emit(appDetails("app-1"))

            assertEquals(AppDetailsState.NotFound, viewModel.state.value)
        }

    @Test
    fun `toggleWishlist calls repository test`() = runTest(mainDispatcherRule.testDispatcher) {
        stubContent()

        viewModel().toggleWishlist()

        verify(appDetailsRepository).toggleWishlist("app-1")
    }

    @Test
    fun `toggleWishlist failure sends error event test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubContent()
            whenever(appDetailsRepository.toggleWishlist("app-1"))
                .thenAnswer { throw IOException("unavailable") }
            val viewModel = viewModel()

            viewModel.toggleWishlist()

            assertEquals(AppDetailsEvent.Error, viewModel.events.first())
        }

    @Test
    fun `onInstallClick completes installation test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubContent()
            val viewModel = viewModel()

            viewModel.onInstallClick()
            advanceUntilIdle()

            val state = viewModel.state.value as AppDetailsState.Content
            assertEquals(InstallState.Installed, state.installState)
        }

    @Test
    fun `onInstallClick cancels running installation test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubContent()
            val viewModel = viewModel()

            viewModel.onInstallClick()
            viewModel.onInstallClick()

            val state = viewModel.state.value as AppDetailsState.Content
            assertEquals(InstallState.NotInstalled, state.installState)
        }
}
