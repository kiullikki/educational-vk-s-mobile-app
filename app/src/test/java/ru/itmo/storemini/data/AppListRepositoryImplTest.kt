package ru.itmo.storemini.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Answers
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import ru.itmo.storemini.catalogItemDto

@OptIn(ExperimentalCoroutinesApi::class)
class AppListRepositoryImplTest {
    private val api = mock<StoreApi>()
    private val favoritesDataSource =
        mock<FavoritesLocalDataSource>(defaultAnswer = Answers.RETURNS_MOCKS).apply {
            whenever(favoriteIds).thenReturn(MutableStateFlow(emptySet()))
        }

    @Test
    fun `getApps maps catalog items to domain test`() = runTest {
        whenever(api.getCatalog())
            .thenReturn(listOf(catalogItemDto("app-1"), catalogItemDto("app-2")))
        val repository = AppListRepositoryImpl(api, FakeRatingApi(), favoritesDataSource)

        val result = repository.getApps()

        assertEquals(listOf("app-1", "app-2"), result.map { it.id })
        assertEquals("App app-1", result.first().name)
    }

    @Test
    fun `getApps marks favorite apps test`() = runTest {
        whenever(api.getCatalog())
            .thenReturn(listOf(catalogItemDto("app-1"), catalogItemDto("app-2")))
        whenever(favoritesDataSource.favoriteIds)
            .thenReturn(MutableStateFlow(setOf("app-2")))
        val repository = AppListRepositoryImpl(api, FakeRatingApi(), favoritesDataSource)

        val result = repository.getApps()

        assertEquals(listOf(false, true), result.map { it.isFavorite })
    }

    @Test
    fun `loadRatingsSequentially requests ratings in input order test`() = runTest {
        val ratingApi = FakeRatingApi(delayMillis = 1000)
        val repository = AppListRepositoryImpl(api, ratingApi, favoritesDataSource)

        repository.loadRatingsSequentially(listOf("app-2", "app-1", "app-3"))

        assertEquals(listOf("app-2", "app-1", "app-3"), ratingApi.calls)
    }

    @Test
    fun `loadRatingsSequentially returns ratings by id test`() = runTest {
        val ratingApi = FakeRatingApi(
            ratings = mapOf("app-1" to 4.1f, "app-2" to 4.2f, "app-3" to 4.3f),
        )
        val repository = AppListRepositoryImpl(api, ratingApi, favoritesDataSource)

        val result = repository.loadRatingsSequentially(listOf("app-2", "app-1", "app-3"))

        assertEquals(
            mapOf("app-2" to 4.2f, "app-1" to 4.1f, "app-3" to 4.3f),
            result,
        )
    }

    @Test
    fun `loadRatingsSequentially waits for each rating response test`() = runTest {
        val ratingApi = FakeRatingApi(delayMillis = 1000)
        val repository = AppListRepositoryImpl(api, ratingApi, favoritesDataSource)

        repository.loadRatingsSequentially(listOf("app-2", "app-1", "app-3"))

        assertEquals(3000, testScheduler.currentTime)
    }

    @Test
    fun `loadRatingsInParallel requests all ratings test`() = runTest {
        val ratingApi = FakeRatingApi(delayMillis = 1000)
        val repository = AppListRepositoryImpl(api, ratingApi, favoritesDataSource)

        repository.loadRatingsInParallel(listOf("app-1", "app-2", "app-3"))

        assertEquals(setOf("app-1", "app-2", "app-3"), ratingApi.calls.toSet())
    }

    @Test
    fun `loadRatingsInParallel returns ratings by id test`() = runTest {
        val ratingApi = FakeRatingApi(
            ratings = mapOf("app-1" to 4.1f, "app-2" to 4.2f, "app-3" to 4.3f),
        )
        val repository = AppListRepositoryImpl(api, ratingApi, favoritesDataSource)

        val result = repository.loadRatingsInParallel(listOf("app-1", "app-2", "app-3"))

        assertEquals(
            mapOf("app-1" to 4.1f, "app-2" to 4.2f, "app-3" to 4.3f),
            result,
        )
    }

    @Test
    fun `loadRatingsInParallel does not wait for each rating response test`() = runTest {
        val ratingApi = FakeRatingApi(delayMillis = 1000)
        val repository = AppListRepositoryImpl(api, ratingApi, favoritesDataSource)

        repository.loadRatingsInParallel(listOf("app-1", "app-2", "app-3"))

        assertEquals(1000, testScheduler.currentTime)
    }
}
