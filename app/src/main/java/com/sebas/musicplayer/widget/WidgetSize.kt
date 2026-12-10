package com.sebas.musicplayer.widget

/** Qué diseño del widget toca. */
enum class WidgetSize { SMALL, MEDIUM, LARGE }

/** Lado de la funda en píxeles: solo el widget grande la estira lo suficiente para necesitar más. */
fun artSideFor(size: WidgetSize): Int = if (size == WidgetSize.LARGE) 600 else 300

internal const val MEDIUM_FROM_DP = 110
internal const val LARGE_FROM_DP = 230

/** [heightDp] 0 = el sistema aún no informa el tamaño. */
fun widgetSizeFor(heightDp: Int): WidgetSize = when {
    heightDp <= 0 -> WidgetSize.MEDIUM
    heightDp < MEDIUM_FROM_DP -> WidgetSize.SMALL
    heightDp < LARGE_FROM_DP -> WidgetSize.MEDIUM
    else -> WidgetSize.LARGE
}
