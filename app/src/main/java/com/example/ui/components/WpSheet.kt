package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.WpShapes
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.util.focusRing

/**
 * Every sheet in the app. It slides up from the bottom and can be dragged away; on a TV it is a dialog in
 * the middle, because there is no finger to drag with and the arrow keys would push a sheet off the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WpSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    content: @Composable ColumnScope.() -> Unit
) {
    if (LocalAdaptiveLayoutInfo.current.isTelevision) {
        Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = WpShapes.large,
                color = containerColor,
                modifier = Modifier.padding(vertical = 27.dp).widthIn(max = 640.dp).focusRing().then(modifier)
            ) {
                Column(Modifier.fillMaxWidth().padding(top = 16.dp), content = content)
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = containerColor,
            modifier = Modifier.focusRing().then(modifier),
            content = content
        )
    }
}
