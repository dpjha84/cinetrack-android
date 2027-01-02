package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val regionCode: String = "AUTO", // "AUTO", "US", "GB", "IN", "JP", "KR", etc.
    val languageCode: String = "all", // "all", "en", "ja", "ko", "es", "hi", "fr", "de"
    val autoDetect: Boolean = true,
    val filterCatalogByLanguage: Boolean = true,
    val showStreamingProviders: Boolean = true,
    val customTmdbApiKey: String = ""
)
