@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
package com.dwellora.app.core.designsystem

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

val LocalProjectTransitionScope=staticCompositionLocalOf<SharedTransitionScope?>{null}
val LocalProjectAnimatedScope=staticCompositionLocalOf<AnimatedVisibilityScope?>{null}

@Composable
fun Modifier.projectTitleTransition(id:String):Modifier {
    val shared=LocalProjectTransitionScope.current
    val animated=LocalProjectAnimatedScope.current
    return if(shared==null || animated==null || LocalMotion.current.reduced)this else with(shared){
        sharedElement(rememberSharedContentState("project-title:$id"),animatedVisibilityScope=animated)
    }
}
