package com.dwellora.app.feature.ar

import android.net.Uri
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
import javax.inject.Inject

data class ARUiState(val workspace:ProjectWorkspace?=null,val loading:Boolean=true,val busy:Boolean=false,val error:String?=null,val notice:String?=null)

@HiltViewModel
class ARViewModel @Inject constructor(saved:SavedStateHandle,private val repository:WorkspaceRepository,private val assets:UserAssets):ViewModel() {
    private val id:String=checkNotNull(saved["projectId"])
    private val mutable=MutableStateFlow(ARUiState())
    val state=mutable.asStateFlow()
    private var load:Job?=null
    init{retry()}
    fun retry(){load?.cancel();load=viewModelScope.launch{
        mutable.value=state.value.copy(loading=true,error=null)
        try{repository.observe(id).collect{mutable.value=state.value.copy(workspace=it,loading=false,error=if(it==null)"This project no longer exists."else state.value.error)}}
        catch(c:CancellationException){throw c}catch(_:Exception){mutable.value=state.value.copy(loading=false,error="This AR design could not be opened.")}
    }}
    fun dismiss(){mutable.value=state.value.copy(error=null,notice=null)}
    private fun update(block:suspend()->String){
        if(state.value.busy)return
        viewModelScope.launch{
            mutable.value=state.value.copy(busy=true,error=null,notice=null)
            try{val notice=block();mutable.value=state.value.copy(busy=false,notice=notice)}
            catch(c:CancellationException){throw c}catch(e:Exception){mutable.value=state.value.copy(busy=false,error=e.message?:"AR setup could not be saved.")}
        }
    }
    fun importReference(uri:Uri,widthMetres:Float)=update{
        require(widthMetres.isFinite() && widthMetres in .05f..3f){"Enter the real reference width between 0.05 and 3 m."}
        val image=assets.importImage(uri)
        try{repository.setARReference(id,ARReferenceImage(image.fileName,widthMetres))}
        catch(cancelled:CancellationException){throw cancelled}
        catch(e:Exception){assets.delete(image.fileName);throw e}
        "Reference image saved. Use the same textured image at its measured width in a later session to find the model again."
    }
    fun removeReference()=update{repository.setARReference(id,null);"Reference removed. Unused image files are cleaned up after the recovery grace period."}
    fun saveAlignment(scale:Float,rotation:Float)=update{
        val reference=repository.get(id)?.arReference?:error("Add a reference image before saving alignment.")
        repository.setARReference(id,reference.copy(modelScale=scale,rotationDegrees=rotation))
        "Scale and rotation saved relative to the reference image. Native AR anchors remain session-local."
    }
}
