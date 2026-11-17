package com.app.market

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.app.market.domain.model.market.AppSource
import com.app.market.domain.model.market.MarketLink
import com.app.market.domain.model.market.MarketLinkParser
import com.app.market.domain.model.theme.ThemeColorMode
import com.app.market.domain.repository.ThemePreferencesRepository
import com.app.market.domain.repository.UpdatePreferencesRepository
import com.app.market.platform.AndroidPermissionCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class MainActivity : ComponentActivity(), KoinComponent {

    private val externalDetailRequest = MutableStateFlow<ExternalDetailRequest?>(null)
    private val externalSearchKeyword = MutableStateFlow<String?>(null)
    private val externalDownloadsRequest = MutableStateFlow(false)
    private val permissions: AndroidPermissionCoordinator by inject()
    private val updatePreferences: UpdatePreferencesRepository by inject()
    private val themePreferences: ThemePreferencesRepository by inject()
    private var contentReady = false

    private val installedAppsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissions.dispatchInstalledAppsResult(granted)
        }
    private val postNotificationsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            permissions.dispatchNotificationsResult()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { !contentReady }
        consumeExternalIntent(intent)
        permissions.registerInstalledApps(installedAppsPermissionLauncher)
        permissions.registerNotifications(postNotificationsPermissionLauncher)
        setContent {
            val colorMode by themePreferences.colorMode.collectAsState()
            val darkMode = when (colorMode) {
                ThemeColorMode.LIGHT -> false
                ThemeColorMode.DARK -> true
                ThemeColorMode.SYSTEM -> isSystemInDarkTheme()
            }
            DisposableEffect(darkMode) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkMode },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkMode },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                onDispose {}
            }

            val detailRequest by externalDetailRequest.collectAsState()
            val searchKeyword by externalSearchKeyword.collectAsState()
            val downloadsRequest by externalDownloadsRequest.collectAsState()
            val preferencesReady by updatePreferences.initialized.collectAsState()
            val themePreferencesReady by themePreferences.initialized.collectAsState()
            val ready = preferencesReady && themePreferencesReady
            // 自绘首屏：系统 splash 只给底色，图标在这里画（避免各家 ROM 把 adaptive icon 拉成方块）
            var showSplash by remember { mutableStateOf(true) }
            LaunchedEffect(ready) {
                if (ready) {
                    delay(220)
                    showSplash = false
                }
            }
            Box(Modifier.fillMaxSize()) {
            if (ready) {
                App(
                    externalDetailLink = detailRequest?.link,
                    externalDetailQuery = detailRequest?.encodedQuery,
                    onExternalDetailConsumed = { consumed ->
                        if (externalDetailRequest.value?.link == consumed) {
                            externalDetailRequest.value = null
                        }
                    },
                    externalSearchKeyword = searchKeyword,
                    onExternalSearchConsumed = { consumed ->
                        if (externalSearchKeyword.value == consumed) {
                            externalSearchKeyword.value = null
                        }
                    },
                    externalOpenDownloads = downloadsRequest,
                    onExternalDownloadsConsumed = { externalDownloadsRequest.value = false },
                )
                SideEffect { contentReady = true }
            }
            AnimatedVisibility(
                visible = showSplash,
                exit = fadeOut(animationSpec = tween(260)),
            ) {
                SplashFirstFrame(dark = darkMode)
            }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeExternalIntent(intent)
    }

    private fun consumeExternalIntent(intent: Intent?) {
        if (intent.isDownloadsRequest()) {
            externalDownloadsRequest.value = true
            return
        }
        val keyword = intent.searchKeyword()
        if (keyword != null) {
            externalSearchKeyword.value = keyword
            return
        }
        externalDetailRequest.value = intent.detailRequest()
    }

    // 全局搜索的「去应用商店搜索」：market://search?q=xxx；命中但无关键词时返回空串，仅切到搜索页
    private fun Intent?.searchKeyword(): String? {
        if (this?.action != Intent.ACTION_VIEW) return null
        val uri = data ?: return null
        if (uri.scheme.orEmpty().lowercase() !in setOf("market", "mimarket")) return null
        if (uri.host.orEmpty().lowercase() !in setOf("search", "searchresult")) return null
        val keys = listOf("q", "keyword", "query", "key", "kw")
        return keys.firstNotNullOfOrNull { uri.getQueryParameter(it)?.asKeyword() }
            ?: keys.firstNotNullOfOrNull { getStringExtra(it)?.asKeyword() }
            ?: getStringExtra(Intent.EXTRA_TEXT)?.asKeyword()
            ?: ""
    }

    private fun String.asKeyword(): String? = trim().take(100).takeIf(String::isNotEmpty)

    // 多任务下载通知的落点：market://downloads 打开「下载中的应用」页
    private fun Intent?.isDownloadsRequest(): Boolean {
        if (this?.action != Intent.ACTION_VIEW) return false
        val uri = data ?: return false
        return uri.scheme.orEmpty().lowercase() in setOf("market", "mimarket") &&
                uri.host.orEmpty().lowercase() == "downloads"
    }

    override fun onResume() {
        super.onResume()
        permissions.checkInstalledAppsOnResume()
    }

    override fun onDestroy() {
        permissions.unregisterInstalledApps(installedAppsPermissionLauncher)
        permissions.unregisterNotifications(postNotificationsPermissionLauncher)
        super.onDestroy()
    }

    private fun Intent?.detailRequest(): ExternalDetailRequest? {
        if (this?.action != Intent.ACTION_VIEW) return null
        val uri = data
        val link = uri?.toString()?.let(MarketLinkParser::parse)
            ?: stringExtraPackageName()?.let { MarketLink(it, source = null) }
            ?: return null
        // 小米详情沿用原链接的查询参数（含 ref 等来源统计），其余来源只按包名 / 站内 id 加载
        val encodedQuery = uri?.encodedQuery
            ?.takeIf { it.isNotBlank() && (link.source == null || link.source == AppSource.XIAOMI) }
        return ExternalDetailRequest(link, encodedQuery)
    }

    private fun Intent.stringExtraPackageName(): String? =
        listOf("id", "packageName", "pName", "pkg", "package", "android.intent.extra.PACKAGE_NAME")
            .firstNotNullOfOrNull { key -> getStringExtra(key)?.asPackageName() }

    private fun String.asPackageName(): String? =
        trim().takeIf { value ->
            value.length in 3..255 &&
                    value.any { it == '.' } &&
                    value.all { it.isLetterOrDigit() || it == '_' || it == '.' }
        }
}

@androidx.compose.runtime.Composable
private fun SplashFirstFrame(dark: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (dark) ComposeColor(0xFF101014) else ComposeColor(0xFFF7F7F9)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(ComposeColor(0xFFFDBE7E), ComposeColor(0xFFF0761F)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                )
            }
            BasicText(
                text = "AppMarket",
                style = TextStyle(
                    color = if (dark) ComposeColor(0xFFE8E8EC) else ComposeColor(0xFF1B1B1F),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

private data class ExternalDetailRequest(
    val link: MarketLink,
    val encodedQuery: String?,
)
