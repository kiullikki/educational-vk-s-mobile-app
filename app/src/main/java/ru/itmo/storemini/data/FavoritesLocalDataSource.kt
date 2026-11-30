package ru.itmo.storemini.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class FavoritesLocalDataSource @Inject constructor(
    private val favoritesDao: FavoritesDao,
    private val scope: CoroutineScope,
) {
    private val toggleMutex = Mutex()

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    init {
        scope.launch {
            favoritesDao.getFavoriteIds().collect { ids ->
                _favoriteIds.value = ids.toSet()
            }
        }
    }

    fun getFavoriteIds(): Set<String> = _favoriteIds.value

    suspend fun toggleFavorite(appId: String) {
        toggleMutex.withLock {
            val exists = favoritesDao.exists(appId)
            if (exists) favoritesDao.delete(appId) else favoritesDao.insert(FavoriteEntity(appId))
            _favoriteIds.update { ids -> if (exists) ids - appId else ids + appId }
        }
    }
}
