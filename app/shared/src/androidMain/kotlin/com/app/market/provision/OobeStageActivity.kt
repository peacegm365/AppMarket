package com.app.market.provision

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import com.app.market.app.shared.R
import com.app.market.ui.screen.OobeStandaloneStage
import top.yukonga.miuix.kmp.theme.MiuixTheme

class OobeStageActivity : ComponentActivity() {
    private val completeLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            setResult(RESULT_OK, result.data)
            finish()
        }
    }

    private fun returnToPreviousStage() {
        finish()
        overridePendingTransition(R.anim.provision_slide_in_left, R.anim.provision_slide_out_right)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = returnToPreviousStage()
        })
        val installerSupported = intent.getBooleanExtra(EXTRA_INSTALLER, true)
        val isComplete = intent.getBooleanExtra(EXTRA_COMPLETE, false)
        if (!installerSupported && !isComplete) {
            finish()
            return
        }
        setContent {
            MiuixTheme {
                OobeStandaloneStage(
                    installer = !isComplete,
                    showBack = installerSupported,
                    onBack = ::returnToPreviousStage,
                    onContinue = {
                        completeLauncher.launch(intent(this, COMPLETE, hasInstaller = true))
                        overridePendingTransition(R.anim.provision_slide_in_right, R.anim.provision_slide_out_left)
                    },
                    onStart = { bounds ->
                        setResult(
                            RESULT_OK,
                            Intent().putExtra(EXTRA_LEFT, bounds.left).putExtra(EXTRA_TOP, bounds.top)
                                .putExtra(EXTRA_RIGHT, bounds.right).putExtra(EXTRA_BOTTOM, bounds.bottom),
                        )
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val INSTALLER = 1
        const val COMPLETE = 2
        const val EXTRA_INSTALLER = "com.app.market.provision.installer"
        const val EXTRA_COMPLETE = "com.app.market.provision.complete"
        const val EXTRA_LEFT = "com.app.market.provision.left"
        const val EXTRA_TOP = "com.app.market.provision.top"
        const val EXTRA_RIGHT = "com.app.market.provision.right"
        const val EXTRA_BOTTOM = "com.app.market.provision.bottom"

        fun intent(context: Context, stage: Int, hasInstaller: Boolean = stage == INSTALLER): Intent =
            Intent(context, OobeStageActivity::class.java)
                .putExtra(EXTRA_INSTALLER, hasInstaller)
                .putExtra(EXTRA_COMPLETE, stage == COMPLETE)
    }
}
