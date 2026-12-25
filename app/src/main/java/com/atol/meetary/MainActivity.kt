package com.atol.meetary

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import androidx.core.content.IntentCompat
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.ThemePreference
import com.atol.meetary.data.local.UserSettings
import com.atol.meetary.security.BiometricGate
import com.atol.meetary.security.CrashReporter
import com.atol.meetary.ui.components.MeetaryMonogram
import com.atol.meetary.ui.i18n.LocalAppStrings
import com.atol.meetary.ui.i18n.stringsFor
import com.atol.meetary.ui.navigation.MeetaryNavHost
import com.atol.meetary.ui.theme.MeetaryTheme
import com.atol.meetary.ui.theme.MeetaryThemeTokens

class MainActivity : FragmentActivity() {

    private var isUnlocked by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as MeetaryApp).container
        val initialTheme = container.settingsStore.getCachedThemePreference()
        val systemNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val initialDark = when (initialTheme) {
            ThemePreference.SYSTEM -> systemNight
            ThemePreference.LIGHT -> false
            ThemePreference.DARK -> true
        }
        applyWindowThemeChrome(initialDark)

        if (savedInstanceState == null) {
            dispatchIncomingShareIntent(intent, container)
        }

        val previousCrashLog = CrashReporter.readLastCrash(this)

        setContent {
            val settings by container.settingsStore.settingsFlow
                .collectAsStateWithLifecycle(initialValue = UserSettings(themePreference = initialTheme))

            var activeCrashLog by remember { mutableStateOf(previousCrashLog) }

            val isDark = when (settings.themePreference) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            LaunchedEffect(isDark) {
                applyWindowThemeChrome(isDark)
            }

            val strings = stringsFor(settings.appLanguage)

            CompositionLocalProvider(LocalAppStrings provides strings) {
                MeetaryTheme(themePreference = settings.themePreference) {
                    val requiresLock = settings.biometricLockEnabled &&
                        BiometricGate.isAvailable(this) &&
                        !isUnlocked

                    when {
                        activeCrashLog != null -> {
                            CrashDiagnosticScreen(
                                stackTrace = activeCrashLog.orEmpty(),
                                onDismiss = {
                                    CrashReporter.clearLastCrash(this)
                                    activeCrashLog = null
                                }
                            )
                        }

                        requiresLock -> {
                            LaunchedEffect(Unit) {
                                triggerBiometricUnlock(
                                    title = strings.biometricPromptTitle,
                                    subtitle = strings.biometricPromptSubtitle
                                )
                            }
                            EditorialLockScreen(
                                errorMessage = lockError,
                                onUnlock = {
                                    triggerBiometricUnlock(
                                        title = strings.biometricPromptTitle,
                                        subtitle = strings.biometricPromptSubtitle
                                    )
                                }
                            )
                        }

                        else -> {
                            MeetaryNavHost(container = container)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val container = (application as MeetaryApp).container
        dispatchIncomingShareIntent(intent, container)
    }

    private fun dispatchIncomingShareIntent(intent: Intent?, container: AppContainer) {
        if (intent?.action != Intent.ACTION_SEND) return
        val sharedUri: Uri? = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        if (sharedUri != null) {
            intent.action = Intent.ACTION_MAIN
            container.sharedImportController.enqueueSharedMedia(sharedUri)
        }
    }

    override fun onStop() {
        super.onStop()
        isUnlocked = false
    }

    private fun applyWindowThemeChrome(isDark: Boolean) {
        runCatching {
            val bgColor = if (isDark) 0xFF0A0D12.toInt() else 0xFFF3F5F8.toInt()
            window.setBackgroundDrawable(ColorDrawable(bgColor))
            val barStyle = if (isDark) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
            enableEdgeToEdge(
                statusBarStyle = barStyle,
                navigationBarStyle = barStyle
            )
        }
    }

    private fun triggerBiometricUnlock(title: String, subtitle: String) {
        lockError = null
        BiometricGate.authenticate(
            activity = this,
            title = title,
            subtitle = subtitle,
            onSuccess = {
                isUnlocked = true
                lockError = null
            },
            onError = { message ->
                lockError = message
            }
        )
    }
}

@Composable
private fun CrashDiagnosticScreen(
    stackTrace: String,
    onDismiss: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .safeDrawingPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MeetaryMonogram(boxSize = 40.dp)
        Text(
            text = "Laporan Crash Sebelumnya",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink
        )
        Text(
            text = "Salin log di bawah ini bila masih terjadi kendala, lalu lanjutkan membuka aplikasi.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted
        )
        Surface(
            color = colors.sheet,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, colors.rule),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Text(
                text = stackTrace,
                style = MaterialTheme.typography.labelSmall,
                color = colors.ink,
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Meetary Crash Log", stackTrace))
                    copied = true
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, colors.rule)
            ) {
                Text(text = if (copied) "Log Disalin" else "Salin Log", color = colors.ink)
            }
            Button(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.terracotta,
                    contentColor = colors.onTerracotta
                )
            ) {
                Text(text = "Lanjutkan")
            }
        }
    }
}

@Composable
private fun EditorialLockScreen(
    errorMessage: String?,
    onUnlock: () -> Unit
) {
    val colors = MeetaryThemeTokens.colors
    val strings = LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        MeetaryMonogram(boxSize = 64.dp)
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = strings.biometricPromptTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.ink
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.biometricPromptSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkMuted
        )
        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.error
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onUnlock,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.terracotta,
                contentColor = colors.onTerracotta
            )
        ) {
            Text(
                text = strings.unlockAppCta,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}
