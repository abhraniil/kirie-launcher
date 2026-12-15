package dev.kirie.launcher.system

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Asks for the phone's own unlock (fingerprint, face, PIN, pattern or password) before something
 * private is shown. Android 10+ uses the system's biometric sheet with the screen lock as a
 * fallback; Android 8–9 use the screen-lock confirmation screen. A phone with no screen lock
 * has nothing to ask for, so the gate opens at once.
 */
class ScreenLockGate internal constructor(private val open: (title: String, onSuccess: () -> Unit) -> Unit) {
    fun confirm(title: String, onSuccess: () -> Unit) = open(title, onSuccess)
}

object ScreenLock {
    fun isSecure(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
}

@Composable
fun rememberScreenLockGate(): ScreenLockGate {
    val context = LocalContext.current
    val holder = remember { arrayOfNulls<() -> Unit>(1) }
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val next = holder[0]
        holder[0] = null
        if (result.resultCode == Activity.RESULT_OK) next?.invoke()
    }
    val currentContext = rememberUpdatedState(context)
    return remember {
        ScreenLockGate { title, onSuccess ->
            val ctx = currentContext.value
            val keyguard = ctx.getSystemService(KeyguardManager::class.java)
            if (keyguard == null || !keyguard.isDeviceSecure) {
                onSuccess()
                return@ScreenLockGate
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val builder = BiometricPrompt.Builder(ctx).setTitle(title)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                } else {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
                runCatching {
                    builder.build().authenticate(
                        CancellationSignal(),
                        ctx.mainExecutor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                        },
                    )
                }.onFailure { android.widget.Toast.makeText(ctx, "Can't ask for your screen lock", android.widget.Toast.LENGTH_SHORT).show() }
            } else {
                @Suppress("DEPRECATION")
                val intent = keyguard.createConfirmDeviceCredentialIntent(title, null)
                if (intent == null) onSuccess()
                else {
                    holder[0] = onSuccess
                    runCatching { legacy.launch(intent) }.onFailure { holder[0] = null }
                }
            }
        }
    }
}
