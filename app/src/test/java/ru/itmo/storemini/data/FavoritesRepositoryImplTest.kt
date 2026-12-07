package ru.itmo.storemini.data

import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.Answers
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import ru.itmo.storemini.catalogItemDto

class FavoritesRepositoryImplTest {
    private val api = mock<StoreApi>()
    private val favoritesDataSource =
        mock<FavoritesLocalDataSource>(defaultAnswer = Answers.RETURNS_MOCKS).apply {
            whenever(favoriteIds).thenReturn(MutableStateFlow(emptySet()))
        }
    private val repository = FavoritesRepositoryImpl(api, favoritesDataSource)

    @Test
    fun `getFavoriteApps returns empty list when favorites are empty test`() = runTest {

        val result = repository.getFavoriteApps()

        assertTrue(result.isEmpty())
    }

    @Test
    fun `getFavoriteApps does not request catalog when favorites are empty test`() = runTest {

        repository.getFavoriteApps()

        verify(api, never()).getCatalog()
    }

    @Test
    fun `getFavoriteApps returns only favorite apps test`() = runTest {
        whenever(api.getCatalog()).thenReturn(
            listOf(
                catalogItemDto("app-1"),
                catalogItemDto("app-2"),
                catalogItemDto("app-3"),
            )
        )
        whenever(favoritesDataSource.favoriteIds)
            .thenReturn(MutableStateFlow(setOf("app-1", "app-3")))

        val result = repository.getFavoriteApps()

        assertEquals(listOf("app-1", "app-3"), result.map { it.id })
    }

    @Test
    fun `getFavoriteApps marks returned apps as favorite test`() = runTest {
        whenever(api.getCatalog()).thenReturn(
            listOf(
                catalogItemDto("app-1"),
                catalogItemDto("app-3"),
            )
        )
        whenever(favoritesDataSource.favoriteIds)
            .thenReturn(MutableStateFlow(setOf("app-1", "app-3")))

        val result = repository.getFavoriteApps()

        assertEquals(listOf(true, true), result.map { it.isFavorite })
    }

    @Test
    fun `getFavoriteApps propagates catalog loading errors test`() = runTest {
        whenever(favoritesDataSource.favoriteIds)
            .thenReturn(MutableStateFlow(setOf("app-1")))
        val expectedError = IOException("catalog is unavailable")
        whenever(api.getCatalog()).thenAnswer { throw expectedError }

        try {
            repository.getFavoriteApps()
            fail("Expected IOException")
        } catch (e: IOException) {
            assertSame(expectedError, e)
        }
    }
}
