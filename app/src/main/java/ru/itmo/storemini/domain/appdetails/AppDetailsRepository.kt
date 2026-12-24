package ru.itmo.storemini.domain.appdetails

import kotlinx.coroutines.flow.Flow
import ru.itmo.storemini.domain.catalog.AppSummary

interface AppDetailsRepository {
    suspend fun getAppById(id: String): AppDetails?
    suspend fun getCachedAppById(id: String): AppDetails?
    suspend fun getShowcaseApps(excludeAppId: String): List<AppSummary>
    fun observeAppDetails(id: String): Flow<AppDetails>
    suspend fun toggleWishlist(id: String)
}
