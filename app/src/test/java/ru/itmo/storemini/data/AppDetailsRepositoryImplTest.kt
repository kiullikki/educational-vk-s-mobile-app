package ru.itmo.storemini.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import ru.itmo.storemini.appDetailsDto
import ru.itmo.storemini.appDetailsEntity
import ru.itmo.storemini.catalogItemDto

class AppDetailsRepositoryImplTest {
    private val api = FakeStoreApi()
    private val dao = FakeAppDetailsDao()
    private val favoritesDataSource = favoritesLocalDataSource()
    private val repository = AppDetailsRepositoryImpl(api, dao, favoritesDataSource)

    @Test
    fun `getAppById maps details and applies favorite status test`() = runTest {
        api.detailsById = mapOf("app-1" to appDetailsDto("app-1"))
        favoritesDataSource.toggleFavorite("app-1")

        val result = repository.getAppById("app-1")

        assertEquals("app-1", result?.id)
        assertEquals("Developer app-1", result?.developer)
        assertEquals(42.5f, result?.sizeMb)
        assertEquals(true, result?.isFavorite)
        assertEquals(listOf("app-1"), api.requestedDetailsIds)
    }

    @Test
    fun `getAppById returns null for missing app test`() = runTest {
        api.detailsError = httpException(404)

        val result = repository.getAppById("missing")

        assertNull(result)
    }

    @Test
    fun `getAppById propagates non 404 http errors test`() = runTest {
        api.detailsError = httpException(500)

        try {
            repository.getAppById("app-1")
            fail("Expected HttpException")
        } catch (e: HttpException) {
            assertEquals(500, e.code())
        }
    }

    @Test
    fun `getAppById caches details in database and keeps wishlist flag test`() = runTest {
        dao.upsert(appDetailsEntity("app-1", isInWishlist = true).copy(name = "Old name"))
        api.detailsById = mapOf("app-1" to appDetailsDto("app-1"))

        val result = repository.getAppById("app-1")

        val cached = dao.getAppDetails("app-1").first()
        assertEquals("App app-1", cached?.name)
        assertEquals(true, cached?.isInWishlist)
        assertEquals(true, result?.isInWishlist)
    }

    @Test
    fun `getShowcaseApps excludes current app and marks favorites test`() = runTest {
        api.catalog = listOf(
            catalogItemDto("current"),
            catalogItemDto("app-1"),
            catalogItemDto("app-2"),
        )
        favoritesDataSource.toggleFavorite("app-2")

        val result = repository.getShowcaseApps(excludeAppId = "current")

        assertEquals(listOf("app-1", "app-2"), result.map { it.id })
        assertEquals(listOf(false, true), result.map { it.isFavorite })
    }

    @Test
    fun `getShowcaseApps returns at most nine apps test`() = runTest {
        api.catalog = (0..15).map { catalogItemDto("app-$it") }

        val result = repository.getShowcaseApps(excludeAppId = "missing")

        assertEquals(9, result.size)
        assertEquals((0..8).map { "app-$it" }, result.map { it.id })
    }

    @Test
    fun `observeAppDetails emits cached details with favorite and wishlist status test`() = runTest {
        dao.upsert(appDetailsEntity("app-1", isInWishlist = true))
        favoritesDataSource.toggleFavorite("app-1")

        val result = repository.observeAppDetails("app-1").first()

        assertEquals("app-1", result.id)
        assertTrue(result.isInWishlist)
        assertTrue(result.isFavorite)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `observeAppDetails does not emit when app is not cached test`() = runTest {
        var emitted = false
        val job = launch {
            repository.observeAppDetails("missing").collect { emitted = true }
        }

        runCurrent()
        job.cancel()

        assertFalse(emitted)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `observeAppDetails reemits updated entity after wishlist toggle test`() = runTest {
        dao.upsert(appDetailsEntity("app-1", isInWishlist = false))

        val updated = async {
            repository.observeAppDetails("app-1").drop(1).first()
        }
        runCurrent()
        repository.toggleWishlist("app-1")

        assertTrue(updated.await().isInWishlist)
    }

    @Test
    fun `toggleWishlist flips stored flag test`() = runTest {
        dao.upsert(appDetailsEntity("app-1", isInWishlist = false))

        repository.toggleWishlist("app-1")

        val entity = dao.getAppDetails("app-1").first()
        assertEquals(true, entity?.isInWishlist)
    }

    @Test
    fun `toggleWishlist does nothing when app is not cached test`() = runTest {
        repository.toggleWishlist("missing")

        assertNull(dao.getAppDetails("missing").first())
    }

    private fun httpException(code: Int): HttpException {
        val response = Response.error<AppDetailsDto>(
            code,
            "error".toResponseBody("application/json".toMediaType()),
        )
        return HttpException(response)
    }
}
