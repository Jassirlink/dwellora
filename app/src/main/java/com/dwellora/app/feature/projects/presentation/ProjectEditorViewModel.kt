package com.dwellora.app.feature.projects.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwellora.app.feature.projects.domain.GetProject
import com.dwellora.app.feature.projects.domain.HouseProject
import com.dwellora.app.feature.projects.domain.InvalidProjectException
import com.dwellora.app.feature.projects.domain.ProjectNotFoundException
import com.dwellora.app.feature.projects.domain.RoomRequirement
import com.dwellora.app.feature.projects.domain.RoomType
import com.dwellora.app.feature.projects.domain.SaveProject
import com.dwellora.app.feature.projects.domain.AreaUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProjectForm(
    val name: String = "", val width: String = "12", val length: String = "18",
    val area: String = "120", val floors: Int = 1, val bedrooms: Int = 3,
    val kitchens: Int = 1, val bathrooms: Int = 2,
    val extraRooms: Map<RoomType, Int> = mapOf(RoomType.LIVING to 1),
    val currencyCode:String="INR",
    val areaUnit:AreaUnit=AreaUnit.SQUARE_METRES,
)
data class ProjectEditorUiState(
    val form: ProjectForm = ProjectForm(), val loading: Boolean = true, val saving: Boolean = false,
    val errors: Map<String, String> = emptyMap(), val error: String? = null,
    val savedId: String? = null, val dirty: Boolean = false,
)

@HiltViewModel
class ProjectEditorViewModel @Inject constructor(
    private val savedState: SavedStateHandle, private val getProject: GetProject, private val saveProject: SaveProject,
) : ViewModel() {
    private val projectId: String = savedState.get<String>("projectId") ?: "new"
    val isEditing = projectId != "new"
    private val id: String = if (isEditing) projectId else savedState.get<String>("draftId")
        ?: UUID.randomUUID().toString().also { savedState["draftId"] = it }
    private var original: HouseProject? = null
    private val mutable = MutableStateFlow(ProjectEditorUiState())
    val state = mutable.asStateFlow()
    init { load() }

    fun load() {
        viewModelScope.launch {
            mutable.value = mutable.value.copy(loading = true, error = null)
            try {
                val project = if (isEditing) getProject(id) ?: throw ProjectNotFoundException() else null
                original = project
                val form = if (savedState.get<Boolean>("hasDraft") == true) restoreDraft() else project?.let {
                    ProjectForm(it.name, it.plotWidthMeters.toString(), it.plotLengthMeters.toString(),
                        it.builtUpAreaSqm.toString(), it.floorCount, it.bedrooms, it.kitchens, it.bathrooms,
                        it.additionalRooms.associate { room -> room.type to room.count },it.currencyCode)
                } ?: ProjectForm()
                mutable.value = ProjectEditorUiState(form = form, loading = false,
                    dirty = savedState.get<Boolean>("hasDraft") == true)
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (error: Exception) {
                mutable.value = mutable.value.copy(loading = false,
                    error = if (error is ProjectNotFoundException) error.message else "The project could not be opened. Please retry.")
            }
        }
    }

    fun update(transform: (ProjectForm) -> ProjectForm) {
        if (mutable.value.saving || mutable.value.loading) return
        val form = transform(mutable.value.form)
        mutable.value = mutable.value.copy(form = form, dirty = true, errors = emptyMap(), error = null)
        savedState["hasDraft"] = true
        savedState["name"] = form.name
        savedState["width"] = form.width
        savedState["length"] = form.length
        savedState["area"] = form.area
        savedState["floors"] = form.floors
        savedState["bedrooms"] = form.bedrooms
        savedState["kitchens"] = form.kitchens
        savedState["bathrooms"] = form.bathrooms
        savedState["currency"]=form.currencyCode
        savedState["areaUnit"]=form.areaUnit.name
        RoomType.additional.forEach { savedState["extra_${it.name}"] = form.extraRooms[it] ?: 0 }
    }

    private fun restoreDraft() = ProjectForm(
        name = savedState["name"] ?: "", width = savedState["width"] ?: "12",
        length = savedState["length"] ?: "18", area = savedState["area"] ?: "120",
        floors = savedState["floors"] ?: 1, bedrooms = savedState["bedrooms"] ?: 3,
        kitchens = savedState["kitchens"] ?: 1, bathrooms = savedState["bathrooms"] ?: 2,
        extraRooms = RoomType.additional.associateWith { savedState.get<Int>("extra_${it.name}") ?: 0 }
            .filterValues { it > 0 },
        currencyCode=savedState["currency"]?:original?.currencyCode?:"INR",
        areaUnit=AreaUnit.entries.firstOrNull{it.name==savedState.get<String>("areaUnit")}?:AreaUnit.SQUARE_METRES,
    )

    fun areaUnit(unit:AreaUnit)=update { form->
        val value=form.area.toDoubleOrNull()
        form.copy(areaUnit=unit,area=if(value!=null && value.isFinite())unit.fromSquareMetres(form.areaUnit.toSquareMetres(value))
            .toBigDecimal().setScale(4,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()else form.area)
    }

    fun save() {
        if (mutable.value.loading || mutable.value.saving || (isEditing && original == null)) return
        val form = mutable.value.form
        viewModelScope.launch {
            mutable.value = mutable.value.copy(saving = true, errors = emptyMap(), error = null)
            try {
                val now = System.currentTimeMillis()
                saveProject(HouseProject(
                    id, form.name, form.width.toDoubleOrNull() ?: Double.NaN,
                    form.length.toDoubleOrNull() ?: Double.NaN, form.areaUnit.toSquareMetres(form.area.toDoubleOrNull() ?: Double.NaN),
                    form.floors, form.bedrooms, form.kitchens, form.bathrooms,
                    form.extraRooms.filterValues { it > 0 }.map { RoomRequirement(it.key, it.value) },
                    original?.createdAt ?: now, now,form.currencyCode,
                ))
                savedState["hasDraft"] = false
                mutable.value = mutable.value.copy(saving = false, savedId = id, dirty = false)
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (error: InvalidProjectException) {
                mutable.value = mutable.value.copy(saving = false, errors = error.errors)
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(saving = false, error = "Couldn’t save your project. Your draft is still here.")
            }
        }
    }
}
