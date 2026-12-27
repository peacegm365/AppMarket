package com.app.market.platform

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityOptionsCompat
import com.app.market.app.shared.R
import com.app.market.provision.OobeStageActivity
import fan.transition.ActivityOptionsHelper
import fan.animation.Folme
import fan.animation.FolmeEase
import fan.animation.base.AnimConfig
import fan.animation.controller.AnimState
import fan.animation.property.ViewProperty

actual val supportsOobeNativeStageActivities: Boolean = true

@Composable
actual fun OobeWelcomeMotionHost(
    motion: OobeWelcomeMotion,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val compositionContext = rememberCompositionContext()
    val latestContent = rememberUpdatedState(content)
    AndroidView(
        modifier = modifier,
        factory = { context ->
            OobeMotionComposeView(context, motion, compositionContext).apply {
                setContent { latestContent.value() }
            }
        },
    )
}

private object OobeMotionTarget {
    var continueButton: View? = null
}

private class OobeMotionComposeView(
    context: Context,
    private val motion: OobeWelcomeMotion,
    compositionContext: androidx.compose.runtime.CompositionContext,
) : ComposeView(context) {
    private var started = false

    init {
        setParentCompositionContext(compositionContext)
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        alpha = 0f
        scaleX = if (motion == OobeWelcomeMotion.Brand) 0.5f else 0.9f
        scaleY = scaleX
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (motion == OobeWelcomeMotion.Continue) OobeMotionTarget.continueButton = this
        if (hasWindowFocus()) startMotion()
    }

    override fun onDetachedFromWindow() {
        if (OobeMotionTarget.continueButton === this) OobeMotionTarget.continueButton = null
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) startMotion()
    }

    private fun startMotion() {
        if (started) return
        started = true
        when (motion) {
            OobeWelcomeMotion.Brand -> startPageLogoAnim(this)
            OobeWelcomeMotion.Continue -> startPageBtnAnim(this)
        }
    }
}

private fun startPageLogoAnim(view: View) {
    val start = AnimState("start")
        .add(ViewProperty.SCALE_X, 0.5)
        .add(ViewProperty.SCALE_Y, 0.5)
    val middle = AnimState("middle")
        .add(ViewProperty.SCALE_X, 0.95)
        .add(ViewProperty.SCALE_Y, 0.95)
    val end = AnimState("end")
        .add(ViewProperty.SCALE_X, 1.0)
        .add(ViewProperty.SCALE_Y, 1.0)
    Folme.use(view).state()
        .setTo(start)
        .to(middle, AnimConfig().setEase(FolmeEase.sinOut(440L)))
        .then(end, AnimConfig().setEase(FolmeEase.cubicOut(700L)))

    val fade = AnimConfig().setDelay(60L)
    Folme.use(view).state()
        .setTo(ViewProperty.ALPHA, 0f)
        .to(ViewProperty.ALPHA, 1f, fade)
}

private fun startPageBtnAnim(view: View) {
    val start = AnimState("start")
        .add(ViewProperty.ALPHA, 0.0)
        .add(ViewProperty.SCALE_X, 0.9)
        .add(ViewProperty.SCALE_Y, 0.9)
    val end = AnimState("end")
        .add(ViewProperty.ALPHA, 1.0)
        .add(ViewProperty.SCALE_X, 1.0)
        .add(ViewProperty.SCALE_Y, 1.0)
    val config = AnimConfig()
        .setEase(FolmeEase.cubicOut(450L))
        .setDelay(1340L)
    Folme.use(view).state().setTo(start).to(end, config)
}

@Composable
actual fun rememberOobeStageLauncher(
    onComplete: (Rect) -> Unit,
    onCancelled: () -> Unit,
): OobeStageLauncher {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val blurEnabled = rememberBlurEnabled().value
    val latestOnComplete = rememberUpdatedState(onComplete)
    val latestOnCancelled = rememberUpdatedState(onCancelled)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            latestOnComplete.value(
                Rect(
                    data.getFloatExtra(OobeStageActivity.EXTRA_LEFT, 0f),
                    data.getFloatExtra(OobeStageActivity.EXTRA_TOP, 0f),
                    data.getFloatExtra(OobeStageActivity.EXTRA_RIGHT, 0f),
                    data.getFloatExtra(OobeStageActivity.EXTRA_BOTTOM, 0f),
                ),
            )
        } else {
            latestOnCancelled.value()
        }
    }
    val foregroundColor = context.getColor(
        if (blurEnabled) R.color.anim_foreground_color_blur_enable else R.color.anim_foreground_color,
    )
    return remember(activity, view, launcher, foregroundColor) {
        OobeStageLauncher { hasInstaller, bounds, onExitStarted, onExitFinished ->
            val source = activity ?: return@OobeStageLauncher
            val targetStage = if (hasInstaller) OobeStageActivity.INSTALLER else OobeStageActivity.COMPLETE
            val intent = OobeStageActivity.intent(source, targetStage, hasInstaller)
            val rect = AndroidRect(
                bounds.left.toInt(), bounds.top.toInt(), bounds.right.toInt(), bounds.bottom.toInt(),
            )
            if (rect.width() <= 0 || rect.height() <= 0) {
                launcher.launch(intent)
                return@OobeStageLauncher
            }
            val bitmap = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
            PixelCopy.request(source.window, rect, bitmap, { result ->
                if (result != PixelCopy.SUCCESS) {
                    bitmap.recycle()
                    launcher.launch(intent)
                    return@request
                }
                val rounded = cropToCircle(bitmap)
                val options = ActivityOptionsHelper.makeScaleUpAnim(
                    OobeMotionTarget.continueButton ?: view,
                    rounded,
                    rect.left,
                    rect.top,
                    (rect.width() / 2).coerceAtLeast(1),
                    foregroundColor,
                    1.0f,
                    Handler(Looper.getMainLooper()),
                    Runnable(onExitStarted),
                    Runnable(onExitFinished),
                    null,
                    null,
                    102,
                )
                launcher.launch(intent, options?.toBundle()?.let(ActivityOptionsCompat::fromBundle))
            }, Handler(Looper.getMainLooper()))
        }
    }
}

private fun cropToCircle(bitmap: Bitmap): Bitmap {
    val size = minOf(bitmap.width, bitmap.height)
    val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(output)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    val radius = size / 2f
    canvas.drawCircle(radius, radius, radius, paint)
    paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
    canvas.drawBitmap(bitmap, null, AndroidRect(0, 0, size, size), paint)
    bitmap.recycle()
    return output
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun rememberBlurEnabled(): Boolean = com.app.market.ui.component.blur.rememberBlurEnabled().value
