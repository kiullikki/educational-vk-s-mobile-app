package ru.itmo.storemini.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_details")
data class AppDetailsEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val category: String,
    val iconUrl: String,
    val developer: String,
    val ageRating: Int,
    val sizeMb: Float,
    val screenshotUrls: List<String>,
    val isInWishlist: Boolean = false,
)
