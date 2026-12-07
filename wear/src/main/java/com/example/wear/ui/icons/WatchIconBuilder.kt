package com.example.wear.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

internal class WatchIconScope(private val builder: ImageVector.Builder) {
    fun fillPath(block: PathBuilder.() -> Unit) {
        val nodes = PathBuilder().apply(block).nodes
        builder.addPath(
            pathData = nodes,
            fill = SolidColor(Color.Black),
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel
        )
    }
}

internal fun watchVectorIcon(
    name: String,
    autoMirror: Boolean = false,
    block: WatchIconScope.() -> Unit
): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    )
    WatchIconScope(builder).block()
    return builder.build()
}
