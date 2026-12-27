package com.app.market.ui.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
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
import com.app.market.ui.component.CollapsibleMarketScaffold
import com.app.market.ui.component.LocalPageGlassBackdrop
import com.app.market.ui.component.OobeButtonColor
import com.app.market.ui.component.OobeGlassAction
import com.app.market.ui.component.OobeGlassArrow
import com.app.market.ui.component.rememberOobeShader
import com.app.market.ui.navigation.MarketNavDisplay
import com.app.market.ui.navigation.Navigator
import com.app.market.ui.theme.LocalAppBackgroundImage
import com.app.market.ui.theme.LocalAppDarkTheme
import com.app.market.viewmodel.InstallerSettingsViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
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

@Serializable
private sealed interface OobePage : NavKey {
    @Serializable
    data object Installer : OobePage

    @Serializable
    data object Complete : OobePage
}

internal const val OobeExpandMillis = 520
// Use the same linear playhead for the button lift and the reveal, including on back.
private const val ButtonPeak = 0.2f

internal fun oobeRevealProgress(progress: Float): Float =
    FastOutSlowInEasing.transform(((progress - ButtonPeak) / (1f - ButtonPeak)).coerceIn(0f, 1f))

private fun Modifier.oobeButtonPop(progress: Float): Modifier = graphicsLayer {
    val lift = (1f - abs(progress / ButtonPeak - 1f)).coerceIn(0f, 1f)
    val pop = LinearOutSlowInEasing.transform(lift)
    scaleX = 1f + 0.12f * pop
    scaleY = scaleX
    translationY = -6.dp.toPx() * pop
}

// Core Animation's default timing curve; the linear playhead also samples it in reverse.
private val WelcomeTiming = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private const val WelcomeLiftEnd = 0.16f
private fun welcomeLift(progress: Float): Float =
    WelcomeTiming.transform((progress / WelcomeLiftEnd).coerceIn(0f, 1f))

@Composable
private fun WelcomeButtonTransition(button: ImageBitmap, bounds: Rect, viewportOrigin: Offset, progress: Float) {
    val radius = minOf(button.width, button.height) / 2f
    val buttonCenter = Offset(button.width / 2f, button.height / 2f)
    val outline = remember(button) {
        Path().apply { addOval(Rect(center = buttonCenter, radius = radius)) }
    }
    Canvas(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = 1f - WelcomeTiming.transform(progress) }
            .zIndex(2f),
    ) {
        val lift = welcomeLift(progress)
        val growth = WelcomeTiming.transform(progress)
        val start = bounds.center - viewportOrigin - Offset(0f, 6.dp.toPx() * lift)
        val target = start + (center - start) * growth
        // End the expansion at the corners rather than leaving a hard circular edge on screen.
        val coverScale = (Offset(size.width, size.height).getDistance() / 2f + 1.dp.toPx()) / radius
        val scale = lerp(1f + 0.12f * lift, max(1.12f, coverScale), growth)
        withTransform({
            translate(target.x, target.y)
            scale(scale, scale, pivot = Offset.Zero)
            translate(-buttonCenter.x, -buttonCenter.y)
        }) {
            clipPath(outline) {
                // Preserve the real glass pixels without letting them see through the page.
                drawRect(OobeButtonColor, size = Size(button.width.toFloat(), button.height.toFloat()))
                drawImage(button)
            }
        }
    }
}

// Reveal the destination through a rounded window that grows from the launch button.
internal fun Modifier.oobeExpandFrom(
    origin: Rect,
    progress: () -> Float,
    opacity: () -> Float,
): Modifier = graphicsLayer {
    val p = progress().coerceIn(0f, 1f)
    val radius = origin.height * 0.5f
    shape = GenericShape { bounds, _ ->
        val left = lerp(origin.left, 0f, p)
        val top = lerp(origin.top, 0f, p)
        val right = lerp(origin.right, bounds.width, p)
        val bottom = lerp(origin.bottom, bounds.height, p)
        addRoundRect(
            RoundRect(
                Rect(left, top, right, bottom),
                CornerRadius(radius, radius),
            ),
        )
    }
    clip = p < 1f
    scaleX = lerp(0.94f, 1f, p)
    scaleY = scaleX
    transformOrigin = TransformOrigin(
        pivotFractionX = (origin.center.x / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f),
        pivotFractionY = (origin.center.y / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f),
    )
    alpha = opacity()
}

@Composable
fun OobeScreen(enteringApp: Boolean, appEnterProgress: () -> Float, onComplete: (Rect) -> Unit) {
    val hasInstaller = koinInject<UiPlatform>().packageInstallationSupported
    val initialPage = if (hasInstaller) OobePage.Installer else OobePage.Complete
    val backStack = rememberNavBackStack<OobePage>(initialPage)
    val navigator = remember(backStack) { Navigator(backStack) }
    var showingWelcome by rememberSaveable { mutableStateOf(true) }
    var navMounted by remember { mutableStateOf(false) }
    var welcomeTransitioning by remember { mutableStateOf(false) }
    var returningToWelcome by remember { mutableStateOf(false) }
    var welcomeButton by remember { mutableStateOf(Rect.Zero) }
    var welcomeSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var capturingWelcomeButton by remember { mutableStateOf(false) }
    val welcomeLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var welcomePlayhead by remember { mutableStateOf(Animatable(0f)) }
    var transitionOrigin by remember { mutableStateOf(Offset.Zero) }

    fun returnToWelcome() {
        if (enteringApp || showingWelcome || welcomeTransitioning || navigator.current() != initialPage) return
        val animation = Animatable(1f)
        welcomePlayhead = animation
        showingWelcome = true
        welcomeTransitioning = true
        returningToWelcome = true
        scope.launch {
            try {
                animation.animateTo(0f, tween(OobeExpandMillis, easing = LinearEasing))
            } finally {
                welcomeTransitioning = false
                returningToWelcome = false
            }
        }
    }

    fun openWelcomeDestination(bounds: Rect) {
        if (enteringApp || capturingWelcomeButton || welcomeTransitioning) return
        capturingWelcomeButton = true
        scope.launch {
            try {
                welcomeSnapshot = welcomeLayer.toImageBitmap()
                welcomeButton = bounds
                val animation = Animatable(0f)
                welcomePlayhead = animation
                welcomeTransitioning = true
                animation.animateTo(1f, tween(OobeExpandMillis, easing = LinearEasing))
                navMounted = true
                showingWelcome = false
            } finally {
                welcomeTransitioning = false
                capturingWelcomeButton = false
            }
        }
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = !showingWelcome && !welcomeTransitioning && backStack.size == 1,
        onBackCompleted = ::returnToWelcome,
    )

    val welcomeProgress = if (welcomeTransitioning && welcomeSnapshot != null) welcomePlayhead.value else null
    val opening = WelcomeTiming.transform(welcomePlayhead.value)
    val configuring = when {
        welcomeTransitioning -> opening
        showingWelcome -> 0f
        else -> 1f
    }

    OobeBackground(configuring = configuring, onPositioned = { transitionOrigin = it }) {
        Box(
            Modifier.fillMaxSize().zIndex(if (returningToWelcome) 1f else 0f)
                .then(if (welcomeTransitioning) Modifier.graphicsLayer {
                    scaleX = lerp(1f, 0.86f, opening)
                    scaleY = scaleX
                    alpha = 1f - opening
                } else Modifier)
                .then(if (showingWelcome || welcomeTransitioning) Modifier else Modifier.layout { measurable, constraints ->
                    val content = measurable.measure(constraints)
                    layout(content.width, content.height) {}
                }),
        ) {
            OobeWelcomePage(
                ready = showingWelcome && !welcomeTransitioning && !capturingWelcomeButton && !enteringApp,
                buttonLayer = welcomeLayer,
                hideButton = welcomeProgress != null,
                onContinue = ::openWelcomeDestination,
            )
        }

        if (welcomeTransitioning && !returningToWelcome) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val origin = welcomeButton.center - transitionOrigin
                    val pageCenter = Offset(size.width / 2f, size.height / 2f)
                    val liftedOrigin = origin - Offset(0f, 6.dp.toPx() * welcomeLift(welcomePlayhead.value))
                    val center = liftedOrigin + (pageCenter - liftedOrigin) * opening
                    scaleX = lerp((welcomeButton.width / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f), 1f, opening)
                    scaleY = lerp((welcomeButton.height / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f), 1f, opening)
                    translationX = center.x - pageCenter.x
                    translationY = center.y - pageCenter.y
                    alpha = opening
                },
            ) {
                if (hasInstaller) {
                    OobeInstallerPage(onBack = {}, active = false, onContinue = {})
                } else {
                    OobeCompletePage(enabled = false, buttonPop = 0f, onStart = {})
                }
            }
        }

        if (navMounted) {
            Box(
                Modifier.fillMaxSize().then(
                    if (!showingWelcome || returningToWelcome) Modifier else Modifier.layout { measurable, constraints ->
                        val content = measurable.measure(constraints)
                        layout(content.width, content.height) {}
                    },
                ),
            ) {
                MarketNavDisplay(navigator) { swipeBackDirection ->
                    entry<OobePage.Installer>(swipeDismiss = swipeBackDirection) {
                        OobeInstallerPage(
                            onBack = ::returnToWelcome,
                            active = !showingWelcome && !welcomeTransitioning && navigator.current() == OobePage.Installer,
                            onContinue = { navigator.push(OobePage.Complete) },
                        )
                    }
                    entry<OobePage.Complete>(swipeDismiss = swipeBackDirection) {
                        OobeCompletePage(
                            enabled = !showingWelcome && !welcomeTransitioning && navigator.current() == OobePage.Complete,
                            buttonPop = if (enteringApp) appEnterProgress() else 0f,
                            onStart = onComplete,
                        )
                        if (!enteringApp) {
                            OobeBack {
                                if (hasInstaller) navigator.pop() else returnToWelcome()
                            }
                        }
                    }
                }
            }
        }

        val snapshot = welcomeSnapshot
        if (snapshot != null && welcomeProgress != null) {
            WelcomeButtonTransition(snapshot, welcomeButton, transitionOrigin, welcomeProgress)
        }
    }
}

@Composable
private fun OobeBack(onBack: () -> Unit) {
    Box(
        Modifier.systemBarsPadding().padding(start = 16.dp, top = 8.dp)
            .size(48.dp).clickable(onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = AppIcons.Back, contentDescription = stringResource(Res.string.back), tint = MiuixTheme.colorScheme.onSurface)
    }
}

@Composable
private fun OobeBackground(configuring: Float, onPositioned: (Offset) -> Unit, content: @Composable () -> Unit) {
    val backdrop = rememberLayerBackdrop()
    Box(
        Modifier.fillMaxSize()
            .clipToBounds()
            .onGloballyPositioned { onPositioned(it.positionInRoot()) }
            .pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent() }
            },
    ) {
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
private fun OobeInstallerPage(
    onBack: () -> Unit,
    active: Boolean,
    onContinue: () -> Unit,
) {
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

    CollapsibleMarketScaffold(
        title = stringResource(Res.string.oobe_install_permission_title),
        onBack = onBack,
        expandedContent = {
            Text(
                text = stringResource(Res.string.oobe_install_permission_title),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                style = MiuixTheme.textStyles.title1,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 2,
            )
        },
    ) { innerPadding, backdropModifier, scrollBehavior ->
        val listBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().then(backdropModifier)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().layerBackdrop(listBackdrop)
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 12.dp,
                        bottom = innerPadding.calculateBottomPadding() + 104.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (loaded) installerSettingsItems(settings, privileges, viewModel, viewModel::setMode)
                }
            }
            OobeGlassAction(
                text = stringResource(Res.string.oobe_continue),
                enabled = active,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 24.dp),
                backdrop = listBackdrop,
                onClick = onContinue,
            )
        }
    }
}

@Composable
private fun OobeCompletePage(enabled: Boolean, buttonPop: Float, onStart: (Rect) -> Unit) {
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
            enabled = enabled && buttonBounds.width > 0f && buttonBounds.height > 0f,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp)
                .onGloballyPositioned { buttonBounds = it.boundsInRoot() }
                .oobeButtonPop(buttonPop),
            onClick = { onStart(buttonBounds) },
        )
    }
}

private val CubicOut = Easing { t -> 1f - (1f - t) * (1f - t) * (1f - t) }

// HyperCeiler Provision f85cae5: provision_startup_layout.xml and AnimHelper.startPage*.
@Composable
private fun OobeWelcomePage(
    ready: Boolean,
    buttonLayer: GraphicsLayer,
    hideButton: Boolean,
    onContinue: (Rect) -> Unit,
) {
    var buttonBounds by remember { mutableStateOf(Rect.Zero) }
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
                            .onGloballyPositioned { buttonBounds = Rect(it.positionInRoot(), it.size.toSize()) }
                            .graphicsLayer {
                                scaleX = 0.9f + button.value * 0.1f
                                scaleY = scaleX
                                alpha = button.value
                            }
                            .drawWithContent {
                                if (!hideButton) {
                                    buttonLayer.record { this@drawWithContent.drawContent() }
                                    drawLayer(buttonLayer)
                                }
                            },
                        onClick = {
                            if (ready && button.value == 1f && buttonBounds.width > 0f && buttonBounds.height > 0f) {
                                onContinue(buttonBounds)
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
