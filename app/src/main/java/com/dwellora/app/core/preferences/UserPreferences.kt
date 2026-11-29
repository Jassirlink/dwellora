package com.dwellora.app.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import com.dwellora.app.feature.projects.domain.AreaUnit
import kotlinx.coroutines.flow.map

private val Context.settings by preferencesDataStore("dwellora_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }
data class UserPreferences(
    val onboardingComplete: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val reduceMotion: Boolean = false,
    val haptics: Boolean = true,
    val maintenanceNotifications:Boolean=false,
    val areaUnit:AreaUnit=AreaUnit.SQUARE_METRES,
)

@Singleton
class UserPreferencesRepository @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.settings
    private val onboarding = booleanPreferencesKey("onboarding_complete")
    private val theme = stringPreferencesKey("theme")
    private val motion = booleanPreferencesKey("reduce_motion")
    private val haptics = booleanPreferencesKey("haptics")
    private val maintenance=booleanPreferencesKey("maintenance_notifications")
    private val lastReminderDay=longPreferencesKey("last_maintenance_notification_day")
    private val area=stringPreferencesKey("area_unit")
    val preferences = store.data.map { data ->
        UserPreferences(
            data[onboarding] ?: false,
            ThemeMode.entries.firstOrNull { it.name == data[theme] } ?: ThemeMode.SYSTEM,
            data[motion] ?: false, data[haptics] ?: true,
            data[maintenance]?:false,
            AreaUnit.entries.firstOrNull{it.name==data[area]}?:AreaUnit.SQUARE_METRES,
        )
    }
    suspend fun completeOnboarding() { store.edit { it[onboarding] = true } }
    suspend fun setTheme(value: ThemeMode) { store.edit { it[theme] = value.name } }
    suspend fun setReduceMotion(value: Boolean) { store.edit { it[motion] = value } }
    suspend fun setHaptics(value: Boolean) { store.edit { it[haptics] = value } }
    suspend fun setMaintenanceNotifications(value:Boolean){store.edit{it[maintenance]=value;if(!value)it.remove(lastReminderDay)}}
    val notifiedDay=store.data.map{it[lastReminderDay]}
    suspend fun markRemindersNotified(day:Long){store.edit{it[lastReminderDay]=day}}
    suspend fun setAreaUnit(unit:AreaUnit){store.edit{it[area]=unit.name}}
}
