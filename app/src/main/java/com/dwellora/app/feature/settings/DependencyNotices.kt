package com.dwellora.app.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.designsystem.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class NoticeState(val loading:Boolean=true,val text:List<String> = emptyList(),val error:Boolean=false)
@Composable
fun DependencyNotices(onDismiss:()->Unit) {
    val context=LocalContext.current
    val state by produceState(NoticeState()) {
        value=try{withContext(Dispatchers.IO){NoticeState(false,context.assets.open("third_party_notices.txt").bufferedReader().use{it.readText()}.chunked(3000))}}
        catch(cancelled:CancellationException){throw cancelled}catch(_:Exception){NoticeState(false,error=true)}
    }
    DwelloraSheet(onDismiss){
        Text("Third-party notices",style=MaterialTheme.typography.headlineMedium)
        when{
            state.loading->LoadingPanel("Opening dependency notices…")
            state.error->Text("Notices could not be opened. Please close and retry.",color=MaterialTheme.colorScheme.error)
            else->LazyColumn(Modifier.fillMaxWidth().heightIn(min=80.dp,max=360.dp).weight(1f,fill=false),verticalArrangement=Arrangement.spacedBy(8.dp)){
                items(state.text){Text(it,style=MaterialTheme.typography.bodySmall)}
            }
        }
        TextButton(onClick=onDismiss){Text("Done")}
    }
}
