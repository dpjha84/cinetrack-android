package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** A 24dp icon from its outline, built when it is first shown. */
internal fun icon(path: String, mirrored: Boolean = false): Lazy<ImageVector> = lazy(LazyThreadSafetyMode.NONE) {
    ImageVector.Builder("icon", 24.dp, 24.dp, 24f, 24f, autoMirror = mirrored)
        .addPath(addPathNodes(path), fill = SolidColor(Color.Black))
        .build()
}
