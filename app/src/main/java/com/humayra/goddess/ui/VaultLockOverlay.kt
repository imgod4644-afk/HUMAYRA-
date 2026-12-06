package com.humayra.goddess.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.humayra.goddess.storage.AppConfig
@Composable
fun VaultLockOverlay(cfg: AppConfig, failMsg: String, onUnlockPin: (String) -> Unit, onRetryBio: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    MaterialTheme(colorScheme = darkColorScheme(background = STheme.Bg, surface = STheme.Card, primary = STheme.Accent)) {
        Surface(Modifier.fillMaxSize().systemBarsPadding(), color = STheme.Bg) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🛡️", fontSize = 44.sp)
                Spacer(Modifier.height(10.dp))
                Text("${cfg.companionName} Privacy Vault", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Unlock before viewing avatar, chat or memory", color = STheme.Sub, fontSize = 12.sp)
                Spacer(Modifier.height(18.dp))
                SInput("Enter Vault PIN", pin, secret = true) { pin = it }
                if (failMsg.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(failMsg, color = STheme.Danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(12.dp))
                SBtn("Unlock Vault", primary = true) { onUnlockPin(pin); pin = "" }
                if (cfg.biometricEnabled) {
                    Spacer(Modifier.height(8.dp))
                    SBtn("Use Biometric / Fingerprint") { onRetryBio() }
                }
            }
        }
    }
}
