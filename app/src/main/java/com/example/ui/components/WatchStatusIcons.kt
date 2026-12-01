package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.WatchStatus

/** One icon per watch status, shared by Library and the title page. */
val WatchStatus.icon: ImageVector
    get() = when (this) {
        WatchStatus.PLAN_TO_WATCH -> Icons.Default.Bookmark
        WatchStatus.WATCHING -> Icons.Default.Visibility
        WatchStatus.COMPLETED -> Icons.Default.CheckCircle
        WatchStatus.ON_HOLD -> Icons.Default.PauseCircle
        WatchStatus.DROPPED -> Icons.Default.Cancel
        WatchStatus.NONE -> Icons.Default.RadioButtonUnchecked
    }
