package ru.itmo.storemini.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesLocalDataSourceTest {

    @Test
    fun `toggleFavorite removes selected id and keeps other favorites test`() = runTest {
        val dataSource = favoritesLocalDataSource()
        dataSource.toggleFavorite("app-1")
        dataSource.toggleFavorite("app-2")

        dataSource.toggleFavorite("app-1")

        assertEquals(setOf("app-2"), dataSource.favoriteIds.value)
    }

    @Test
    fun `favoriteIds are restored from database test`() = runTest {
        val dao = FakeFavoritesDao()
        dao.insert(FavoriteEntity("app-1"))
        dao.insert(FavoriteEntity("app-2"))

        val dataSource = favoritesLocalDataSource(dao)

        assertEquals(setOf("app-1", "app-2"), dataSource.favoriteIds.value)
    }

    @Test
    fun `toggleFavorite persists change in database test`() = runTest {
        val dao = FakeFavoritesDao()
        val dataSource = favoritesLocalDataSource(dao)

        dataSource.toggleFavorite("app-1")

        assertEquals(listOf("app-1"), dao.getFavoriteIds().first())
    }
}
