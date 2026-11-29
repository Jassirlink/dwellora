package com.dwellora.app.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.dwellora.app.core.background.*
import com.dwellora.app.feature.projects.domain.AreaUnit
import dagger.hilt.android.qualifiers.ApplicationContext
import com.dwellora.app.core.preferences.ThemeMode
import com.dwellora.app.core.preferences.UserPreferences
import com.dwellora.app.core.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AppUiState(
    val preferences: UserPreferences? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val saving: Boolean = false,
)

@HiltViewModel
class AppViewModel @Inject constructor(private val repository: UserPreferencesRepository,
    @ApplicationContext private val context:Context,private val notifications:MaintenanceNotifications) : ViewModel() {
    private val mutable = MutableStateFlow(AppUiState())
    val state = mutable.asStateFlow()
    private var loadJob: kotlinx.coroutines.Job? = null
    init { retry() }

    fun retry() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, error = null)
            try {
                repository.preferences.collect {
                    mutable.value = mutable.value.copy(preferences = it, loading = false, error = null)
                }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(loading = false, error = "Your preferences could not be read. Please retry.")
            }
        }
    }
    private fun write(block: suspend () -> Unit) {
        if (mutable.value.saving) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(saving = true, error = null)
            try { block() } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(error = "Your preference could not be saved. Please try again.")
            } finally { mutable.value = mutable.value.copy(saving = false) }
        }
    }
    fun completeOnboarding() = write { repository.completeOnboarding() }
    fun setTheme(value: ThemeMode) = write { repository.setTheme(value) }
    fun setReduceMotion(value: Boolean) = write { repository.setReduceMotion(value) }
    fun setHaptics(value: Boolean) = write { repository.setHaptics(value) }
    fun setAreaUnit(unit:AreaUnit)=write{repository.setAreaUnit(unit)}
    fun setMaintenanceNotifications(value:Boolean)=write {
        repository.setMaintenanceNotifications(value)
        if(value)WorkspaceCareScheduler.checkSoon(context)else notifications.cancel()
    }
    fun dismissError() { mutable.value = mutable.value.copy(error = null) }
}
