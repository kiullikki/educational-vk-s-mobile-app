package ru.itmo.storemini.data

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import ru.itmo.storemini.domain.appdetails.AppDetails
import ru.itmo.storemini.domain.appdetails.AppDetailsRepository
import ru.itmo.storemini.domain.catalog.AppSummary

class AppDetailsRepositoryImpl @Inject constructor(
    private val api: StoreApi,
    private val appDetailsDao: AppDetailsDao,
    private val favoritesDataSource: FavoritesLocalDataSource,
) : AppDetailsRepository {
    private val writeMutex = Mutex()

    override fun observeAppDetails(id: String): Flow<AppDetails> {
        return combine(
            appDetailsDao.getAppDetails(id),
            favoritesDataSource.favoriteIds,
        ) { entity, favoriteIds ->
            entity?.toDomain(isFavorite = id in favoriteIds)
        }.filterNotNull()
    }

    override suspend fun toggleWishlist(id: String) {
        writeMutex.withLock {
            val currentEntity = appDetailsDao.getAppDetails(id).first()
            currentEntity?.let {
                appDetailsDao.updateWishlistStatus(id, !it.isInWishlist)
            }
        }
    }

    override suspend fun getCachedAppById(id: String): AppDetails? {
        val entity = appDetailsDao.getAppDetails(id).first() ?: return null
        return entity.toDomain(isFavorite = id in favoritesDataSource.favoriteIds.value)
    }

    override suspend fun getAppById(id: String): AppDetails? {
        val details = try {
            api.getAppDetails(id)
        } catch (e: HttpException) {
            if (e.code() == 404) return null else throw e
        }

        val isInWishlist = writeMutex.withLock {
            val cached = appDetailsDao.getAppDetails(id).first()
            appDetailsDao.upsert(details.toEntity(isInWishlist = cached?.isInWishlist ?: false))
            cached?.isInWishlist ?: false
        }

        val favoriteIds = favoritesDataSource.favoriteIds.value
        return details.toDomain(id in favoriteIds).copy(isInWishlist = isInWishlist)
    }

    override suspend fun getShowcaseApps(excludeAppId: String): List<AppSummary> {
        val catalog = api.getCatalog()
        val favoriteIds = favoritesDataSource.favoriteIds.value
        return catalog
            .filter { it.id != excludeAppId }
            .take(9)
            .map { it.toDomain(it.id in favoriteIds) }
    }
}
