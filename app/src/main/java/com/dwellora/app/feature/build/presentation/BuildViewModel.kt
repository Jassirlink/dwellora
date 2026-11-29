package com.dwellora.app.feature.build.presentation

import android.net.Uri
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.dwellora.app.core.background.WorkspaceCareScheduler
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.feature.build.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class PhotoProposal(val realityId:String,val suggestion:RegistrationSuggestion)
data class BuildUiState(val workspace:ProjectWorkspace?=null,val loading:Boolean=true,val busy:Boolean=false,
    val error:String?=null,val notice:String?=null,val photoProposal:PhotoProposal?=null)
@HiltViewModel
class BuildViewModel @Inject constructor(saved:SavedStateHandle,private val repository:WorkspaceRepository,
    private val assets:UserAssets,private val registration:PhotoAlignmentAnalyzer,@ApplicationContext private val context:Context):ViewModel(){
    private val id:String=checkNotNull(saved["projectId"])
    private val mutable=MutableStateFlow(BuildUiState())
    val state=mutable.asStateFlow()
    private var job:Job?=null
    init{retry()}
    fun retry(){
        job?.cancel();job=viewModelScope.launch{
            mutable.value=mutable.value.copy(loading=true,error=null)
            try{repository.observe(id).collect{w->mutable.value=mutable.value.copy(workspace=w,loading=false,
                error=if(w==null)"This project no longer exists."else mutable.value.error)}}
            catch(c:CancellationException){throw c}catch(_:Exception){mutable.value=mutable.value.copy(loading=false,error="Could not open this construction workspace.")}
        }
    }
    fun dismiss(){mutable.value=mutable.value.copy(error=null,notice=null)}
    private fun act(notice:String?=null,action:suspend()->Unit){
        if(mutable.value.busy)return
        viewModelScope.launch{
            mutable.value=mutable.value.copy(busy=true,error=null,notice=null)
            try{action();mutable.value=mutable.value.copy(busy=false,notice=notice?:mutable.value.notice)}
            catch(c:CancellationException){throw c}catch(e:Exception){mutable.value=mutable.value.copy(busy=false,error=e.message?:"This change could not be saved.")}
        }
    }
    fun task(value:ConstructionTask)=act{repository.saveTask(id,value)}
    fun deleteTask(value:String)=act{repository.deleteTask(id,value)}
    fun budget(value:BudgetLine)=act{repository.saveBudget(id,value)}
    fun deleteBudget(value:String)=act{repository.deleteBudget(id,value)}
    fun deleteSnapshot(value:String)=act{repository.deleteSnapshot(id,value)}
    fun capture(title:String)=act("Milestone recorded. Open Time Machine in the 3D studio to revisit it."){repository.capture(id,title)}
    fun maintenance(value:MaintenanceItem)=act{repository.saveMaintenance(id,value);WorkspaceCareScheduler.checkSoon(context)}
    fun completeMaintenance(value:String)=act("Maintenance completed; recurring items schedule their next due date."){repository.completeMaintenance(id,value);WorkspaceCareScheduler.checkSoon(context)}
    fun deleteMaintenance(value:String)=act{repository.deleteMaintenance(id,value);WorkspaceCareScheduler.checkSoon(context)}
    fun photo(uri:Uri,roomId:String,kind:PhotoKind,caption:String)=act("Photo saved privately on this device."){
        val image=assets.importImage(uri,10f)
        try{repository.savePhoto(id,SitePhoto(UUID.randomUUID().toString(),roomId,kind,image.fileName,caption.take(200),System.currentTimeMillis()))}
        catch(cancelled:CancellationException){throw cancelled}
        catch(e:Exception){assets.delete(image.fileName);throw e}
    }
    fun suggestAlignment(dreamId:String,realityId:String)=act{
        mutable.value=mutable.value.copy(photoProposal=null)
        val photos=repository.get(id)?.photos?:error("This project no longer exists.")
        val dream=photos.first{it.id==dreamId};val reality=photos.first{it.id==realityId}
        require(dream.kind==PhotoKind.DREAM && reality.kind==PhotoKind.REALITY && dream.roomId==reality.roomId)
        val suggestion=registration.suggest(dream,reality)
        mutable.value=mutable.value.copy(photoProposal=suggestion?.let{PhotoProposal(realityId,it)},
            notice=if(suggestion==null)"No reliable translation found. Try the manual alignment controls."else "A local translation suggestion is ready to preview.")
    }
    fun saveAlignment(realityId:String,alignment:PhotoAlignment)=act("Photo alignment saved."){
        val photo=repository.get(id)?.photos?.firstOrNull{it.id==realityId}?:error("This photograph no longer exists.")
        repository.savePhoto(id,photo.copy(alignment=alignment))
        mutable.value=mutable.value.copy(photoProposal=null)
    }
    fun deletePhoto(value:String)=act{
        val w=repository.get(id)
        val name=w?.photos?.firstOrNull{it.id==value}?.fileName
        val draft=repository.draft(id)?.history
        val draftImages=draft?.let{(it.past+it.current+it.future).flatMap{p->p.allBlueprints()}.map{it.fileName}.toSet()}.orEmpty()
        repository.deletePhoto(id,value)
        if(name!=null && w.photos.none{it.id!=value && it.fileName==name} && w.plan.allBlueprints().none{it.fileName==name} &&
            name !in draftImages && w.arReference?.fileName!=name && w.snapshots.none{it.state.plan.allBlueprints().any{b->b.fileName==name}})assets.deleteAll(setOf(name))
    }
}
