package com.dwellora.app.feature.planner.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.dwellora.app.feature.design.domain.PlanDocument
import com.dwellora.app.feature.design.domain.StairGeometry
import com.google.android.filament.MaterialInstance
import io.github.sceneview.*
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size

@Composable
fun SceneScope.ConnectedStairs(plan:PlanDocument,floor:Int,floorStep:Float,allFloors:Boolean,timber:MaterialInstance) {
    for(stair in plan.staircases) {
        val lower=plan.rooms.firstOrNull{it.id==stair.lowerRoomId}?:continue
        if(allFloors || lower.floor==floor || lower.floor+1==floor)key("stairs:${stair.id}") {
            Node(position=Position(stair.x,lower.floor*floorStep,stair.z),rotation=Rotation(y=stair.rotation.toFloat())) {
                repeat(StairGeometry.STEPS) { index->
                    val height=(index+1)*StairGeometry.STOREY/StairGeometry.STEPS
                    CubeNode(size=Size(stair.width,height,stair.run/StairGeometry.STEPS),
                        position=Position(0f,height/2,-stair.run/2+(index+.5f)*stair.run/StairGeometry.STEPS),
                        materialInstance=timber,apply={name="room:${stair.lowerRoomId}"})
                }
            }
        }
    }
}
