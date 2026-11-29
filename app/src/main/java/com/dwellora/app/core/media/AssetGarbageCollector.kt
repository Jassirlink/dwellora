package com.dwellora.app.core.media

import androidx.room.withTransaction
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.feature.build.data.WorkspaceCodec
import com.dwellora.app.feature.design.domain.PlanRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

/** Fail closed on unreadable records. The grace period protects images awaiting a save/import. */
@Singleton
class AssetGarbageCollector @Inject constructor(private val database:DwelloraDatabase,private val assets:UserAssets) {
    suspend fun collect(now:Long=System.currentTimeMillis()):Int=withContext(Dispatchers.IO) {
        database.withTransaction {
            val names=mutableSetOf<String>()
            fun visit(value:JsonElement) {
                when(value) {
                    is JsonObject->value.forEach{(key,child)->
                        if(key=="fileName") {
                            val name=child.jsonPrimitive.content
                            require(PlanRules.safeAssetName(name)) { "An asset reference could not be verified." }
                            names+=name
                        } else visit(child)
                    }
                    is JsonArray->value.forEach(::visit)
                    else->Unit
                }
            }
            database.openHelper.readableDatabase.query("SELECT payload FROM plan_documents UNION ALL SELECT payload FROM site_snapshots UNION ALL SELECT payload FROM site_photos UNION ALL SELECT payload FROM design_draft_steps UNION ALL SELECT payload FROM ar_reference_images").use{cursor->
                while(cursor.moveToNext())visit(WorkspaceCodec.json.parseToJsonElement(cursor.getString(0)))
            }
            assets.collectionCandidates().count{file->
                file.name !in names && file.lastModified()>0 && now-file.lastModified()>GRACE_MS && file.delete()
            }
        }
    }
    companion object {const val GRACE_MS=24L*60*60*1000}
}
