package com.app.market.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyles
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal expect fun rememberOobeShader(): (DrawScope.(Float, Float) -> Unit)?

@Composable
internal fun OobeGlassGroup(content: @Composable ColumnScope.() -> Unit) {
    val shape = GlassShape(26.dp)
    GlassCard(
        modifier = Modifier.fillMaxWidth().glassPanel(
            backdrop = LocalPageGlassBackdrop.current,
            shape = shape,
            style = GlassStyles.BionicMediumRegular,
            stroke = GlassTabRowDefaults.stroke(),
            shadow = null,
            fallback = Modifier.clip(shape).background(MiuixTheme.colorScheme.surface.copy(alpha = 0.65f)),
        ),
        cornerRadius = 26.dp,
        content = content,
    )
}

@Composable
internal fun OobeGlassArrow(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    GlassIconButton(
        modifier = modifier,
        onClick = onClick,
        size = 70.dp,
        backdrop = LocalPageGlassBackdrop.current,
        style = GlassStyles.BionicMediumRegular,
        content = content,
    )
}

@Composable
internal fun OobeGlassAction(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    GlassDialogButton(
        modifier = modifier.widthIn(max = 360.dp).fillMaxWidth().glassPanel(
            backdrop = LocalPageGlassBackdrop.current,
            shape = GlassShape(28.dp),
            style = GlassStyles.BionicMediumRegular,
            stroke = GlassTabRowDefaults.stroke(),
        ),
        enabled = enabled,
        onClick = onClick,
        role = GlassDialogButtonRole.Normal,
        cornerRadius = 28.dp,
        minHeight = 56.dp,
    ) {
        Text(text = text, style = MiuixTheme.textStyles.button, color = LocalContentColor.current)
    }
}
