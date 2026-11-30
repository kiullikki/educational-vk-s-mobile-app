package ru.itmo.storemini.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.itmo.storemini.appDetails
import ru.itmo.storemini.appDetailsDto
import ru.itmo.storemini.appDetailsEntity

class AppDetailsEntityMapperTest {

    @Test
    fun `entity to domain maps all fields with favorite and wishlist status test`() {
        val entity = appDetailsEntity("app-1", isInWishlist = true)

        val result = entity.toDomain(isFavorite = true)

        assertEquals("app-1", result.id)
        assertEquals("Developer app-1", result.developer)
        assertEquals(12, result.ageRating)
        assertEquals(42.5f, result.sizeMb)
        assertEquals(entity.screenshotUrls, result.screenshotUrls)
        assertTrue(result.isFavorite)
        assertTrue(result.isInWishlist)
    }

    @Test
    fun `domain to entity keeps wishlist flag test`() {
        val domain = appDetails("app-1", isFavorite = true, isInWishlist = true)

        val result = domain.toEntity()

        assertEquals("app-1", result.id)
        assertEquals(domain.screenshotUrls, result.screenshotUrls)
        assertTrue(result.isInWishlist)
    }

    @Test
    fun `dto to entity maps api fields and wishlist flag test`() {
        val dto = appDetailsDto("app-1")

        val result = dto.toEntity(isInWishlist = true)

        assertEquals("app-1", result.id)
        assertEquals(dto.size, result.sizeMb)
        assertEquals(dto.screenshotUrlList, result.screenshotUrls)
        assertTrue(result.isInWishlist)
    }
}
