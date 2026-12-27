package com.app.market.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect

fun interface OobeStageLauncher {
    fun launch(
        hasInstaller: Boolean,
        bounds: Rect,
        onExitStarted: () -> Unit,
        onExitFinished: () -> Unit,
    )
}

enum class OobeWelcomeMotion {
    Brand,
    Continue,
}

@Composable
expect fun OobeWelcomeMotionHost(
    motion: OobeWelcomeMotion,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
)

@Composable
expect fun rememberOobeStageLauncher(
    onComplete: (Rect) -> Unit,
    onCancelled: () -> Unit,
): OobeStageLauncher

expect val supportsOobeNativeStageActivities: Boolean
