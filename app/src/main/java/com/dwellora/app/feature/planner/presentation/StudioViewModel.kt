package com.dwellora.app.feature.planner.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.design.domain.CreatePlanFromBrief
import com.dwellora.app.feature.projects.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StudioUiState(val workspace:ProjectWorkspace?=null,val demo:Boolean=false,
    val loading:Boolean=true,val error:String?=null,val notice:String?=null,val saving:Boolean=false)
@HiltViewModel
class StudioViewModel @Inject constructor(savedState:SavedStateHandle,private val repository:WorkspaceRepository):ViewModel() {
    private val id:String=savedState["projectId"]?:"demo"
    private val mutable=MutableStateFlow(StudioUiState())
    val state=mutable.asStateFlow()
    private var job:Job?=null
    init{retry()}
    fun retry(){
        job?.cancel()
        job=viewModelScope.launch {
            mutable.value=StudioUiState(demo=id=="demo")
            try {
                if(id=="demo"){
                    val brief=HouseProject("demo","The courtyard study",12.0,18.0,108.0,1,2,1,1,
                        listOf(RoomRequirement(RoomType.LIVING,1),RoomRequirement(RoomType.STUDY,1)),0,0)
                    mutable.value=StudioUiState(ProjectWorkspace(brief,CreatePlanFromBrief()(brief)),demo=true,loading=false)
                }else repository.observe(id).collect{w->
                    mutable.value=mutable.value.copy(workspace=w,loading=false,error=if(w==null)"This project no longer exists." else null)
                }
            }catch(c:CancellationException){throw c}catch(_:Exception){
                mutable.value=mutable.value.copy(loading=false,error="This space could not be opened. Please retry.")
            }
        }
    }
    fun solar(value:com.dwellora.app.feature.design.domain.SolarStudy?){
        val w=state.value.workspace?:return
        if(state.value.saving)return
        viewModelScope.launch{
            mutable.value=state.value.copy(saving=true,notice=null)
            try{
                value?.requireValid()
                if(state.value.demo)mutable.value=state.value.copy(workspace=w.copy(plan=w.plan.copy(solarStudy=value)),saving=false)
                else{repository.saveSolarStudy(id,value,w.plan.revision);mutable.value=state.value.copy(saving=false,notice="Sun-study site saved on this device.")}
            }catch(c:CancellationException){throw c}catch(e:Exception){mutable.value=state.value.copy(saving=false,notice=e.message?:"Site could not be saved.")}
        }
    }

}
