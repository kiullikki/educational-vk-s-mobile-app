package ru.itmo.storemini.data

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.argThat
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class FavoritesLocalDataSourceTest {

    @Test
    fun `toggleFavorite removes selected id and keeps other favorites test`() = runTest {
        val dao = mock<FavoritesDao>()
        whenever(dao.getFavoriteIds()).thenReturn(flowOf(emptyList()))
        whenever(dao.exists("app-1")).thenReturn(false, true)
        whenever(dao.exists("app-2")).thenReturn(false)
        val dataSource = favoritesLocalDataSource(dao)

        dataSource.toggleFavorite("app-1")
        dataSource.toggleFavorite("app-2")
        dataSource.toggleFavorite("app-1")

        assertEquals(setOf("app-2"), dataSource.favoriteIds.value)
    }

    @Test
    fun `favoriteIds are restored from database test`() = runTest {
        val dao = mock<FavoritesDao>()
        whenever(dao.getFavoriteIds()).thenReturn(flowOf(listOf("app-1", "app-2")))

        val dataSource = favoritesLocalDataSource(dao)

        assertEquals(setOf("app-1", "app-2"), dataSource.favoriteIds.value)
    }

    @Test
    fun `toggleFavorite persists change in database test`() = runTest {
        val dao = mock<FavoritesDao>()
        whenever(dao.getFavoriteIds()).thenReturn(flowOf(emptyList()))
        whenever(dao.exists("app-1")).thenReturn(false)
        val dataSource = favoritesLocalDataSource(dao)

        dataSource.toggleFavorite("app-1")

        verify(dao).insert(argThat { appId == "app-1" })
    }
}
