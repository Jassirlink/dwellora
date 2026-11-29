package com.dwellora.app

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.designsystem.DwelloraTheme
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.core.preferences.UserPreferences
import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.build.presentation.PhotoComparison
import com.dwellora.app.feature.build.presentation.PhotoProposal
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

class PhotoAlignmentUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun suggestionRequiresPreviewAndExplicitSave(){
        val assets=UserAssets(ApplicationProvider.getApplicationContext<Context>())
        val name=UUID.randomUUID().toString()+".jpg"
        val bitmap=Bitmap.createBitmap(80,50,Bitmap.Config.ARGB_8888).apply{eraseColor(android.graphics.Color.GREEN)}
        assets.file(name).outputStream().use{bitmap.compress(Bitmap.CompressFormat.JPEG,90,it)};bitmap.recycle()
        try{
            val dream=SitePhoto("dream","room",PhotoKind.DREAM,name,"",0)
            val reality=dream.copy(id="reality",kind=PhotoKind.REALITY)
            val alignment=PhotoAlignment(dream.id,.1f,-.1f)
            val saved=AtomicReference<PhotoAlignment?>()
            compose.setContent{DwelloraTheme(UserPreferences(reduceMotion=true,haptics=false)){
                Column(Modifier.verticalScroll(rememberScrollState())){
                    PhotoComparison(dream,reality,false,PhotoProposal(reality.id,RegistrationSuggestion(alignment,.8f)),{},{saved.set(it)})
                }
            }}
            compose.onNodeWithText("Align photographs").performScrollTo().performClick()
            assertNull(saved.get())
            compose.onNodeWithText("Preview suggested alignment").performScrollTo().performClick()
            compose.onNodeWithText("Horizontal shift · 10%").assertExists()
            assertNull(saved.get())
            compose.onNodeWithText("Save alignment").performScrollTo().performClick()
            assertEquals(alignment,saved.get())
        }finally{assets.delete(name)}
    }
}
