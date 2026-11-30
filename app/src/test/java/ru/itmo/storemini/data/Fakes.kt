package ru.itmo.storemini.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher

class FakeStoreApi : StoreApi {
    var catalog: List<AppCatalogItemDto> = emptyList()
    var detailsById: Map<String, AppDetailsDto> = emptyMap()
    var catalogError: Throwable? = null
    var detailsError: Throwable? = null
    var catalogCalls = 0
        private set
    val requestedDetailsIds = mutableListOf<String>()

    override suspend fun getCatalog(): List<AppCatalogItemDto> {
        catalogCalls++
        catalogError?.let { throw it }
        return catalog
    }

    override suspend fun getAppDetails(id: String): AppDetailsDto {
        requestedDetailsIds += id
        detailsError?.let { throw it }
        return detailsById.getValue(id)
    }
}

class FakeAppDetailsDao : AppDetailsDao {
    private val entities = MutableStateFlow<Map<String, AppDetailsEntity>>(emptyMap())

    override fun getAppDetails(id: String): Flow<AppDetailsEntity?> =
        entities.map { it[id] }

    override suspend fun updateWishlistStatus(id: String, isInWishlist: Boolean) {
        entities.update { current ->
            val entity = current[id] ?: return@update current
            current + (id to entity.copy(isInWishlist = isInWishlist))
        }
    }

    override suspend fun upsert(entity: AppDetailsEntity) {
        entities.update { it + (entity.id to entity) }
    }
}

class FakeFavoritesDao : FavoritesDao {
    private val ids = MutableStateFlow<Set<String>>(emptySet())

    override fun getFavoriteIds(): Flow<List<String>> =
        ids.map { it.toList() }

    override suspend fun exists(appId: String): Boolean = appId in ids.value

    override suspend fun insert(entity: FavoriteEntity) {
        ids.update { it + entity.appId }
    }

    override suspend fun delete(appId: String) {
        ids.update { it - appId }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
fun favoritesLocalDataSource(dao: FavoritesDao = FakeFavoritesDao()) =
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
