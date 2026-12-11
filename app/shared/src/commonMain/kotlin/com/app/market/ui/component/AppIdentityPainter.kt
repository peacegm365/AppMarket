package com.app.market.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.painter.Painter
import com.app.market.resources.Res
import com.app.market.resources.ic_launcher
import org.jetbrains.compose.resources.painterResource

/** Platform selection when available; desktop and ordinary builds keep the default image. */
val LocalAppIdentityPainter = staticCompositionLocalOf<Painter?> { null }

@Composable
fun appIdentityPainter(): Painter =
    LocalAppIdentityPainter.current ?: painterResource(Res.drawable.ic_launcher)
