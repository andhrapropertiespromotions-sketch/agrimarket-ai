package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.agriDataStore by preferencesDataStore(name = "agrimarket_prefs")

class LanguagePreferences(private val context: Context) {
    private val langKey = stringPreferencesKey("language_code")
    private val districtKey = stringPreferencesKey("default_district")
    private val cropKey = stringPreferencesKey("default_crop")

    val languageFlow: Flow<String> = context.agriDataStore.data.map { it[langKey] ?: "en" }
    val districtFlow: Flow<String> = context.agriDataStore.data.map { it[districtKey] ?: "Guntur" }
    val cropFlow: Flow<String> = context.agriDataStore.data.map { it[cropKey] ?: "Tomato" }

    suspend fun setLanguage(code: String) {
        context.agriDataStore.edit { it[langKey] = code }
    }

    suspend fun setDistrict(name: String) {
        context.agriDataStore.edit { it[districtKey] = name }
    }

    suspend fun setCrop(name: String) {
        context.agriDataStore.edit { it[cropKey] = name }
    }
}
