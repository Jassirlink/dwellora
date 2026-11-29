package com.dwellora.app.feature.assistant.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwellora.app.feature.assistant.domain.*
import com.dwellora.app.feature.build.domain.WorkspaceRepository
import com.dwellora.app.feature.design.domain.PlanDocument
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class AssistantState(val plan:PlanDocument?=null,val advice:PlanningAdvice?=null,
    val loading:Boolean=true,val busy:Boolean=false,val error:String?=null,val applied:Boolean=false)
@HiltViewModel
class AssistantViewModel @Inject constructor(saved:SavedStateHandle,private val repository:WorkspaceRepository):ViewModel(){
    private val id:String=checkNotNull(saved["projectId"])
    private val assistant=LocalPlanningAssistant()
    private val mutable=MutableStateFlow(AssistantState())
    val state=mutable.asStateFlow()
    private var beforeApply:PlanDocument?=null
    init{load()}
    fun load(){viewModelScope.launch{
        mutable.value=AssistantState()
        try{val w=repository.get(id)?:error("This project no longer exists.");mutable.value=AssistantState(w.plan,loading=false)}
        catch(c:CancellationException){throw c}catch(e:Exception){mutable.value=AssistantState(loading=false,error=e.message)}
    }}
    fun suggest(request:String,intent:PlanningIntent?=null){
        val plan=state.value.plan?:return;if(state.value.busy)return
        viewModelScope.launch{
            mutable.value=state.value.copy(busy=true,error=null,applied=false)
            try{val result=withContext(Dispatchers.Default){assistant.suggest(plan,request.take(500),intent)}
                mutable.value=state.value.copy(advice=result,busy=false)}
            catch(c:CancellationException){throw c}catch(e:Exception){mutable.value=state.value.copy(busy=false,error=e.message?:"No suggestion is available.")}
        }
    }
    fun apply(){
        val original=state.value.plan?:return;val candidate=state.value.advice?.proposed?:return
        save(candidate,original.revision){saved->beforeApply=original;state.value.copy(plan=saved,applied=true,advice=null)}
    }
    fun undo(){
        val original=beforeApply?:return;val current=state.value.plan?:return
        save(original,current.revision){saved->beforeApply=null;state.value.copy(plan=saved,applied=false,advice=null)}
    }
    private fun save(plan:PlanDocument,revision:Long,updated:(PlanDocument)->AssistantState){
        if(state.value.busy)return
        viewModelScope.launch{
            mutable.value=state.value.copy(busy=true,error=null)
            try{val saved=repository.savePlan(id,plan,revision);mutable.value=updated(saved).copy(busy=false)}
            catch(c:CancellationException){throw c}catch(e:Exception){mutable.value=state.value.copy(busy=false,error=e.message?:"Could not apply this suggestion.")}
        }
    }
}
