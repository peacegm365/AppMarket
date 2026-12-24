package com.app.market.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.platform.AppLauncherIcon
import com.app.market.resources.Res
import com.app.market.resources.app_name
import com.app.market.resources.oobe_complete_title
import com.app.market.resources.oobe_continue
import com.app.market.resources.oobe_start
import com.app.market.ui.component.AppButton
import com.app.market.ui.component.AppIcons
import com.app.market.ui.theme.LocalAppBackgroundImage
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val OobeGlowRed = Color(0xFFF52828)
private val OobeGlowMid = Color(0xFF9AA8F5)
private val OobeGlowBlue = Color(0xFF4D4AD7)

@Composable
fun OobeScreen(
    onComplete: () -> Unit,
    animateWelcome: Boolean = true,
) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val hasAppBackground = LocalAppBackgroundImage.current != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (hasAppBackground) Modifier
                else Modifier.background(MiuixTheme.colorScheme.background),
            ),
    ) {
        OobeColorFlow(
            showAdmission = stage == 0 && animateWelcome,
            modifier = Modifier.fillMaxSize(),
        )
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                val origin = TransformOrigin(0.5f, 0.88f)
                (scaleIn(
                    animationSpec = tween(520, easing = FastOutSlowInEasing),
                    initialScale = 0.08f,
                    transformOrigin = origin,
                ) + fadeIn(tween(320))) togetherWith
                    (scaleOut(
                        animationSpec = tween(320, easing = FastOutSlowInEasing),
                        targetScale = 0.92f,
                        transformOrigin = origin,
                    ) + fadeOut(tween(240)))
            },
            label = "oobe-button-scale-transition",
        ) { currentStage ->
            if (currentStage == 0) {
                OobeWelcomePage(
                    animateEntrance = animateWelcome,
                    onContinue = { stage = 1 },
                )
            } else {
                OobeCompletePage(onComplete = onComplete)
            }
        }
    }
}

@Composable
private fun OobeColorFlow(
    showAdmission: Boolean,
    modifier: Modifier = Modifier,
) {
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
        drawOobeColorFlow(
            time = time,
            admissionTime = admissionTime.value,
            showAdmission = showAdmission,
        )
    }
}

private fun DrawScope.drawOobeColorFlow(
    time: Float,
    admissionTime: Float,
    showAdmission: Boolean,
) {
    val width = size.width
    val height = size.height
    val radius = max(width, height) * 1.2f
    val phase = time / 120f * (2f * PI.toFloat())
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
                    0f to OobeGlowRed.copy(alpha = 0.34f),
                    0.36f to OobeGlowMid.copy(alpha = 0.27f),
                    0.72f to OobeGlowBlue.copy(alpha = 0.2f),
                    1f to Color.Transparent,
                ),
                center = center,
                radius = radius,
            ),
            blendMode = BlendMode.Screen,
        )
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to OobeGlowBlue.copy(alpha = 0.24f),
                    0.48f to OobeGlowMid.copy(alpha = 0.17f),
                    1f to Color.Transparent,
                ),
                center = secondCenter,
                radius = radius * 0.9f,
            ),
            blendMode = BlendMode.Screen,
        )

        if (showAdmission && circleTime <= 1f) {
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
                        (inner + span * 0.78f) to Color(0xFF80E7A7).copy(alpha = 0.34f),
                        outer to Color(0xFFFFE7A7).copy(alpha = 0.18f),
                        1f to Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                blendMode = BlendMode.Screen,
            )
        }
    }

    if (revealProgress < 1f) {
        val revealRadius = max(width, height) * revealProgress.coerceAtLeast(0.001f)
        val reveal = Path().apply {
            addOval(
                Rect(
                    left = center.x - revealRadius,
                    top = center.y - revealRadius,
                    right = center.x + revealRadius,
                    bottom = center.y + revealRadius,
                ),
            )
        }
        clipPath(reveal) { flowLayers() }
    } else {
        flowLayers()
    }
}

@Composable
private fun OobeWelcomePage(
    animateEntrance: Boolean,
    onContinue: () -> Unit,
) {
    val logoScale = remember(animateEntrance) { Animatable(if (animateEntrance) 0.5f else 1f) }
    val logoAlpha = remember(animateEntrance) { Animatable(if (animateEntrance) 0f else 1f) }
    val buttonScale = remember(animateEntrance) { Animatable(if (animateEntrance) 0.9f else 1f) }
    val buttonAlpha = remember(animateEntrance) { Animatable(if (animateEntrance) 0f else 1f) }
    var buttonEnabled by remember(animateEntrance) { mutableStateOf(!animateEntrance) }

    LaunchedEffect(animateEntrance) {
        if (animateEntrance) {
            coroutineScope {
                launch {
                    logoScale.animateTo(0.95f, tween(440, easing = FastOutSlowInEasing))
                    logoScale.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
                }
                launch {
                    delay(60)
                    logoAlpha.animateTo(1f, tween(300, easing = LinearOutSlowInEasing))
                }
                launch {
                    delay(1_200)
                    buttonAlpha.animateTo(1f, tween(500, easing = LinearOutSlowInEasing))
                }
                launch {
                    delay(1_200)
                    buttonScale.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
                    buttonEnabled = true
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(3f))
        Column(
            modifier = Modifier.graphicsLayer {
                scaleX = logoScale.value
                scaleY = logoScale.value
                alpha = logoAlpha.value
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppLauncherIcon(
                contentDescription = stringResource(Res.string.app_name),
                modifier = Modifier.size(90.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(Res.string.app_name),
                color = MiuixTheme.colorScheme.onBackground,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(4f))
        AppButton(
            onClick = { if (buttonEnabled) onContinue() },
            enabled = buttonEnabled,
            modifier = Modifier
                .size(70.dp)
                .graphicsLayer {
                    scaleX = buttonScale.value
                    scaleY = buttonScale.value
                    alpha = buttonAlpha.value
                },
            cornerRadius = 100.dp,
            minWidth = 70.dp,
            minHeight = 70.dp,
            insideMargin = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
            Icon(
                imageVector = AppIcons.Basic.ArrowRight,
                contentDescription = stringResource(Res.string.oobe_continue),
                modifier = Modifier.size(29.dp, 20.dp),
            )
        }
        Spacer(Modifier.weight(2f))
    }
}

@Composable
private fun OobeCompletePage(onComplete: () -> Unit) {
    val logoOffset = remember { Animatable(100f) }
    val logoAlpha = remember { Animatable(0f) }
    val buttonAlpha = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }
    val completionScope = rememberCoroutineScope()
    var buttonEnabled by remember { mutableStateOf(false) }
    var isFinishing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                delay(300)
                logoOffset.animateTo(0f, tween(1_500, easing = FastOutSlowInEasing))
            }
            launch {
                delay(300)
                logoAlpha.animateTo(1f, tween(1_050, easing = LinearOutSlowInEasing))
            }
            launch {
                delay(1_000)
                buttonAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            }
            launch {
                delay(2_000)
                buttonEnabled = true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 20.dp)
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1.8f))
        Box(Modifier.weight(4f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = logoOffset.value.dp)
                    .graphicsLayer { alpha = logoAlpha.value },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppLauncherIcon(
                    contentDescription = stringResource(Res.string.app_name),
                    modifier = Modifier.size(90.dp),
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(Res.string.app_name),
                    color = MiuixTheme.colorScheme.onBackground,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(30.dp))
                Text(
                    text = stringResource(Res.string.oobe_complete_title),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 24.sp,
                    textAlign = TextAlign.Center,
                )
            }
            AppButton(
                text = stringResource(Res.string.oobe_start),
                onClick = {
                    if (buttonEnabled && !isFinishing) {
                        isFinishing = true
                        completionScope.launch {
                            coroutineScope {
                                launch { exitAlpha.animateTo(0f, tween(360, easing = LinearOutSlowInEasing)) }
                                launch { exitScale.animateTo(0.8f, tween(360, easing = FastOutSlowInEasing)) }
                            }
                            onComplete()
                        }
                    }
                },
                enabled = buttonEnabled && !isFinishing,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 336.dp)
                    .padding(bottom = 44.dp)
                    .graphicsLayer { alpha = buttonAlpha.value },
                minHeight = 50.dp,
                cornerRadius = 25.dp,
            )
        }
        Spacer(Modifier.weight(0.2f))
    }
}
