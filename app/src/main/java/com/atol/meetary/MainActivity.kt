package com.atol.meetary

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atol.meetary.data.local.ThemePreference
import com.atol.meetary.data.local.UserSettings
import com.atol.meetary.security.BiometricGate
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
        enableEdgeToEdge()

        val container = (application as MeetaryApp).container

        setContent {
            val settings by container.settingsStore.settingsFlow
                .collectAsStateWithLifecycle(initialValue = UserSettings())

            val isDark = when (settings.themePreference) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            SideEffect {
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

            val strings = stringsFor(settings.appLanguage)

            CompositionLocalProvider(LocalAppStrings provides strings) {
                MeetaryTheme(themePreference = settings.themePreference) {
                    val requiresLock = settings.biometricLockEnabled &&
                        BiometricGate.isAvailable(this) &&
                        !isUnlocked

                    if (requiresLock) {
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
                    } else {
                        MeetaryNavHost(container = container)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        isUnlocked = false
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
