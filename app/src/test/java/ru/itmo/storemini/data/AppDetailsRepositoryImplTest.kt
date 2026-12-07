package ru.itmo.storemini.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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
import org.mockito.Answers
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import retrofit2.HttpException
import retrofit2.Response
import ru.itmo.storemini.appDetailsDto
import ru.itmo.storemini.appDetailsEntity
import ru.itmo.storemini.catalogItemDto

@OptIn(ExperimentalCoroutinesApi::class)
class AppDetailsRepositoryImplTest {
    private val api = mock<StoreApi>()
    private val dao = mock<AppDetailsDao>()
    private val favoritesDataSource =
        mock<FavoritesLocalDataSource>(defaultAnswer = Answers.RETURNS_MOCKS).apply {
            whenever(favoriteIds).thenReturn(MutableStateFlow(emptySet()))
        }
    private val repository = AppDetailsRepositoryImpl(api, dao, favoritesDataSource)

    @Test
    fun `getAppById maps details fields to domain test`() = runTest {
        whenever(api.getAppDetails("app-1")).thenReturn(appDetailsDto("app-1"))
        whenever(dao.getAppDetails("app-1")).thenReturn(flowOf(null))

        val result = repository.getAppById("app-1")

        assertEquals("app-1", result?.id)
        assertEquals("Developer app-1", result?.developer)
        assertEquals(42.5f, result?.sizeMb)
    }

    @Test
    fun `getAppById marks app as favorite test`() = runTest {
        whenever(api.getAppDetails("app-1")).thenReturn(appDetailsDto("app-1"))
        whenever(dao.getAppDetails("app-1")).thenReturn(flowOf(null))
        whenever(favoritesDataSource.favoriteIds)
            .thenReturn(MutableStateFlow(setOf("app-1")))

        val result = repository.getAppById("app-1")

        assertTrue(result?.isFavorite == true)
    }

    @Test
    fun `getAppById returns null for missing app test`() = runTest {
        whenever(api.getAppDetails("missing")).thenThrow(httpException(404))

        val result = repository.getAppById("missing")

        assertNull(result)
    }

    @Test
    fun `getAppById propagates non 404 http errors test`() = runTest {
        whenever(api.getAppDetails("app-1")).thenThrow(httpException(500))

        try {
            repository.getAppById("app-1")
            fail("Expected HttpException")
        } catch (e: HttpException) {
            assertEquals(500, e.code())
        }
    }

    @Test
    fun `getAppById caches api response in database test`() = runTest {
        whenever(api.getAppDetails("app-1")).thenReturn(appDetailsDto("app-1"))
        whenever(dao.getAppDetails("app-1")).thenReturn(flowOf(null))

        repository.getAppById("app-1")

        verify(dao).upsert(argThat { id == "app-1" && name == "App app-1" })
    }

    @Test
    fun `getAppById keeps stored wishlist flag when caching test`() = runTest {
        whenever(api.getAppDetails("app-1")).thenReturn(appDetailsDto("app-1"))
        whenever(dao.getAppDetails("app-1"))
            .thenReturn(flowOf(appDetailsEntity("app-1", isInWishlist = true)))

        repository.getAppById("app-1")

        verify(dao).upsert(argThat { isInWishlist })
    }

    @Test
    fun `getAppById returns wishlist flag from cache test`() = runTest {
        whenever(api.getAppDetails("app-1")).thenReturn(appDetailsDto("app-1"))
        whenever(dao.getAppDetails("app-1"))
            .thenReturn(flowOf(appDetailsEntity("app-1", isInWishlist = true)))

        val result = repository.getAppById("app-1")

        assertTrue(result?.isInWishlist == true)
    }

    @Test
    fun `getShowcaseApps excludes current app test`() = runTest {
        whenever(api.getCatalog()).thenReturn(
            listOf(
                catalogItemDto("current"),
                catalogItemDto("app-1"),
                catalogItemDto("app-2"),
            )
        )

        val result = repository.getShowcaseApps(excludeAppId = "current")

        assertEquals(listOf("app-1", "app-2"), result.map { it.id })
    }

    @Test
    fun `getShowcaseApps marks favorite apps test`() = runTest {
        whenever(api.getCatalog()).thenReturn(
            listOf(
                catalogItemDto("current"),
                catalogItemDto("app-1"),
                catalogItemDto("app-2"),
            )
        )
        whenever(favoritesDataSource.favoriteIds)
            .thenReturn(MutableStateFlow(setOf("app-2")))

        val result = repository.getShowcaseApps(excludeAppId = "current")

        assertEquals(listOf(false, true), result.map { it.isFavorite })
    }

    @Test
    fun `getShowcaseApps returns at most nine apps test`() = runTest {
        whenever(api.getCatalog()).thenReturn((0..15).map { catalogItemDto("app-$it") })

        val result = repository.getShowcaseApps(excludeAppId = "missing")

        assertEquals((0..8).map { "app-$it" }, result.map { it.id })
    }

    @Test
    fun `observeAppDetails emits cached entity fields test`() = runTest {
        whenever(dao.getAppDetails("app-1"))
            .thenReturn(flowOf(appDetailsEntity("app-1", isInWishlist = true)))

        val result = repository.observeAppDetails("app-1").first()

        assertEquals("app-1", result.id)
        assertEquals("Developer app-1", result.developer)
    }

    @Test
    fun `observeAppDetails emits stored wishlist flag test`() = runTest {
        whenever(dao.getAppDetails("app-1"))
            .thenReturn(flowOf(appDetailsEntity("app-1", isInWishlist = true)))

        val result = repository.observeAppDetails("app-1").first()

        assertTrue(result.isInWishlist)
    }

    @Test
    fun `observeAppDetails emits favorite status test`() = runTest {
        whenever(dao.getAppDetails("app-1"))
            .thenReturn(flowOf(appDetailsEntity("app-1")))
        whenever(favoritesDataSource.favoriteIds)
            .thenReturn(MutableStateFlow(setOf("app-1")))

        val result = repository.observeAppDetails("app-1").first()

        assertTrue(result.isFavorite)
    }

    @Test
    fun `observeAppDetails does not emit when app is not cached test`() = runTest {
        whenever(dao.getAppDetails("missing")).thenReturn(flowOf(null))

        var emitted = false
        val job = launch {
            repository.observeAppDetails("missing").collect { emitted = true }
        }

        runCurrent()
        job.cancel()

        assertFalse(emitted)
    }

    @Test
    fun `observeAppDetails reemits updated entity after wishlist toggle test`() = runTest {
        val entityFlow = MutableStateFlow<AppDetailsEntity?>(
            appDetailsEntity("app-1", isInWishlist = false)
        )
        whenever(dao.getAppDetails("app-1")).thenReturn(entityFlow)
        whenever(dao.updateWishlistStatus(eq("app-1"), any())).thenAnswer { invocation ->
            entityFlow.value =
                entityFlow.value!!.copy(isInWishlist = invocation.getArgument(1))
        }

        val updated = async {
            repository.observeAppDetails("app-1").drop(1).first()
        }
        runCurrent()
        repository.toggleWishlist("app-1")

        assertTrue(updated.await().isInWishlist)
    }

    @Test
    fun `toggleWishlist flips stored flag test`() = runTest {
        whenever(dao.getAppDetails("app-1"))
            .thenReturn(flowOf(appDetailsEntity("app-1", isInWishlist = false)))

        repository.toggleWishlist("app-1")

        verify(dao).updateWishlistStatus("app-1", true)
    }

    @Test
    fun `toggleWishlist does nothing when app is not cached test`() = runTest {
        whenever(dao.getAppDetails("missing")).thenReturn(flowOf(null))

        repository.toggleWishlist("missing")

        verify(dao, never()).updateWishlistStatus(any(), any())
    }

    private fun httpException(code: Int): HttpException {
        val response = Response.error<AppDetailsDto>(
            code,
            "error".toResponseBody("application/json".toMediaType()),
        )
        return HttpException(response)
    }
}
