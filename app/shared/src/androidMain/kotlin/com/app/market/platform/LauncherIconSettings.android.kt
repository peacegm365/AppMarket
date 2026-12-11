package com.app.market.platform

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.market.platform.AndroidLauncherIdentity.Choice
import com.app.market.resources.Res
import com.app.market.resources.cancel
import com.app.market.resources.confirm
import com.app.market.resources.launcher_icon_apply_failed
import com.app.market.resources.launcher_icon_badge
import com.app.market.resources.launcher_icon_original
import com.app.market.resources.launcher_icon_title
import com.app.market.ui.component.AppSwitch
import com.app.market.ui.component.CardSegmentContainer
import com.app.market.ui.component.DialogActions
import com.app.market.ui.component.HistorySheetDialog
import com.app.market.ui.util.appSourceLabel
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
private fun launcherChoiceLabel(choice: Choice, original: String): String {
    if (choice.appStore) return "App Store"
    val source = choice.source ?: return original
    return appSourceLabel(source)
}

@Composable
actual fun LauncherIconSettings() {
    val context = LocalContext.current
    if (!AndroidLauncherIdentity.isEnabled(context)) return
    val active by AndroidLauncherIdentity.current.collectAsState()
    val available = remember(context) { AndroidLauncherIdentity.availableChoices(context) }
    val marketRibbon = remember(context) { AndroidLauncherIdentity.marketRibbonPainter(context) }
    val choices = remember(available) { available.filterNot { it.badged } }
    val prefs = remember(context) { context.getSharedPreferences("launcher_icon_display", 0) }
    var expanded by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(Choice.ORIGINAL) }
    var showBadge by remember { mutableStateOf(false) }
    val title = stringResource(Res.string.launcher_icon_title)
    val original = stringResource(Res.string.launcher_icon_original)
    val failure = stringResource(Res.string.launcher_icon_apply_failed)
    fun variant(choice: Choice): Choice = choice.withBadge(showBadge).takeIf { it in available } ?: choice

    CardSegmentContainer(isFirst = true, isLast = true, horizontalPadding = 0.dp) {
        ArrowPreference(
            title = title,
            summary = launcherChoiceLabel(active ?: Choice.ORIGINAL, original),
            onClick = {
                val current = active ?: Choice.ORIGINAL
                draft = current.base
                showBadge = if (current.isOriginal) prefs.getBoolean("badge", false) else current.badged
                expanded = true
            },
        )
    }
    HistorySheetDialog(show = expanded, title = title, onDismiss = { expanded = false }) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(76.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(choices, key = { it.key }) { item ->
                    val painter = remember(context, item) { AndroidLauncherIdentity.painter(context, item) }
                    val showMarketRibbon = showBadge && !item.isOriginal && item.withBadge(true) in available
                    val current = draft == item
                    val shape = RoundedCornerShape(14.dp)
                    val primary = MiuixTheme.colorScheme.primary
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp).clip(shape)
                            .then(
                                if (current) {
                                    Modifier.background(primary.copy(alpha = .10f))
                                        .border(1.dp, primary.copy(alpha = .55f), shape)
                                } else Modifier,
                            )
                            .selectable(current, role = Role.RadioButton) { draft = item }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                            if (painter != null) Image(painter, null, Modifier.size(42.dp))
                            if (showMarketRibbon && marketRibbon != null) Image(marketRibbon, null, Modifier.size(42.dp))
                        }
                        Text(
                            launcherChoiceLabel(item, original),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(Res.string.launcher_icon_badge), style = MiuixTheme.textStyles.footnote1)
                AppSwitch(checked = showBadge, onCheckedChange = { showBadge = it })
            }
            DialogActions(
                secondaryText = stringResource(Res.string.cancel),
                onSecondary = { expanded = false },
                primaryText = stringResource(Res.string.confirm),
                onPrimary = {
                    if (AndroidLauncherIdentity.switchTo(context, variant(draft))) {
                        prefs.edit().putBoolean("badge", showBadge).apply()
                        expanded = false
                    } else Toast.makeText(context, failure, Toast.LENGTH_SHORT).show()
                },
            )
        }
    }
}
