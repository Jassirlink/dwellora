package com.dwellora.app.feature.transfer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwellora.app.feature.transfer.data.ProjectTransfer
import com.dwellora.app.feature.transfer.data.ProjectReportExporter
import com.dwellora.app.feature.transfer.domain.ProjectExportKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransferState(val busy:Boolean=false,val message:String?=null,val importedId:String?=null)
@HiltViewModel
class TransferViewModel @Inject constructor(transfer:ProjectTransfer,reports:ProjectReportExporter):ViewModel(){
    private val transfer=transfer
    private val reports=reports
    private val mutable=MutableStateFlow(TransferState())
    val state=mutable.asStateFlow()
    fun consumed(){mutable.value=mutable.value.copy(message=null,importedId=null)}
    fun import(uri:Uri){
        if(state.value.busy)return
        viewModelScope.launch{
            mutable.value=TransferState(busy=true)
            try{mutable.value=TransferState(importedId=transfer.import(uri),message="Backup imported as a new project.")}
            catch(c:CancellationException){throw c}catch(e:Exception){mutable.value=TransferState(message=e.message?:"This backup could not be imported.")}
        }
    }
    fun export(id:String,uri:Uri){
        if(state.value.busy)return
        viewModelScope.launch{
            mutable.value=TransferState(busy=true)
            try{transfer.export(id,uri);mutable.value=TransferState(message="Project backup exported. Keep it somewhere safe.")}
            catch(c:CancellationException){throw c}catch(e:Exception){mutable.value=TransferState(message=e.message?:"This backup could not be exported.")}
        }
    }
    fun exportReport(id:String,uri:Uri,kind:ProjectExportKind) {
        if(state.value.busy)return
        viewModelScope.launch {
            mutable.value=TransferState(busy=true)
            try {reports.export(id,uri,kind);mutable.value=TransferState(message="${kind.title} exported from the saved design.")}
            catch(c:CancellationException){throw c}catch(e:Exception){mutable.value=TransferState(message=e.message?:"This file could not be exported.")}
        }
    }
}
