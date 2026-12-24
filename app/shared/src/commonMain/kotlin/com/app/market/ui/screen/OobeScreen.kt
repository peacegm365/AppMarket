package com.app.market.ui.screen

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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.market.resources.Res
import com.app.market.resources.oobe_back
import com.app.market.resources.oobe_discover_description
import com.app.market.resources.oobe_discover_title
import com.app.market.resources.oobe_finish
import com.app.market.resources.oobe_manage_description
import com.app.market.resources.oobe_manage_title
import com.app.market.resources.oobe_next
import com.app.market.resources.oobe_page_count
import com.app.market.resources.oobe_skip
import com.app.market.resources.oobe_welcome_description
import com.app.market.resources.oobe_welcome_title
import com.app.market.ui.component.AppButton
import com.app.market.ui.component.AppIcons
import com.app.market.ui.component.AppTextButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val OobePageCount = 3

@Composable
fun OobeScreen(onComplete: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { OobePageCount })
    val coroutineScope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(Res.string.oobe_page_count, currentPage + 1, OobePageCount),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                AppTextButton(
                    text = stringResource(Res.string.oobe_skip),
                    onClick = onComplete,
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                pageSpacing = 24.dp,
                verticalAlignment = Alignment.CenterVertically,
            ) { page ->
                OobePage(page = page)
            }

            Row(
                modifier = Modifier.padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(OobePageCount) { index ->
                    Box(
                        modifier = Modifier
                            .width(if (index == currentPage) 20.dp else 8.dp)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == currentPage) MiuixTheme.colorScheme.primary
                                else MiuixTheme.colorScheme.onSurface.copy(alpha = 0.18f),
                            ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (currentPage > 0) {
                        AppTextButton(
                            text = stringResource(Res.string.oobe_back),
                            onClick = {
                                coroutineScope.launch { pagerState.animateScrollToPage(currentPage - 1) }
                            },
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                AppButton(
                    text = stringResource(
                        if (currentPage == OobePageCount - 1) Res.string.oobe_finish else Res.string.oobe_next,
                    ),
                    onClick = {
                        if (currentPage == OobePageCount - 1) {
                            onComplete()
                        } else {
                            coroutineScope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OobePage(page: Int) {
    val (title, description, icon) = when (page) {
        0 -> Triple(
            stringResource(Res.string.oobe_welcome_title),
            stringResource(Res.string.oobe_welcome_description),
            AppIcons.Favorites,
        )
        1 -> Triple(
            stringResource(Res.string.oobe_discover_title),
            stringResource(Res.string.oobe_discover_description),
            AppIcons.Search,
        )
        else -> Triple(
            stringResource(Res.string.oobe_manage_title),
            stringResource(Res.string.oobe_manage_description),
            AppIcons.Update,
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp),
            )
        }
        Spacer(Modifier.height(32.dp))
        Text(
            text = title,
            color = MiuixTheme.colorScheme.onBackground,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = description,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            lineHeight = 24.sp,
        )
    }
}
