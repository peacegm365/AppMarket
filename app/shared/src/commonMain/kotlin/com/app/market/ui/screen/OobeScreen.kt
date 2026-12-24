package com.app.market.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.platform.AppLauncherIcon
import com.app.market.resources.Res
import com.app.market.resources.app_name
import com.app.market.resources.oobe_back
import com.app.market.resources.oobe_complete_description
import com.app.market.resources.oobe_complete_title
import com.app.market.resources.oobe_continue
import com.app.market.resources.oobe_feature_detail_summary
import com.app.market.resources.oobe_feature_detail_title
import com.app.market.resources.oobe_feature_discover_summary
import com.app.market.resources.oobe_feature_discover_title
import com.app.market.resources.oobe_feature_manage_summary
import com.app.market.resources.oobe_feature_manage_title
import com.app.market.resources.oobe_features_summary
import com.app.market.resources.oobe_features_title
import com.app.market.resources.oobe_next
import com.app.market.resources.oobe_reopen
import com.app.market.resources.oobe_reopen_summary
import com.app.market.resources.oobe_start
import com.app.market.resources.oobe_welcome_description
import com.app.market.ui.component.AppButton
import com.app.market.ui.component.AppIcons
import com.app.market.ui.component.AppTextButton
import com.app.market.ui.component.BackgroundAwareCard
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun OobeScreen(onComplete: () -> Unit) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val background = MiuixTheme.colorScheme.background
    val glow = MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(glow, background), radius = 1100f)),
    ) {
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally(
                    animationSpec = tween(320),
                    initialOffsetX = { width -> if (forward) width / 8 else -width / 8 },
                ) + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(
                        animationSpec = tween(220),
                        targetOffsetX = { width -> if (forward) -width / 8 else width / 8 },
                    ) + fadeOut(tween(160)))
            },
            label = "oobe-stage",
        ) { currentStage ->
            when (currentStage) {
                0 -> OobeWelcomePage(onContinue = { stage = 1 })
                1 -> OobeFeaturesPage(
                    onBack = { stage = 0 },
                    onContinue = { stage = 2 },
                )
                else -> OobeCompletePage(onComplete = onComplete)
            }
        }
    }
}

@Composable
private fun OobeWelcomePage(onContinue: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(3f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppLauncherIcon(
                contentDescription = stringResource(Res.string.app_name),
                modifier = Modifier.size(90.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = "AppMarket",
                color = MiuixTheme.colorScheme.onBackground,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(Res.string.oobe_welcome_description),
                modifier = Modifier.padding(horizontal = 32.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                lineHeight = 24.sp,
            )
        }
        Spacer(Modifier.weight(4f))
        AppButton(
            onClick = onContinue,
            modifier = Modifier.size(58.dp),
            cornerRadius = 100.dp,
            minWidth = 58.dp,
            minHeight = 58.dp,
            insideMargin = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
            Icon(
                imageVector = AppIcons.Basic.ArrowRight,
                contentDescription = stringResource(Res.string.oobe_continue),
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.weight(2f))
    }
}

@Composable
private fun OobeFeaturesPage(
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        AppTextButton(
            text = stringResource(Res.string.oobe_back),
            onClick = onBack,
        )
        Spacer(Modifier.height(28.dp))
        Text(
            text = stringResource(Res.string.oobe_features_title),
            color = MiuixTheme.colorScheme.onBackground,
            fontSize = 27.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(Res.string.oobe_features_summary),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 15.sp,
            lineHeight = 22.sp,
        )
        Spacer(Modifier.height(28.dp))
        OobeFeatureRow(
            icon = AppIcons.Search,
            title = stringResource(Res.string.oobe_feature_discover_title),
            summary = stringResource(Res.string.oobe_feature_discover_summary),
        )
        Spacer(Modifier.height(12.dp))
        OobeFeatureRow(
            icon = AppIcons.Favorites,
            title = stringResource(Res.string.oobe_feature_detail_title),
            summary = stringResource(Res.string.oobe_feature_detail_summary),
        )
        Spacer(Modifier.height(12.dp))
        OobeFeatureRow(
            icon = AppIcons.Update,
            title = stringResource(Res.string.oobe_feature_manage_title),
            summary = stringResource(Res.string.oobe_feature_manage_summary),
        )
        Spacer(Modifier.weight(1f))
        AppButton(
            text = stringResource(Res.string.oobe_next),
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 54.dp,
            cornerRadius = 27.dp,
        )
    }
}

@Composable
private fun OobeFeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    summary: String,
) {
    BackgroundAwareCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = androidx.compose.foundation.layout.PaddingValues(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    color = MiuixTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                )
                Text(
                    text = summary,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}

@Composable
private fun OobeCompletePage(onComplete: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1.8f))
        AppLauncherIcon(
            contentDescription = stringResource(Res.string.app_name),
            modifier = Modifier.size(90.dp),
        )
        Spacer(Modifier.height(28.dp))
        Text(
            text = stringResource(Res.string.oobe_complete_title),
            color = MiuixTheme.colorScheme.onBackground,
            fontSize = 25.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(Res.string.oobe_complete_description),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(4f))
        AppButton(
            text = stringResource(Res.string.oobe_start),
            onClick = onComplete,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 50.dp,
            cornerRadius = 25.dp,
        )
        Spacer(Modifier.height(44.dp))
        Spacer(Modifier.weight(0.2f))
    }
}
