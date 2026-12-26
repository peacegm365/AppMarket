package com.app.market.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp as lerpRect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.app.market.platform.AppLauncherIcon
import com.app.market.platform.UiPlatform
import com.app.market.resources.Res
import com.app.market.resources.app_name
import com.app.market.resources.back
import com.app.market.resources.oobe_complete_title
import com.app.market.resources.oobe_continue
import com.app.market.resources.oobe_install_permission_title
import com.app.market.resources.oobe_start
import com.app.market.ui.component.AppIcons
import com.app.market.ui.component.GlassTopAppBarIconButton
import com.app.market.ui.component.LocalPageGlassBackdrop
import com.app.market.ui.component.OobeButtonColor
import com.app.market.ui.component.OobeGlassAction
import com.app.market.ui.component.OobeGlassArrow
import com.app.market.ui.component.liquid.rememberCombinedBackdrop
import com.app.market.ui.component.rememberOobeShader
import com.app.market.ui.theme.LocalAppBackgroundImage
import com.app.market.ui.theme.LocalAppDarkTheme
import com.app.market.viewmodel.InstallerSettingsViewModel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch
import com.app.market.i18n.appStringResource as stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val OobeGlowRed = Color(0xFFF52828)
private val OobeGlowMid = Color(0xFF9AA8F5)
private val OobeGlowBlue = Color(0xFF4D4AD7)

private enum class OobeStep { Welcome, Installer, Complete }

internal const val OobeExpandMillis = 520
internal const val OobeFadeDelay = 140
internal const val OobeFadeMillis = 320
internal val OobeExpandEasing = FastOutSlowInEasing

// Scale the incoming surface from the measured launch control, not a fixed screen pivot.
internal fun Modifier.oobeExpandFrom(
    origin: Rect,
    progress: () -> Float,
    opacity: () -> Float,
): Modifier = graphicsLayer {
    val p = progress()
    val width = size.width.coerceAtLeast(1f)
    val height = size.height.coerceAtLeast(1f)
    scaleX = lerp(origin.width / width, 1f, p)
    scaleY = lerp(origin.height / height, 1f, p)
    translationX = (origin.center.x - width / 2f) * (1f - p)
    translationY = (origin.center.y - height / 2f) * (1f - p)
    // Compensate for independent X/Y scaling so the first frame is a circle or capsule.
    val radius = origin.height * 0.5f * (1f - p)
    val corner = CornerRadius(radius / scaleX, radius / scaleY)
    shape = GenericShape { bounds, _ ->
        addRoundRect(RoundRect(Rect(Offset.Zero, bounds), corner))
    }
    clip = p < 1f
    alpha = opacity()
}

@Composable
fun OobeScreen(enteringApp: Boolean, onComplete: (Rect) -> Unit) {
    val hasInstaller = koinInject<UiPlatform>().packageInstallationSupported
    var step by rememberSaveable { mutableStateOf(OobeStep.Welcome) }
    var button by remember { mutableStateOf(Rect.Zero) }
    val open = remember { Animatable(if (step == OobeStep.Welcome) 0f else 1f) }
    val slide = remember { Animatable(if (hasInstaller && step == OobeStep.Complete) 1f else 0f) }
    // Drive the same geometry and easing backwards, including an interrupted entrance.
    LaunchedEffect(step) {
        val target = if (step == OobeStep.Welcome) 0f else 1f
        val end = if (hasInstaller && step == OobeStep.Complete) 1f else 0f
        slide.animateTo(end, tween((350 * abs(end - slide.value)).roundToInt(), easing = LinearEasing))
        open.animateTo(target, tween((OobeExpandMillis * abs(target - open.value)).roundToInt(), easing = LinearEasing))
    }
    val back: () -> Unit = {
        if (!enteringApp) {
            step = if (hasInstaller && step == OobeStep.Complete) OobeStep.Installer else OobeStep.Welcome
        }
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = step != OobeStep.Welcome || open.value > 0f,
        onBackCompleted = back,
    )
    val opening = OobeExpandEasing.transform(open.value)
    val sliding = FastOutSlowInEasing.transform(slide.value)
    OobeBackground(configuring = opening * (1f - sliding) * (if (hasInstaller) 1f else 0f)) {
        // Keep the measured control alive: returning must not replay the first-run logo animation.
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - opening }) {
            OobeWelcomePage(
                ready = step == OobeStep.Welcome && open.value == 0f,
                onBounds = { button = it },
                onContinue = { step = if (hasInstaller) OobeStep.Installer else OobeStep.Complete },
            )
        }
        if (step != OobeStep.Welcome || open.value > 0f) {
            val fade = ((open.value * OobeExpandMillis - OobeFadeDelay) / OobeFadeMillis).coerceIn(0f, 1f)
            Box(Modifier.fillMaxSize().drawWithContent {
                if (opening >= 1f || button.isEmpty) {
                    drawContent()
                } else {
                    // Expand a rounded window, not the text and cards inside it.
                    val frame = lerpRect(button, Rect(Offset.Zero, size), opening)
                    val radius = button.height * 0.5f * (1f - opening)
                    val path = Path().apply { addRoundRect(RoundRect(frame, CornerRadius(radius))) }
                    clipPath(path) {
                        this@drawWithContent.drawContent()
                        drawRect(OobeButtonColor.copy(alpha = 1f - fade))
                        inset(button.left, button.top, size.width - button.right, size.height - button.bottom) {
                            inset(size.width * 41f / 140f, size.height * 50f / 140f) {
                                drawWelcomeArrow((1f - opening * 5f).coerceAtLeast(0f))
                            }
                        }
                    }
                }
            }) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade }) {
                    if (hasInstaller) {
                        Box(Modifier.fillMaxSize().graphicsLayer { translationX = -size.width * sliding }) {
                            OobeInstallerPage {
                                if (step == OobeStep.Installer && opening == 1f) step = OobeStep.Complete
                            }
                        }
                    }
                    if (!hasInstaller || slide.value > 0f || step == OobeStep.Complete) {
                        Box(Modifier.fillMaxSize().graphicsLayer {
                            translationX = if (hasInstaller) size.width * (1f - sliding) else 0f
                        }) {
                            OobeCompletePage(enteringApp || step != OobeStep.Complete || opening < 1f ||
                                (hasInstaller && sliding < 1f), onComplete)
                        }
                    }
                    if (!enteringApp) OobeBack(back)
                }
            }
        }
    }
}

@Composable
private fun OobeBack(onBack: () -> Unit) {
    Box(Modifier.systemBarsPadding().padding(start = 16.dp, top = 8.dp)) {
        GlassTopAppBarIconButton(onClick = onBack) {
            Icon(imageVector = AppIcons.Back, contentDescription = stringResource(Res.string.back), tint = MiuixTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun OobeBackground(configuring: Float, content: @Composable () -> Unit) {
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope { while (true) awaitPointerEvent() }
    }) {
        OobeColorFlow(
            configuring = configuring,
            modifier = Modifier.fillMaxSize().layerBackdrop(backdrop).background(MiuixTheme.colorScheme.background),
        )
        CompositionLocalProvider(
            LocalPageGlassBackdrop provides backdrop,
            LocalAppBackgroundImage provides null,
            content = content,
        )
    }
}

@Composable
private fun OobeInstallerPage(onContinue: () -> Unit) {
    val viewModel = koinViewModel<InstallerSettingsViewModel>()
    val settings by viewModel.uiState.collectAsStateWithLifecycle()
    val privileges by viewModel.privileges.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refreshPrivileges() }
    InstallerPicker(settings, viewModel::dismissThirdPartyInstallerPicker, viewModel::selectThirdPartyInstaller)
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        viewModel.awaitInstallerSettings()
        loaded = true
    }
    // Cards read only the background. The floating action reads both layers, never itself.
    val listLayer = rememberLayerBackdrop()
    val background = LocalPageGlassBackdrop.current
    val actionBackdrop = if (background == null) listLayer else rememberCombinedBackdrop(background, listLayer)
    Box(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(top = 56.dp), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxSize().layerBackdrop(listLayer),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") {
                Text(
                    text = stringResource(Res.string.oobe_install_permission_title),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 20.dp),
                    fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            if (loaded) installerSettingsItems(settings, privileges, viewModel, viewModel::setMode)
        }
        OobeGlassAction(
            text = stringResource(Res.string.oobe_continue),
            backdrop = actionBackdrop,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 24.dp),
            onClick = onContinue,
        )
    }
}

@Composable
private fun OobeCompletePage(enteringApp: Boolean, onStart: (Rect) -> Unit) {
    var buttonBounds by remember { mutableStateOf(Rect.Zero) }
    Box(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp)) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(top = 64.dp, bottom = 124.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AppLauncherIcon(stringResource(Res.string.app_name), Modifier.size(90.dp))
            Spacer(Modifier.height(20.dp))
            OobeTitle()
            Spacer(Modifier.height(30.dp))
            Text(
                text = stringResource(Res.string.oobe_complete_title),
                color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.75f),
                fontSize = 24.sp, textAlign = TextAlign.Center,
            )
        }
        OobeGlassAction(
            text = stringResource(Res.string.oobe_start),
            enabled = !enteringApp && buttonBounds.width > 0f && buttonBounds.height > 0f,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp)
                .onGloballyPositioned { buttonBounds = it.boundsInRoot() },
            onClick = { onStart(buttonBounds) },
        )
    }
}

private val CubicOut = Easing { t -> 1f - (1f - t) * (1f - t) * (1f - t) }

// HyperCeiler Provision f85cae5: provision_startup_layout.xml and AnimHelper.startPage*.
@Composable
private fun OobeWelcomePage(ready: Boolean, onBounds: (Rect) -> Unit, onContinue: () -> Unit) {
    val logoScale = remember { Animatable(0.5f) }
    val logoAlpha = remember { Animatable(0f) }
    val button = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(0.95f, tween(440, easing = Easing { sin(it * PI / 2).toFloat() }))
            logoScale.animateTo(1f, tween(700, easing = CubicOut))
        }
        launch { logoAlpha.animateTo(1f, tween(300, delayMillis = 60, easing = LinearOutSlowInEasing)) }
        button.animateTo(1f, tween(450, delayMillis = 1340, easing = CubicOut))
    }
    val brand = Modifier.graphicsLayer {
        scaleX = logoScale.value
        scaleY = logoScale.value
        alpha = logoAlpha.value
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Keep the three weights bounded even in a short landscape window.
        val titleHeight = with(LocalDensity.current) { 45.28.sp.toDp() }
        val pageHeight = maxOf(maxHeight, 90.dp + (titleHeight + 112.dp) * 2.25f)
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                modifier = Modifier.fillMaxWidth().height(pageHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.weight(30f))
                AppLauncherIcon(stringResource(Res.string.app_name), brand.size(90.dp))
                Box(Modifier.weight(40f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.padding(top = 20.dp).then(brand)) { OobeTitle() }
                    OobeGlassArrow(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(4.5.dp).size(70.dp)
                            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
                            .graphicsLayer {
                                scaleX = 0.9f + button.value * 0.1f
                                scaleY = scaleX
                                alpha = button.value
                            },
                        onClick = {
                            if (ready && button.value == 1f) {
                                onContinue()
                            }
                        },
                    ) {
                        val description = stringResource(Res.string.oobe_continue)
                        Canvas(Modifier.size(29.dp, 20.dp).semantics { contentDescription = description }) {
                            drawWelcomeArrow(1f)
                        }
                    }
                }
                Spacer(Modifier.weight(20f))
            }
        }
    }
}

private fun DrawScope.drawWelcomeArrow(alpha: Float) {
    val color = Color.White.copy(alpha = alpha)
    val stroke = size.height * 0.112f
    val tip = Offset(size.width * 0.93f, center.y)
    val tail = Offset(size.width * 0.07f, center.y)
    val head = size.height * 0.4f
    drawLine(color, tail, tip, stroke, StrokeCap.Round)
    drawLine(color, tip, tip - Offset(head, head), stroke, StrokeCap.Round)
    drawLine(color, tip, tip + Offset(-head, head), stroke, StrokeCap.Round)
}

@Composable
private fun OobeTitle() {
    Text(
        text = stringResource(Res.string.app_name),
        color = if (LocalAppDarkTheme.current) Color(0xFFD6D7FF) else Color(0xFF3936A5),
        fontSize = 36.sp,
        lineHeight = 45.28.sp,
        maxLines = 1,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun OobeColorFlow(
    configuring: Float,
    modifier: Modifier = Modifier,
) {
    val shader = rememberOobeShader()
    val dark = LocalAppDarkTheme.current
    val opacity = if (dark) lerp(0.36f, 0.28f, configuring) else lerp(1f, 0.82f, configuring)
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
