package com.dwellora.app.feature.transfer

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import com.dwellora.app.feature.transfer.domain.ProjectExportKind

class ProjectReportDestination:ActivityResultContract<ProjectExportKind,Uri?>() {
    override fun createIntent(context:Context,input:ProjectExportKind)=Intent(Intent.ACTION_CREATE_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE).setType(input.mime)
        .putExtra(Intent.EXTRA_TITLE,"Dwellora-${input.name.lowercase()}.${input.extension}")
    override fun parseResult(resultCode:Int,intent:Intent?):Uri?=if(resultCode==Activity.RESULT_OK)intent?.data else null
}
