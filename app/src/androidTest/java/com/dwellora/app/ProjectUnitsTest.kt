package com.dwellora.app

import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.*
import com.dwellora.app.feature.projects.presentation.ProjectEditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class ProjectUnitsTest {
    @Test fun squareFeetEntryStoresSIAndCurrencyCannotBeRelabelled()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),DwelloraDatabase::class.java).build()
        try {
            val repository=OfflineProjectRepository(db.projectDao())
            val vm=withContext(Dispatchers.Main){ProjectEditorViewModel(SavedStateHandle(mapOf("projectId" to "new")),GetProject(repository),SaveProject(repository))}
            withTimeout(10_000){while(vm.state.value.loading)delay(10)}
            withContext(Dispatchers.Main){vm.areaUnit(AreaUnit.SQUARE_FEET);vm.update{it.copy(name="Currency home",area="1000",currencyCode="AED")};vm.save()}
            withTimeout(10_000){while(vm.state.value.saving || vm.state.value.savedId==null){assertNull(vm.state.value.error);assertTrue(vm.state.value.errors.toString(),vm.state.value.errors.isEmpty());delay(10)}}
            val project=repository.getProject(vm.state.value.savedId!!)!!
            assertEquals(92.90304,project.builtUpAreaSqm,.000001);assertEquals("AED",project.currencyCode)
            try{repository.save(project.copy(currencyCode="USD"));fail("Even a direct repository write must preserve currency")}
            catch(_:IllegalArgumentException){}
            assertEquals("AED",repository.getProject(project.id)!!.currencyCode)
        }finally{db.close()}
    }
}
