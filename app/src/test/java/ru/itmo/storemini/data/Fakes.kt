package ru.itmo.storemini.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher

@OptIn(ExperimentalCoroutinesApi::class)
fun favoritesLocalDataSource(dao: FavoritesDao) =
    FavoritesLocalDataSource(dao, CoroutineScope(UnconfinedTestDispatcher()))

class FakeRatingApi(
    private val delayMillis: Long = 0,
    private val ratings: Map<String, Float> = emptyMap(),
) : RatingApi {
    val calls = mutableListOf<String>()

    override suspend fun getRating(id: String): Float {
        calls += id
        if (delayMillis > 0) delay(delayMillis)
        return ratings[id] ?: 4.2f
    }
}
