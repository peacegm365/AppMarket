package com.app.market.ui.component

import android.content.Context
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import com.app.market.app.shared.R

@Composable
internal actual fun rememberOobeShader(): (DrawScope.(Float, Float) -> Unit)? {
    if (Build.VERSION.SDK_INT < 33) return null
    val context = LocalContext.current
    val shader = remember(context) { runCatching { createReferenceShader(context) }.getOrNull() } ?: return null
    val brush = remember(shader) { ShaderBrush(shader) }
    return { time, opacity ->
        shader.setFloatUniform("uTime", time)
        shader.setFloatUniform("uResolution", size.width, size.height)
        drawRect(brush, alpha = opacity)
    }
}

// HyperCeiler Provision GlowPainter defaults, using its original glow.glsl resource.
// Copyright (C) 2023-2026 HyperCeiler Contributions. SPDX-License-Identifier: AGPL-3.0-only
// https://github.com/ReChronoRain/HyperCeiler/tree/main/library/provision/src/main
private fun createReferenceShader(context: Context): RuntimeShader {
    val source = context.resources.openRawResource(R.raw.glow).bufferedReader().use { it.readText() }
    return RuntimeShader(source).apply {
        setFloatUniform("uScale2", 0.82f)
        setFloatUniform("uSpeed2", 0.49f)
        setFloatUniform("uColorInMin", 0.3f)
        setFloatUniform("uColorInMax", 1f)
        setFloatUniform("uColorOutMin", 0.3f)
        setFloatUniform("uColorOutMax", 0.86f)
        setFloatUniform("uColorMidPoint", 0.47f)
        setFloatUniform("uUseOklab", 1f)
        setFloatUniform("uColorBlack", 0.961f, 0.157f, 0.157f)
        setFloatUniform("uColorMid", 0.604f, 0.659f, 0.961f)
        setFloatUniform("uColorWhite", 0.302f, 0.29f, 0.843f)
        setFloatUniform("uScale", 1.3f)
        setFloatUniform("uSpeed", 0.4f)
        setFloatUniform("uBrightnessInMin", 0.25f)
        setFloatUniform("uBrightnessInMax", 1f)
        setFloatUniform("uBrightnessOutMin", 0.25f)
        setFloatUniform("uBrightnessOutMax", 1f)
        setFloatUniform("uShowCircle", 1f)
        setFloatUniform("uCircleThickness", 0.4f)
        setFloatUniform("uCircleFinalRadius", 1f)
        setFloatUniform("uCircleYOffset", 0.1f)
        setFloatUniform("uCircleSpeed", 0.9f)
        setFloatUniform("uCircleColorFreq", 1f)
        setFloatUniform("uCircleColorSpeed", 0f)
        setFloatUniform("uCircleEasing", 1.4f)
        setFloatUniform("uCircleAnimationOffset", 0f)
        setFloatUniform("uMaskDelay", 0.3f)
        setFloatUniform("uMaskThickness", 0.3f)
        setFloatUniform("uCircleScreenBlend", 1f)
        setFloatUniform("uCircleAddBlend", 0.04f)
        setFloatUniform("uCircleColorOffset", 0.25f)
        setFloatUniform("uCircleUVDistort", 0f)
        setFloatUniform("uColorToDistortWidthRatio", 0.6f)
        setFloatUniform("uDistortStartTime", 0.2f)
        setFloatUniform("uDistortEndTime", 0.3f)
        setFloatUniform("uDistortStart", 0f)
        setFloatUniform("uDistortEnd", 1f)
        setFloatUniform("uStripeFrequency", 0f)
        setFloatUniform("uStripeStrengthX", 0f)
        setFloatUniform("uStripeStrengthY", 0f)
        setFloatUniform("uStripeUVDistort", 0f)
    }
}
