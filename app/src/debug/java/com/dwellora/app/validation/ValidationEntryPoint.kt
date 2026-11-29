package com.dwellora.app.validation

import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.core.preferences.UserPreferencesRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Debug-only bridge for testing the real activity/DI/navigation and scheduling graph. */
@EntryPoint @InstallIn(SingletonComponent::class)
interface ValidationEntryPoint {
    fun database():DwelloraDatabase
    fun preferences():UserPreferencesRepository
}
