package com.app.market.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.app.market.domain.model.installer.InstallerMode
import com.app.market.domain.model.installer.InstallerPrivileges
import com.app.market.platform.UiPlatform
import com.app.market.resources.Res
import com.app.market.resources.cancel
import com.app.market.resources.oobe_continue
import com.app.market.resources.oobe_install_authorizing
import com.app.market.resources.oobe_install_permission_denied
import com.app.market.resources.oobe_install_permission_title
import com.app.market.resources.oobe_install_skip
import com.app.market.ui.component.AppTextButton
import com.app.market.ui.component.GlassAwareDialog
import com.app.market.ui.component.LocalPageGlassBackdrop
import com.app.market.ui.component.OobeGlassAction
import com.app.market.ui.component.rememberOobeShader
import com.app.market.ui.theme.LocalAppDarkTheme
import com.app.market.viewmodel.InstallerSettingsUiState
import com.app.market.viewmodel.InstallerSettingsViewModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val OobeGlowRed = Color(0xFFF52828)
private val OobeGlowMid = Color(0xFF9AA8F5)
private val OobeGlowBlue = Color(0xFF4D4AD7)

@Composable
fun OobeScreen(onComplete: () -> Unit) {
    val platform = koinInject<UiPlatform>()
    if (!platform.packageInstallationSupported) {
        LaunchedEffect(Unit) { onComplete() }
        return
    }
    val viewModel = koinViewModel<InstallerSettingsViewModel>()
    val scope = rememberCoroutineScope()
    val backdrop = rememberLayerBackdrop()
    var selection by remember { mutableStateOf(InstallerSettingsUiState()) }
    var loaded by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var pendingSettings by rememberSaveable { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val busy = checking || pendingSettings

    fun advance(returning: Boolean = false) {
        if (checking || !loaded) return
        checking = true
        val draft = selection
        scope.launch {
            try {
                if (viewModel.authorizeSelection(draft)) {
                    onComplete()
                } else if (!returning && draft.mode == InstallerMode.STANDARD && platform.openUnknownSourcesSettings()) {
                    pendingSettings = true
                } else {
                    denied = true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                denied = true
            } finally {
                checking = false
            }
        }
    }

    LaunchedEffect(viewModel) {
        try {
            selection = viewModel.initialInstallerSelection()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            selection = viewModel.uiState.value
        }
        if (pendingSettings) selection = selection.copy(mode = InstallerMode.STANDARD)
        loaded = true
    }
    if (loaded) {
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            if (pendingSettings) {
                pendingSettings = false
                advance(returning = true)
            }
        }
    }

    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope { while (true) awaitPointerEvent() }
    }, contentAlignment = Alignment.TopCenter) {
        OobeColorFlow(Modifier.fillMaxSize().layerBackdrop(backdrop).background(MiuixTheme.colorScheme.background))
        CompositionLocalProvider(LocalPageGlassBackdrop provides backdrop) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxSize().systemBarsPadding().padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Text(
                        text = stringResource(Res.string.oobe_install_permission_title),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 24.dp),
                        fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
                    )
                    InstallerModeCard(selection, InstallerPrivileges()) { mode ->
                        if (loaded && !busy) {
                            selection = if (mode == InstallerMode.THIRD_PARTY) {
                                selection.copy(showInstallerPicker = true)
                            } else {
                                selection.copy(mode = mode)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OobeGlassAction(
                    text = stringResource(if (busy) Res.string.oobe_install_authorizing else Res.string.oobe_continue),
                    enabled = loaded && !busy,
                    onClick = { advance() },
                )
            }
        }
    }
    InstallerPicker(
        state = selection,
        onDismiss = { selection = selection.copy(showInstallerPicker = false) },
        onSelect = { candidate ->
            selection = selection.copy(
                mode = InstallerMode.THIRD_PARTY,
                thirdPartyInstallerPackage = candidate.packageName,
                showInstallerPicker = false,
            )
        },
    )
    GlassAwareDialog(
        show = denied,
        summary = stringResource(Res.string.oobe_install_permission_denied),
        onDismissRequest = { denied = false },
    ) {
        Column {
            AppTextButton(
                text = stringResource(Res.string.oobe_install_skip),
                onClick = onComplete,
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextButton(
                text = stringResource(Res.string.cancel),
                onClick = { denied = false },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun OobeColorFlow(
    modifier: Modifier = Modifier,
) {
    val shader = rememberOobeShader()
    val dark = LocalAppDarkTheme.current
    val opacity = if (dark) 0.21f else 0.62f
    val flow = rememberInfiniteTransition(label = "oobe-color-flow")
    val time by flow.animateFloat(
        initialValue = 0f,
        targetValue = 120f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 120_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "oobe-color-flow-time",
    )
    val admissionTime = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        admissionTime.animateTo(
            targetValue = 1.6f,
            animationSpec = tween(durationMillis = 1_600, easing = LinearEasing),
        )
    }

    Canvas(modifier = modifier) {
        if (shader != null) {
            shader.invoke(this, max(time, admissionTime.value), opacity)
            return@Canvas
        }
        drawOobeColorFlow(
            time = time,
            opacity = opacity,
            admissionTime = admissionTime.value,
        )
    }
}

private fun DrawScope.drawOobeColorFlow(
    time: Float,
    opacity: Float,
    admissionTime: Float,
) {
    val width = size.width
    val height = size.height
    val radius = max(width, height) * 0.82f
    val phase = time / 12f * (2f * PI.toFloat())
    val driftX = sin(phase.toDouble()).toFloat()
    val driftY = cos((phase * 0.73f).toDouble()).toFloat()
    val center = Offset(
        x = width * (0.38f + driftX * 0.16f),
        y = height * (0.4f + driftY * 0.12f),
    )
    val secondCenter = Offset(
        x = width * (0.7f - driftY * 0.14f),
        y = height * (0.55f + driftX * 0.13f),
    )
    val circleTime = admissionTime * 0.9f
    val maskTime = (circleTime - 0.3f).coerceIn(0f, 1f)
    val revealProgress = 1f - (1f - maskTime) * (1f - maskTime)

    val flowLayers: DrawScope.() -> Unit = {
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to OobeGlowRed.copy(alpha = 0.51f),
                    0.36f to OobeGlowMid.copy(alpha = 0.27f),
                    0.72f to OobeGlowBlue.copy(alpha = 0.2f),
                    1f to Color.Transparent,
                ),
                center = center,
                radius = radius,
            ),
            alpha = opacity,
        )
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to OobeGlowBlue.copy(alpha = 0.54f),
                    0.48f to OobeGlowMid.copy(alpha = 0.17f),
                    1f to Color.Transparent,
                ),
                center = secondCenter,
                radius = radius * 0.9f,
            ),
            alpha = opacity,
        )

        if (circleTime <= 1f) {
            val easedProgress = circleTime / (1.4f - circleTime * 0.4f)
            val outer = easedProgress.coerceIn(0.005f, 0.98f)
            val inner = (outer - 0.4f).coerceAtLeast(0f)
            val span = outer - inner
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        (inner + span * 0.02f) to Color.Transparent,
                        (inner + span * 0.2f) to Color(0xFF803407).copy(alpha = 0.4f),
                        (inner + span * 0.48f) to Color(0xFF0018A7).copy(alpha = 0.38f),
                        (inner + span * 0.78f) to Color(0xFF80E7A7).copy(alpha = 0.51f),
                        outer to Color(0xFFFFE7A7).copy(alpha = 0.18f),
                        1f to Color.Transparent,
                    ),
                    center = Offset(width * 0.5f, height * 0.4f),
                    radius = radius,
                ),
                alpha = opacity,
            )
        }
    }

    if (revealProgress < 1f) {
        val revealRadius = max(width, height) * revealProgress.coerceAtLeast(0.001f)
        val origin = Offset(width * 0.5f, height * 0.4f)
        val reveal = Path().apply {
            addOval(
                Rect(
                    left = origin.x - revealRadius,
                    top = origin.y - revealRadius,
                    right = origin.x + revealRadius,
                    bottom = origin.y + revealRadius,
                ),
            )
        }
        clipPath(reveal) { flowLayers() }
    } else {
        flowLayers()
    }
}
