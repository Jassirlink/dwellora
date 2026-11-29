package com.dwellora.app.feature.projects.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwellora.app.feature.build.domain.ProjectWorkspace
import com.dwellora.app.feature.build.domain.WorkspaceRepository
import com.dwellora.app.feature.projects.domain.DeleteWorkspace
import com.dwellora.app.feature.projects.domain.HouseProject
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProjectDetailUiState(val workspace:ProjectWorkspace?=null,val loading:Boolean=true,val error:String?=null,
    val deleting:Boolean=false,val deleted:Boolean=false){
    val project:HouseProject? get()=workspace?.project
}
@HiltViewModel
class ProjectDetailViewModel @Inject constructor(savedState:SavedStateHandle,
    private val repository:WorkspaceRepository,private val delete:DeleteWorkspace):ViewModel(){
    private val id:String=checkNotNull(savedState["projectId"])
    private val mutable=MutableStateFlow(ProjectDetailUiState())
    val state=mutable.asStateFlow()
    private var job:Job?=null
    init{retry()}
    fun retry(){
        job?.cancel();job=viewModelScope.launch{
            mutable.value=mutable.value.copy(loading=true,error=null)
            try{repository.observe(id).collect{w->
                if(!mutable.value.deleting && !mutable.value.deleted)mutable.value=ProjectDetailUiState(w,false,
                    if(w==null)"This project no longer exists."else null)
            }}catch(c:CancellationException){throw c}catch(_:Exception){
                mutable.value=mutable.value.copy(loading=false,error="The project could not be loaded. Please retry.")
            }
        }
    }
    fun delete(){
        if(mutable.value.deleting)return
        viewModelScope.launch{
            mutable.value=mutable.value.copy(deleting=true,error=null)
            try{delete(id);mutable.value=mutable.value.copy(deleting=false,deleted=true)}
            catch(c:CancellationException){throw c}catch(_:Exception){mutable.value=mutable.value.copy(deleting=false,error="Could not delete this project.")}
        }
    }
}
