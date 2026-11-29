package com.dwellora.app.feature.planner.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.dwellora.app.feature.design.domain.SolarStudy
import com.dwellora.app.feature.design.presentation.DimensionField
import java.time.LocalDate
import java.time.OffsetDateTime

@Composable
fun SolarStudyControls(site:SolarStudy?,saving:Boolean,notice:String?,onSave:(SolarStudy?)->Unit) {
    var latitude by rememberSaveable(site){mutableStateOf(site?.latitude?.toString().orEmpty())}
    var longitude by rememberSaveable(site){mutableStateOf(site?.longitude?.toString().orEmpty())}
    var date by rememberSaveable(site){mutableStateOf(site?.epochDay?.let{LocalDate.ofEpochDay(it).toString()}?:LocalDate.now().toString())}
    var offset by rememberSaveable(site){mutableStateOf(((site?.utcOffsetMinutes?:OffsetDateTime.now().offset.totalSeconds.div(60))/60.0).toString())}
    var bearing by rememberSaveable(site){mutableStateOf((site?.planUpAzimuthDegrees?:0f).toString())}
    Text("Site sun study",style=MaterialTheme.typography.titleLarge)
    Text("Enter the site manually. No GPS or network request is used. The UTC offset must include daylight saving for the chosen date.",style=MaterialTheme.typography.bodySmall)
    // Text keyboards allow signed coordinates on keyboards without a signed decimal layout.
    OutlinedTextField(latitude,{latitude=it.take(20)},label={Text("Latitude · north positive")},singleLine=true)
    OutlinedTextField(longitude,{longitude=it.take(20)},label={Text("Longitude · east positive")},singleLine=true)
    OutlinedTextField(date,{date=it.take(10)},label={Text("Date · YYYY-MM-DD")},singleLine=true)
    OutlinedTextField(offset,{offset=it.take(8)},label={Text("UTC offset · hours, e.g. 5.5")},singleLine=true)
    DimensionField("Plan up · bearing from true north °",bearing,{bearing=it})
    val candidate=runCatching{SolarStudy(latitude.toDouble(),longitude.toDouble(),LocalDate.parse(date).toEpochDay(),offset.toBigDecimal().multiply(java.math.BigDecimal(60)).intValueExact(),bearing.toFloat()).also{it.requireValid()}}.getOrNull()
    Button(onClick={candidate?.let(onSave)},enabled=candidate!=null && !saving){Text("Save site & date")}
    if(site!=null)TextButton(onClick={onSave(null)},enabled=!saving){Text("Remove saved site")}
    notice?.let{Text(it)}
    Text("Approximate solar direction drives the real 3D light. It does not estimate weather, terrain, indoor daylight levels or regulatory compliance.",style=MaterialTheme.typography.bodySmall)
}
