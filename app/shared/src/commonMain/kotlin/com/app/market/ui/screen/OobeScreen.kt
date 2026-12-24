package com.app.market.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun OobeScreen(onComplete: () -> Unit) {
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
            if (currentStage == 0) {
                OobeWelcomePage(onContinue = { stage = 1 })
            } else {
                OobeCompletePage(onComplete = onComplete)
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
                text = stringResource(Res.string.app_name),
                color = MiuixTheme.colorScheme.onBackground,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(4f))
        AppButton(
            onClick = onContinue,
            modifier = Modifier.size(70.dp),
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1.8f))
        Box(Modifier.weight(4f).fillMaxWidth()) {
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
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
                onClick = onComplete,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 336.dp)
                    .padding(bottom = 44.dp),
                minHeight = 50.dp,
                cornerRadius = 25.dp,
            )
        }
        Spacer(Modifier.weight(0.2f))
    }
}
