package ru.itmo.storemini.data

import ru.itmo.storemini.domain.appdetails.AppDetails

fun AppDetailsEntity.toDomain(isFavorite: Boolean): AppDetails = AppDetails(
    id = id,
    name = name,
    description = description,
    category = category,
    iconUrl = iconUrl,
    isFavorite = isFavorite,
    isInWishlist = isInWishlist,
    developer = developer,
    ageRating = ageRating,
    sizeMb = sizeMb,
    screenshotUrls = screenshotUrls,
)

fun AppDetails.toEntity(): AppDetailsEntity = AppDetailsEntity(
    id = id,
    name = name,
    description = description,
    category = category,
    iconUrl = iconUrl,
    developer = developer,
    ageRating = ageRating,
    sizeMb = sizeMb,
    screenshotUrls = screenshotUrls,
    isInWishlist = isInWishlist,
)

fun AppDetailsDto.toEntity(isInWishlist: Boolean): AppDetailsEntity = AppDetailsEntity(
    id = id,
    name = name,
    description = description,
    category = category,
    iconUrl = iconUrl,
    developer = developer,
    ageRating = ageRating,
    sizeMb = size,
    screenshotUrls = screenshotUrlList,
    isInWishlist = isInWishlist,
)
