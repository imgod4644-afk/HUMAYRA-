package com.humayra.goddess.ui

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humayra.goddess.avatar.*
import com.humayra.goddess.storage.AppConfig
import java.io.File
@Composable
fun SettingsAvatarPage(ctx: Context, cfg: AppConfig, ctrl: FilamentAvatarController, cb: SettingsCallbacks, onSaved: () -> Unit) {
    val st by ctrl.status.collectAsStateWithLifecycle()
    val store = remember { MotionPresetStore(ctx) }
    var poses by remember { mutableStateOf(store.list()) }
    var poseName by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf(cfg.avatarMood) }
    var pal by remember { mutableStateOf(cfg.avatarPalette) }
    var ward by remember { mutableStateOf(cfg.activeWardrobe) }
    val avatars = remember(cfg.activeAvatarPath) { cfg.getAvatars() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SCard("FILAMENT 3D ENGINE STATUS", st.label) {
            Text(st.detail, color = STheme.Sub, fontSize = 12.sp)
            if (st.sourceKind == AvatarSourceKind.TECHNICAL_SAMPLE) {
                Text("Temporary Technical Rig Sample — NOT final 21+ original HUMAYRA.", color = STheme.Warn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            st.error?.let { Text("Error: $it", color = STheme.Danger, fontSize = 12.sp) }
            SBtn("Import .glb / .gltf / .vrm", true) { cb.onPickAvatar() }
            SBtn("Download Technical Sample (.vrm/.glb)") { cb.onDownloadAsset("avatar") }
        }
        SCard("3D AVATARS & STAGE WALLPAPER", "Saved models: ${avatars.size}") {
            avatars.forEach { a ->
                val mk = if (a.path == cfg.activeAvatarPath) "✅ " else ""
                SBtn("$mk${a.name} (${a.style})") {
                    val k = if (a.path.contains("Sample", true)) AvatarSourceKind.TECHNICAL_SAMPLE else AvatarSourceKind.USER_IMPORTED
                    cfg.activeAvatarPath = a.path; ctrl.loadFile(File(a.path), k); onSaved()
                }
            }
            SBtn("Pick 3D Stage Wallpaper") { cb.onPickWallpaper() }
            SBtn("Clear Wallpaper") { cfg.stageWallpaperPath = ""; onSaved() }
        }
        SCard("MOTION LIBRARY & CUSTOM POSES", "Real-time rig & morph control") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(AvatarMotion.IDLE, AvatarMotion.WAVE, AvatarMotion.SMILE, AvatarMotion.SIT, AvatarMotion.STAND, AvatarMotion.WALK, AvatarMotion.TURN, AvatarMotion.STRETCH).forEach { m ->
                    OutlinedButton(onClick = { ctrl.setMotion(m) }) { Text(m.name, fontSize = 11.sp) }
                }
            }
            SBtn("Reset Pose & Camera") { ctrl.resetPosition() }
            SInput("New Custom Pose Name", poseName) { poseName = it }
            SBtn("Save Current Pose", poseName.isNotBlank()) {
                val nm = poseName.trim(); if (nm.isNotEmpty()) { store.save(CustomPose(nm)); poses = store.list(); poseName = "" }
            }
            poses.forEach { p ->
                SBtn("Apply Pose: ${p.name}") { ctrl.applyCustomPose(p) }
            }
        }
cat << 'HUMAYRA_END' >> app/src/main/java/com/humayra/goddess/ui/SettingsAvatarPage.kt
        SCard("WARDROBE & STYLE (HONEST ASSET STATUS)", "Outfit variants without separate rigged 3D mesh are marked Coming Later.") {
            SChips("Mood Expression", listOf("Calm", "Warm", "Focused", "Playful"), mood) { mood = it; cfg.avatarMood = it; onSaved() }
            SChips("Stage Palette", listOf("Eclipse Blue", "Midnight Violet", "Amber Gold"), pal) { pal = it; cfg.avatarPalette = it; onSaved() }
            SChips("Wardrobe", listOf("Default Studio", "Tactical (Coming Later)", "Kimono (Coming Later)"), ward) {
                if (it.contains("Coming Later")) return@SChips
                ward = it; cfg.activeWardrobe = it; onSaved()
            }
            Text("Extra rigged 3D wardrobe outfits are not yet bundled — honest disabled state.", color = STheme.Warn, fontSize = 11.sp)
        }
    }
}
