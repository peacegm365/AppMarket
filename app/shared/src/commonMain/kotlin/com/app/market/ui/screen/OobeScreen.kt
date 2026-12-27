package com.app.market.ui.screen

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.market.platform.AppLauncherIcon
import com.app.market.platform.OobeWelcomeMotion
import com.app.market.platform.OobeWelcomeMotionHost
import com.app.market.platform.UiPlatform
import com.app.market.platform.rememberOobeStageLauncher
import com.app.market.platform.supportsOobeNativeStageActivities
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
import com.app.market.ui.component.OobeGlassAction
import com.app.market.ui.component.OobeGlassArrow
import com.app.market.ui.component.rememberOobeShader
import com.app.market.ui.navigation.MarketNavDisplay
import com.app.market.ui.navigation.Navigator
import com.app.market.ui.theme.LocalAppBackgroundImage
import com.app.market.ui.theme.LocalAppDarkTheme
import com.app.market.viewmodel.InstallerSettingsViewModel
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import kotlin.math.abs
import com.app.market.i18n.appStringResource as stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Serializable
private sealed interface OobePage : NavKey {
    @Serializable
    data object Welcome : OobePage

    @Serializable
    data object Installer : OobePage

    @Serializable
    data object Complete : OobePage
}

internal const val OobeExpandMillis = 520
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
    var nativeStageActive by remember { mutableStateOf(false) }
    var welcomeButtonVisible by remember { mutableStateOf(true) }
    val stageLauncher = rememberOobeStageLauncher(
        onComplete = onComplete,
        onCancelled = {
            nativeStageActive = false
            welcomeButtonVisible = true
        },
    )
    val backStack = rememberNavBackStack<OobePage>(OobePage.Welcome)
    val navigator = remember(backStack) { Navigator(backStack) }

    fun openNativeStage(bounds: Rect) {
        if (enteringApp || nativeStageActive) return
        nativeStageActive = true
        stageLauncher.launch(
            hasInstaller = hasInstaller,
            bounds = bounds,
            onExitStarted = { welcomeButtonVisible = false },
            onExitFinished = {},
        )
    }

    if (supportsOobeNativeStageActivities) {
        OobeBackground(configuring = 0f) {
            OobeWelcomePage(
                ready = !enteringApp && !nativeStageActive,
                hideButton = !welcomeButtonVisible,
                onContinue = ::openNativeStage,
            )
        }
    } else {
        MarketNavDisplay(navigator) { swipeBackDirection ->
            entry<OobePage.Welcome>() {
                OobeWelcomePage(
                    ready = !enteringApp && navigator.current() == OobePage.Welcome,
                    hideButton = false,
                ) { navigator.push(if (hasInstaller) OobePage.Installer else OobePage.Complete) }
            }
            entry<OobePage.Installer>(swipeDismiss = swipeBackDirection) {
                OobeInstallerPage(
                    onBack = { navigator.pop() },
                    active = !enteringApp && navigator.current() == OobePage.Installer,
                    onContinue = { navigator.push(OobePage.Complete) },
                )
            }
            entry<OobePage.Complete>(swipeDismiss = swipeBackDirection) {
                OobeCompletePage(
                    enabled = !enteringApp && navigator.current() == OobePage.Complete,
                    buttonPop = if (enteringApp) appEnterProgress() else 0f,
                    onStart = onComplete,
                )
                if (hasInstaller && !enteringApp) OobeBack { navigator.pop() }
            }
        }
    }
}

@Composable
fun OobeStandaloneStage(
    installer: Boolean,
    showBack: Boolean,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onStart: (Rect) -> Unit,
) {
    OobeBackground(configuring = if (installer) 1f else 0f) {
        if (installer) {
            OobeInstallerPage(onBack = onBack, active = true, onContinue = onContinue)
        } else {
            OobeCompletePage(enabled = true, buttonPop = 0f, onStart = onStart)
            if (showBack) OobeBack(onBack)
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
private fun OobeBackground(configuring: Float, content: @Composable () -> Unit) {
    val backdrop = rememberLayerBackdrop()
    Box(
        Modifier.fillMaxSize()
            .clipToBounds()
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

@Composable
private fun OobeWelcomePage(
    ready: Boolean,
    hideButton: Boolean,
    onContinue: (Rect) -> Unit,
) {
    var buttonBounds by remember { mutableStateOf(Rect.Zero) }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(30f))
        OobeWelcomeMotionHost(OobeWelcomeMotion.Brand, Modifier.size(90.dp)) {
            AppLauncherIcon(stringResource(Res.string.app_name), Modifier.fillMaxSize())
        }
        Box(Modifier.weight(40f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            OobeWelcomeMotionHost(
                OobeWelcomeMotion.Brand,
                Modifier.padding(top = 20.dp).wrapContentSize(),
            ) { OobeTitle() }
            OobeWelcomeMotionHost(
                OobeWelcomeMotion.Continue,
                Modifier.align(Alignment.BottomCenter).padding(4.5.dp).wrapContentSize()
                    .graphicsLayer { alpha = if (hideButton) 0f else 1f },
            ) {
                OobeGlassArrow(
                    modifier = Modifier.size(70.dp)
                        .onGloballyPositioned { buttonBounds = it.boundsInWindow() },
                    onClick = {
                        if (ready && buttonBounds.width > 0f && buttonBounds.height > 0f) {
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
        }
        Spacer(Modifier.weight(20f))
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

    Canvas(modifier = modifier) {
        if (shader != null) {
            shader.invoke(this, time, opacity)
        } else {
            drawRect(MiuixTheme.colorScheme.background)
        }
    }
}
