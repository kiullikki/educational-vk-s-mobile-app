package ru.itmo.storemini.presentation.applist

import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.Answers
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import ru.itmo.storemini.MainDispatcherRule
import ru.itmo.storemini.appSummary
import ru.itmo.storemini.domain.applist.AppListRepository
import ru.itmo.storemini.domain.catalog.ApplyFavoriteStatusUseCase
import ru.itmo.storemini.domain.catalog.ApplyRatingsUseCase
import ru.itmo.storemini.domain.catalog.GetAppsUseCase
import ru.itmo.storemini.domain.catalog.ShouldReloadFavoritesUseCase
import ru.itmo.storemini.domain.favorites.FavoritesRepository

@OptIn(ExperimentalCoroutinesApi::class)
class AppListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val favoriteIdsFlow = MutableStateFlow<Set<String>>(emptySet())

    private val appListRepository = mock<AppListRepository>()
    private val favoritesRepository =
        mock<FavoritesRepository>(defaultAnswer = Answers.RETURNS_MOCKS).apply {
            whenever(favoriteIds).thenReturn(favoriteIdsFlow)
        }

    private fun viewModel(): AppListViewModel = AppListViewModel(
        appListRepository = appListRepository,
        favoritesRepository = favoritesRepository,
        getAppsUseCase = GetAppsUseCase(appListRepository, favoritesRepository),
        applyFavoriteStatusUseCase = ApplyFavoriteStatusUseCase(),
        applyRatingsUseCase = ApplyRatingsUseCase(),
        shouldReloadFavoritesUseCase = ShouldReloadFavoritesUseCase(),
    )

    private suspend fun stubCatalog() {
        whenever(appListRepository.getApps())
            .thenReturn(listOf(appSummary("app-1"), appSummary("app-2")))
        whenever(appListRepository.loadRatingsSequentially(any())).thenReturn(emptyMap())
        whenever(appListRepository.loadRatingsInParallel(any())).thenReturn(emptyMap())
    }

    @Test
    fun `loadApps shows loaded apps test`() = runTest(mainDispatcherRule.testDispatcher) {
        stubCatalog()

        val state = viewModel().state.value as AppListState.Content

        assertEquals(listOf("app-1", "app-2"), state.apps.map { it.id })
    }

    @Test
    fun `loadApps applies loaded ratings test`() = runTest(mainDispatcherRule.testDispatcher) {
        whenever(appListRepository.getApps()).thenReturn(listOf(appSummary("app-1")))
        whenever(appListRepository.loadRatingsSequentially(any()))
            .thenReturn(mapOf("app-1" to 4.5f))
        whenever(appListRepository.loadRatingsInParallel(any()))
            .thenReturn(mapOf("app-1" to 4.7f))

        val state = viewModel().state.value as AppListState.Content

        assertEquals(4.7f, state.apps.first().rating)
    }

    @Test
    fun `loadApps shows error when catalog request fails test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            whenever(appListRepository.getApps()).thenAnswer { throw IOException("unavailable") }

            assertEquals(
                AppListState.Error(favoritesOnly = false),
                viewModel().state.value,
            )
        }

    @Test
    fun `rating loading failure keeps loaded content test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            whenever(appListRepository.getApps()).thenReturn(listOf(appSummary("app-1")))
            whenever(appListRepository.loadRatingsSequentially(any()))
                .thenAnswer { throw IOException("ratings unavailable") }

            val state = viewModel().state.value

            assertTrue(state is AppListState.Content)
        }

    @Test
    fun `rating loading failure sends error event test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            whenever(appListRepository.getApps()).thenReturn(listOf(appSummary("app-1")))
            whenever(appListRepository.loadRatingsSequentially(any()))
                .thenAnswer { throw IOException("ratings unavailable") }
            val viewModel = viewModel()

            assertEquals(AppListEvent.Error, viewModel.events.first())
        }

    @Test
    fun `onTabSelected switches content to favorites tab test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubCatalog()
            favoriteIdsFlow.value = setOf("app-2")
            whenever(favoritesRepository.getFavoriteApps())
                .thenReturn(listOf(appSummary("app-2", isFavorite = true)))
            val viewModel = viewModel()

            viewModel.onTabSelected(favoritesOnly = true)

            val state = viewModel.state.value as AppListState.Content
            assertTrue(state.favoritesOnly)
        }

    @Test
    fun `onTabSelected loads favorite apps test`() = runTest(mainDispatcherRule.testDispatcher) {
        stubCatalog()
        favoriteIdsFlow.value = setOf("app-2")
        whenever(favoritesRepository.getFavoriteApps())
            .thenReturn(listOf(appSummary("app-2", isFavorite = true)))
        val viewModel = viewModel()

        viewModel.onTabSelected(favoritesOnly = true)

        val state = viewModel.state.value as AppListState.Content
        assertEquals(listOf("app-2"), state.apps.map { it.id })
    }

    @Test
    fun `new favorite marks app on all apps tab test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubCatalog()
            val viewModel = viewModel()

            favoriteIdsFlow.value = setOf("app-2")

            val state = viewModel.state.value as AppListState.Content
            assertEquals(listOf(false, true), state.apps.map { it.isFavorite })
        }

    @Test
    fun `new favorite reloads apps on favorites tab test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubCatalog()
            favoriteIdsFlow.value = setOf("app-1")
            whenever(favoritesRepository.getFavoriteApps())
                .thenReturn(
                    listOf(appSummary("app-1", isFavorite = true)),
                    listOf(
                        appSummary("app-1", isFavorite = true),
                        appSummary("app-2", isFavorite = true),
                    ),
                )
            val viewModel = viewModel()
            viewModel.onTabSelected(favoritesOnly = true)

            favoriteIdsFlow.value = setOf("app-1", "app-2")

            val state = viewModel.state.value as AppListState.Content
            assertEquals(listOf("app-1", "app-2"), state.apps.map { it.id })
        }

    @Test
    fun `toggleFavorite failure sends error event test`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubCatalog()
            whenever(favoritesRepository.toggleFavorite("app-1"))
                .thenAnswer { throw IOException("unavailable") }
            val viewModel = viewModel()

            viewModel.toggleFavorite("app-1")

            assertEquals(AppListEvent.Error, viewModel.events.first())
        }
}
