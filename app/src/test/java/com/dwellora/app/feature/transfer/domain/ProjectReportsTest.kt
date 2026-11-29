package com.dwellora.app.feature.transfer.domain

import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.domain.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ProjectReportsTest {
    private val room=PlanRoom("room","Living",RoomType.LIVING,0,0f,0f,6f,5f)
    private val plan=PlanDocument(plotWidth=12f,plotDepth=12f,floorCount=1,rooms=listOf(room))
    private val project=HouseProject("home","Our home",12.0,12.0,80.0,1,2,1,1,emptyList(),1,1)
    @Test fun reportsQuoteMultilineTextAndNeutralizeSpreadsheetFormulas(){
        val w=ProjectWorkspace(project,plan,budget=listOf(BudgetLine("budget","room"," =HYPERLINK(\"bad\")\nsite",10001,9999)))
        val csv=ConstructionCsv.budget(w)
        assertTrue(csv.contains("\"' =HYPERLINK(\"\"bad\"\")\nsite\""))
        assertTrue(csv.contains("\"100.01\",\"99.99\",\"-0.02\""))
        assertFalse(csv.contains("'-0.02"))
    }
    @Test fun scheduleReportKeepsRealDatesWeightsAndNotes(){
        val task=ConstructionTask("task","room","Walls",BuildCategory.STRUCTURE,weight=8,startEpochDay=0,dueEpochDay=2,notes="Check, twice")
        val csv=ConstructionCsv.tasks(ProjectWorkspace(project,plan,tasks=listOf(task)))
        assertTrue(csv.contains("\"8\",\"1970-01-01\",\"1970-01-03\",\"Check, twice\""))
    }
    @Test fun structureModelContainsOnlyValidIndicesAndFiniteMetreCoordinates(){
        val polygon=PolygonGeometry.fromWorldPoints("poly","L shape",RoomType.LIVING,0,listOf(PlanPoint(-3f,-3f),PlanPoint(3f,-3f),PlanPoint(3f,0f),PlanPoint(0f,0f),PlanPoint(0f,3f),PlanPoint(-3f,3f)))
        val model=StructureModelExport.generate(plan.copy(rooms=listOf(polygon)))
        val vertices=model.obj.lineSequence().filter{it.startsWith("v ")}.map{it.removePrefix("v ").split(' ').map(String::toFloat)}.toList()
        val faces=model.obj.lineSequence().filter{it.startsWith("f ")}.map{it.removePrefix("f ").split(' ').map(String::toInt)}.toList()
        assertTrue(vertices.isNotEmpty());assertTrue(vertices.flatten().all{it.isFinite()})
        assertTrue(faces.flatten().all{it in 1..vertices.size})
        assertTrue(model.mtl.contains("newmtl floor_OAK"));assertTrue(model.obj.contains("mtllib dwellora.mtl"))
        val floor=model.obj.substringAfter("o floor_poly\n").substringBefore("o roof_poly\n")
        val topFaces=floor.lineSequence().filter{it.startsWith("f ")}.map{it.substring(2).split(' ').map{n->vertices[n.toInt()-1]}}.filter{points->points.all{it[1]==0f}}.toList()
        val area=topFaces.sumOf{p->abs((p[1][0]-p[0][0])*(p[2][2]-p[0][2])-(p[1][2]-p[0][2])*(p[2][0]-p[0][0])).toDouble()/2}
        assertEquals(polygon.area.toDouble(),area,.001)
    }
    @Test fun wallExportRetainsTheDoorwayVoid(){
        val model=StructureModelExport.generate(plan.copy(openings=listOf(PlanOpening("door","room:E",width=1.2f))))
        val vertices=model.obj.lineSequence().filter{it.startsWith("v ")}.map{it.substring(2).split(' ').map(String::toFloat)}.toList()
        val groups=model.obj.split("\no ").filter{it.startsWith("wall_")}
        assertTrue(groups.isNotEmpty())
        groups.forEach{group->
            val points=group.lineSequence().filter{it.startsWith("f ")}.flatMap{it.substring(2).split(' ').asSequence()}.map{vertices[it.toInt()-1]}.toList()
            val covers=3f>=points.minOf{it[0]} && 3f<=points.maxOf{it[0]} && 1f>points.minOf{it[1]} && 1f<points.maxOf{it[1]} && 0f>points.minOf{it[2]} && 0f<points.maxOf{it[2]}
            assertFalse("A wall box must not fill the centre of the door",covers)
        }
    }
    @Test fun upperFloorModelUsesThreeMetreStoreyHeights(){
        val model=StructureModelExport.generate(plan.copy(floorCount=2,rooms=listOf(room.copy(floor=1,roofStyle=RoofStyle.GABLE))))
        val heights=model.obj.lineSequence().filter{it.startsWith("v ")}.map{it.split(' ')[2].toFloat()}.toList()
        assertTrue(heights.min()>2.8f);assertTrue(heights.max()>6f)
    }
}
