package com.app.market.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.market.domain.model.installer.InstallerMode
import com.app.market.domain.repository.ThemePreferencesRepository
import com.app.market.domain.repository.UpdatePreferencesRepository
import com.app.market.platform.UiPlatform
import com.app.market.platform.isBlurSettingSupported
import com.app.market.ui.component.AppSwitchPreference
import com.app.market.domain.model.theme.BottomBarTab
import kotlinx.coroutines.Job
import com.app.market.domain.repository.InstallerPreferencesRepository
import com.app.market.platform.AppLauncherIcon
import com.app.market.resources.Res
import com.app.market.resources.app_name
import com.app.market.resources.general
import com.app.market.resources.theme
import com.app.market.resources.theme_amoled
import com.app.market.resources.theme_enable_blur
import com.app.market.resources.theme_navigation_badge
import com.app.market.resources.strip_name_subtitle
import com.app.market.resources.strip_name_subtitle_summary
import com.app.market.resources.show_system_apps
import com.app.market.resources.show_system_apps_summary
import com.app.market.resources.oobe_page_cache
import com.app.market.resources.installer_mode_default
import com.app.market.resources.installer_mode_default_summary
import com.app.market.resources.installer_mode_dhizuku
import com.app.market.resources.installer_mode_dhizuku_summary
import com.app.market.resources.installer_mode_root
import com.app.market.resources.installer_mode_root_summary
import com.app.market.resources.installer_mode_shizuku
import com.app.market.resources.installer_mode_shizuku_summary
import com.app.market.resources.installer_mode_system
import com.app.market.resources.installer_mode_system_summary
import com.app.market.resources.oobe_complete_title
import com.app.market.resources.oobe_continue
import com.app.market.resources.oobe_install_authorize
import com.app.market.resources.oobe_install_authorizing
import com.app.market.resources.oobe_install_permission_denied
import com.app.market.resources.oobe_install_permission_summary
import com.app.market.resources.oobe_install_permission_title
import com.app.market.resources.oobe_install_skip
import com.app.market.resources.oobe_start
import com.app.market.ui.component.LocalPageGlassBackdrop
import com.app.market.ui.component.OobeGlassGroup
import com.app.market.ui.component.OobeGlassAction
import com.app.market.ui.component.OobeGlassArrow
import com.app.market.ui.component.rememberOobeShader
import com.app.market.ui.theme.LocalAppDarkTheme
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.app.market.ui.component.AppIcons
import com.app.market.ui.component.AppRadioButtonPreference
import com.app.market.ui.component.AppTextButton
import com.app.market.ui.theme.LocalAppBackgroundImage
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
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
) {
    val platform = koinInject<UiPlatform>()
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val backdrop = rememberLayerBackdrop()
    // Keep the settings route underneath for manual replay, but never sample or tap through to it.
    Box(Modifier.fillMaxSize().clipToBounds().pointerInput(Unit) {
        awaitPointerEventScope { while (true) awaitPointerEvent() }
    }) {
        OobeColorFlow(
            showAdmission = stage == 0,
            setup = stage in 1..3,
            modifier = Modifier.fillMaxSize().layerBackdrop(backdrop).background(MiuixTheme.colorScheme.background),
        )
        CompositionLocalProvider(LocalPageGlassBackdrop provides backdrop) {
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    if (initialState == 0) {
                        (scaleIn(
                            animationSpec = tween(520, easing = FastOutSlowInEasing),
                            initialScale = 0.08f,
                            transformOrigin = TransformOrigin(0.5f, 0.88f),
                        ) + fadeIn(tween(320, delayMillis = 140))) togetherWith fadeOut(tween(140))
                    } else {
                        slideInHorizontally(tween(400, easing = FastOutSlowInEasing)) { it } togetherWith
                            slideOutHorizontally(tween(400, easing = FastOutSlowInEasing)) { -it }
                    }
                },
                modifier = Modifier.fillMaxSize(),
                label = "oobe-pages",
            ) { currentStage ->
                when (currentStage) {
                    0 -> OobeWelcomePage(
                        onContinue = { stage = if (platform.packageInstallationSupported) 1 else 2 },
                    )
                    1 -> OobeInstallPermissionPage(
                        onContinue = { stage = 2 },
                        onSkip = { stage = 2 },
                    )
                    2 -> OobeSettingsPage(stringResource(Res.string.theme), onContinue = { stage = 3 }) {
                        OobeThemeSettings()
                    }
                    3 -> OobeSettingsPage(stringResource(Res.string.general), onContinue = { stage = 4 }) {
                        OobeGeneralSettings()
                    }
                    else -> OobeCompletePage(onComplete = onComplete)
                }
            }
        }
    }
}

@Composable
private fun OobeColorFlow(
    showAdmission: Boolean,
    setup: Boolean,
    modifier: Modifier = Modifier,
) {
    val shader = rememberOobeShader()
    val dark = LocalAppDarkTheme.current
    val opacity by animateFloatAsState(
        targetValue = if (dark) { if (setup) 0.21f else 0.36f } else { if (setup) 0.62f else 1f },
        animationSpec = tween(480), label = "oobe-glow-opacity",
    )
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
    val admissionTime = remember { Animatable(if (showAdmission) 0f else 1.6f) }

    LaunchedEffect(Unit) {
        admissionTime.animateTo(
            targetValue = 1.6f,
            animationSpec = tween(durationMillis = 1_600, easing = LinearEasing),
        )
    }

    Canvas(modifier = modifier) {
        if (shader != null) {
            shader.invoke(this, if (showAdmission) max(time, admissionTime.value) else time.coerceAtLeast(1.6f), opacity)
            return@Canvas
        }
        drawOobeColorFlow(
            time = time,
            opacity = opacity,
            admissionTime = admissionTime.value,
            showAdmission = showAdmission,
        )
    }
}

private fun DrawScope.drawOobeColorFlow(
    time: Float,
    opacity: Float,
    admissionTime: Float,
    showAdmission: Boolean,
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

    if (showAdmission && revealProgress < 1f) {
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

@Composable
private fun OobeWelcomePage(
    onContinue: () -> Unit,
) {
    val logoScale = remember { Animatable(0.5f) }
    val logoAlpha = remember { Animatable(0f) }
    val buttonScale = remember { Animatable(0.9f) }
    val buttonAlpha = remember { Animatable(0f) }
    var buttonEnabled by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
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

    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp).graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                    alpha = logoAlpha.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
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
        OobeGlassArrow(
            onClick = { if (buttonEnabled) onContinue() },
            modifier = Modifier
                .size(70.dp)
                .graphicsLayer {
                    scaleX = buttonScale.value
                    scaleY = buttonScale.value
                    alpha = buttonAlpha.value
                },
        ) {
            Icon(
                imageVector = AppIcons.Basic.ArrowRight,
                contentDescription = stringResource(Res.string.oobe_continue),
                modifier = Modifier.size(29.dp, 20.dp),
            )
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun OobeInstallPermissionPage(
    onContinue: () -> Unit,
    onSkip: () -> Unit,
) {
    val preferences = koinInject<InstallerPreferencesRepository>()
    val platform = koinInject<UiPlatform>()
    var pendingSettings by rememberSaveable { mutableStateOf(false) }
    var request by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    var selectedMode by remember { mutableStateOf(InstallerMode.STANDARD) }
    var selectionLoaded by remember { mutableStateOf(false) }
    var authorizing by remember { mutableStateOf(false) }
    var authorizationFailed by remember { mutableStateOf(false) }

    fun authorize(mode: InstallerMode, returning: Boolean = false) {
        authorizing = true
        authorizationFailed = false
        request = scope.launch {
            try {
                if (preferences.requestInstallModeAuthorization(mode)) {
                    preferences.setMode(mode)
                    onContinue()
                } else if (mode == InstallerMode.STANDARD && !returning && platform.openUnknownSourcesSettings()) {
                    pendingSettings = true
                } else {
                    authorizationFailed = true
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                authorizationFailed = true
            } finally {
                authorizing = false
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (pendingSettings) {
            pendingSettings = false
            authorize(InstallerMode.STANDARD, returning = true)
        }
    }
    LaunchedEffect(preferences) {
        val storedMode = runCatching { preferences.mode() }.getOrDefault(InstallerMode.STANDARD)
        selectedMode = storedMode.takeUnless { it == InstallerMode.THIRD_PARTY } ?: InstallerMode.STANDARD
        selectionLoaded = true
    }

    OobeSettingsPage(
        title = stringResource(Res.string.oobe_install_permission_title),
        summary = stringResource(Res.string.oobe_install_permission_summary),
        action = stringResource(if (authorizing || pendingSettings) Res.string.oobe_install_authorizing else Res.string.oobe_install_authorize),
        enabled = selectionLoaded && !authorizing && !pendingSettings,
        onContinue = { if (!authorizing && !pendingSettings) authorize(selectedMode) },
        onSkip = {
            pendingSettings = false
            request?.cancel()
            onSkip()
        },
    ) {
        val modes = listOf(
            Triple(InstallerMode.STANDARD, Res.string.installer_mode_default, Res.string.installer_mode_default_summary),
            Triple(InstallerMode.ROOT, Res.string.installer_mode_root, Res.string.installer_mode_root_summary),
            Triple(InstallerMode.SHIZUKU, Res.string.installer_mode_shizuku, Res.string.installer_mode_shizuku_summary),
            Triple(InstallerMode.DHIZUKU, Res.string.installer_mode_dhizuku, Res.string.installer_mode_dhizuku_summary),
            Triple(InstallerMode.SYSTEM, Res.string.installer_mode_system, Res.string.installer_mode_system_summary),
        )
        modes.forEach { (mode, title, summary) ->
            OobeGlassGroup {
                AppRadioButtonPreference(
                    title = stringResource(title),
                    summary = stringResource(summary),
                    selected = selectedMode == mode,
                    onClick = {
                        if (selectionLoaded && !authorizing && !pendingSettings) {
                            selectedMode = mode
                            authorizationFailed = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        if (authorizationFailed) {
            Text(
                text = stringResource(Res.string.oobe_install_permission_denied),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun OobeSettingsPage(
    title: String,
    onContinue: () -> Unit,
    summary: String? = null,
    action: String = stringResource(Res.string.oobe_continue),
    enabled: Boolean = true,
    onSkip: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    text = title, modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 28.dp),
                    color = MiuixTheme.colorScheme.onBackground, fontSize = 32.sp,
                    lineHeight = 40.sp, fontWeight = FontWeight.SemiBold,
                )
                if (summary != null) {
                    Text(
                        text = summary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.76f),
                        fontSize = 15.sp, lineHeight = 22.sp,
                    )
                }
                Spacer(Modifier.height(24.dp))
                content()
                Spacer(Modifier.height(16.dp))
            }
            Spacer(Modifier.height(12.dp))
            OobeGlassAction(text = action, enabled = enabled, onClick = onContinue)
            if (onSkip != null) {
                AppTextButton(text = stringResource(Res.string.oobe_install_skip), onClick = onSkip)
            }
        }
    }
}

@Composable
private fun OobeThemeSettings() {
    val theme = koinInject<ThemePreferencesRepository>()
    val scope = rememberCoroutineScope()
    val mode by theme.colorMode.collectAsStateWithLifecycle()
    val amoled by theme.amoledDark.collectAsStateWithLifecycle()
    val blur by theme.enableBlur.collectAsStateWithLifecycle()
    val style by theme.liquidBottomBarStyle.collectAsStateWithLifecycle()
    val badges by theme.enableNavigationBadge.collectAsStateWithLifecycle()
    if (LocalAppBackgroundImage.current == null) {
        OobeGlassGroup {
            ColorModePreference(mode) { scope.launch { theme.setColorMode(it) } }
            AppSwitchPreference(
                title = stringResource(Res.string.theme_amoled), checked = amoled,
                onCheckedChange = { scope.launch { theme.setAmoledDark(it) } },
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    OobeGlassGroup {
        if (isBlurSettingSupported()) {
            AppSwitchPreference(
                title = stringResource(Res.string.theme_enable_blur), checked = blur,
                onCheckedChange = { scope.launch { theme.setEnableBlur(it) } },
            )
            BottomBarStylePreference(style) { scope.launch { theme.setLiquidBottomBarStyle(it) } }
        }
        AppSwitchPreference(
            title = stringResource(Res.string.theme_navigation_badge), checked = badges,
            onCheckedChange = { scope.launch { theme.setEnableNavigationBadge(it) } },
        )
    }
}

@Composable
private fun OobeGeneralSettings() {
    val theme = koinInject<ThemePreferencesRepository>()
    val updates = koinInject<UpdatePreferencesRepository>()
    val scope = rememberCoroutineScope()
    val home by updates.homePage.collectAsStateWithLifecycle()
    val hidden by theme.hiddenTabs.collectAsStateWithLifecycle()
    val actions by theme.topRightFunctions.collectAsStateWithLifecycle()
    val unavailable = hidden.toMutableSet().apply {
        if ("search" in actions.values) add(BottomBarTab.SEARCH.key)
        if ("download" in actions.values) add(BottomBarTab.DOWNLOADS.key)
    }
    val strip by updates.stripAppNameSubtitle.collectAsStateWithLifecycle()
    val cache by updates.pageCacheEnabled.collectAsStateWithLifecycle()
    val system by updates.showSystemUpdates.collectAsStateWithLifecycle()
    OobeGlassGroup {
        HomePagePreference(home, unavailable) { scope.launch { updates.setHomePage(it) } }
        AppSwitchPreference(
            title = stringResource(Res.string.strip_name_subtitle),
            summary = stringResource(Res.string.strip_name_subtitle_summary),
            checked = strip, onCheckedChange = { scope.launch { updates.setStripAppNameSubtitle(it) } },
        )
    }
    Spacer(Modifier.height(12.dp))
    OobeGlassGroup {
        AppSwitchPreference(
            title = stringResource(Res.string.oobe_page_cache), checked = cache,
            onCheckedChange = { scope.launch { updates.setPageCacheEnabled(it) } },
        )
        AppSwitchPreference(
            title = stringResource(Res.string.show_system_apps),
            summary = stringResource(Res.string.show_system_apps_summary),
            checked = system, onCheckedChange = { scope.launch { updates.setShowSystemUpdates(it) } },
        )
    }
}

@Composable
private fun OobeCompletePage(onComplete: () -> Unit) {
    val contentAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { contentAlpha.animateTo(1f, tween(480, delayMillis = 120)) }
    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp).graphicsLayer { alpha = contentAlpha.value },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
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
        OobeGlassAction(text = stringResource(Res.string.oobe_start), onClick = onComplete)
    }
}
