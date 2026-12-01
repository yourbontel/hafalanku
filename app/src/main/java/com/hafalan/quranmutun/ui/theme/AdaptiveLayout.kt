package com.hafalan.quranmutun.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

enum class ScreenLayoutClass {
    COMPACT,
    MEDIUM,
    EXPANDED;

    val useNavigationRail: Boolean
        get() = this != COMPACT

    val useTwoPaneLayout: Boolean
        get() = this == EXPANDED
}

@Composable
fun rememberScreenLayoutClass(): ScreenLayoutClass {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return classifyScreenWidth(widthDp)
}

fun classifyScreenWidth(widthDp: Int): ScreenLayoutClass = when {
    widthDp >= 720 -> ScreenLayoutClass.EXPANDED
    widthDp >= 600 -> ScreenLayoutClass.MEDIUM
    else -> ScreenLayoutClass.COMPACT
}
