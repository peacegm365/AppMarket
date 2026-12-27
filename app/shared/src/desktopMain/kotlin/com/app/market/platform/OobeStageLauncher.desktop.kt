package com.app.market.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect

actual val supportsOobeNativeStageActivities: Boolean = false

@Composable
actual fun OobeWelcomeMotionHost(
    motion: OobeWelcomeMotion,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        content()
    }
}

@Composable
actual fun rememberOobeStageLauncher(
    onComplete: (Rect) -> Unit,
    onCancelled: () -> Unit,
): OobeStageLauncher = remember {
    OobeStageLauncher { _, _, _, _ -> }
}
