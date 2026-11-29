package com.dwellora.app.feature.projects.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwellora.app.feature.projects.domain.HouseProject
import com.dwellora.app.feature.projects.domain.ObserveProjects
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProjectsUiState(
    val projects: List<HouseProject> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class ProjectsViewModel @Inject constructor(private val observe: ObserveProjects) : ViewModel() {
    private val mutable = MutableStateFlow(ProjectsUiState())
    val state = mutable.asStateFlow()
    private var job: Job? = null
    init { retry() }
    fun retry() {
        job?.cancel()
        job = viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, error = null)
            try {
                observe().collect { mutable.value = ProjectsUiState(projects = it, loading = false) }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(loading = false, error = "We couldn’t load your projects. Your saved data has not been cleared.")
            }
        }
    }
}
