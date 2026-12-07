package ru.itmo.storemini.domain.catalog

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import ru.itmo.storemini.appSummary
import ru.itmo.storemini.domain.applist.AppListRepository
import ru.itmo.storemini.domain.favorites.FavoritesRepository

class GetAppsUseCaseTest {
    private val appListRepository = mock<AppListRepository>()
    private val favoritesRepository = mock<FavoritesRepository>()
    private val useCase = GetAppsUseCase(appListRepository, favoritesRepository)

    @Test
    fun `all apps mode returns apps from catalog repository test`() = runTest {
        whenever(appListRepository.getApps())
            .thenReturn(listOf(appSummary("app-1"), appSummary("app-2")))

        val result = useCase(favoritesOnly = false)

        assertEquals(listOf("app-1", "app-2"), result.map { it.id })
    }

    @Test
    fun `all apps mode does not load favorites test`() = runTest {
        useCase(favoritesOnly = false)

        verify(favoritesRepository, never()).getFavoriteApps()
    }

    @Test
    fun `favorites mode returns apps from favorites repository test`() = runTest {
        whenever(favoritesRepository.getFavoriteApps())
            .thenReturn(listOf(appSummary("app-2", isFavorite = true)))

        val result = useCase(favoritesOnly = true)

        assertEquals(listOf("app-2"), result.map { it.id })
    }

    @Test
    fun `favorites mode does not load catalog test`() = runTest {
        useCase(favoritesOnly = true)

        verify(appListRepository, never()).getApps()
    }
}
