package com.dwellora.app.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.core.preferences.ThemeMode
import com.dwellora.app.core.preferences.UserPreferences
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.app.NotificationManagerCompat
import com.dwellora.app.BuildConfig
import com.dwellora.app.feature.projects.domain.AreaUnit
import io.github.zainkhalid91.motionicons.ThemeIcon

@Composable
fun SettingsScreen(preferences: UserPreferences, saving: Boolean, onTheme: (ThemeMode) -> Unit,
    onMotion: (Boolean) -> Unit, onHaptics: (Boolean) -> Unit,onMaintenance:(Boolean)->Unit={},onArea:(AreaUnit)->Unit={}) {
    val context=LocalContext.current
    var permissionDenied by remember{mutableStateOf(false)}
    var notices by remember{mutableStateOf(false)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        permissionDenied=!granted;if(granted)onMaintenance(true)
    }
    fun notifications(value:Boolean) {
        if(!value){permissionDenied=false;onMaintenance(false)}
        else if(Build.VERSION.SDK_INT>=33 && androidx.core.content.ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else if(NotificationManagerCompat.from(context).areNotificationsEnabled())onMaintenance(true)
        else permissionDenied=true
    }
    LazyColumn(Modifier.fillMaxSize().testTag("settings-list"), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item { Eyebrow("MADE TO FEEL LIKE YOU"); Text("Your preferences", style = MaterialTheme.typography.displayMedium) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DwelloraMotionIcon {
                    ThemeIcon(
                        dark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
                        contentDescription = null,
                    )
                }
                SectionTitle("Appearance")
            }
        }
        item {
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    Row(Modifier.fillMaxWidth().selectable(preferences.theme == mode, enabled = !saving,
                        role = Role.RadioButton, onClick = { onTheme(mode) }).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(preferences.theme == mode, onClick = null, enabled = !saving)
                        Spacer(Modifier.width(16.dp))
                        Text(when (mode) { ThemeMode.SYSTEM -> "Follow device"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark" })
                    }
                }
            }
        }
        item { HorizontalDivider(); Spacer(Modifier.height(24.dp)); SectionTitle("Comfort & feedback") }
        item {
            Text("Area summaries",style=MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){AreaUnit.entries.forEach{unit->FilterChip(preferences.areaUnit==unit,{onArea(unit)},label={Text(unit.symbol)},enabled=!saving)}}
            Text("Project built-up area can also be entered in m² or ft². Plot lengths, detailed geometry, calibration and exports use metres.",style=MaterialTheme.typography.bodySmall)
        }
        item {
            ListItem(headlineContent = { Text("Reduce motion") },
                supportingContent = { Text("Instant screen changes and sheets. Device animation settings are also respected.") },
                trailingContent = { Switch(preferences.reduceMotion, onMotion, enabled = !saving) })
        }
        item {
            ListItem(headlineContent = { Text("Haptic feedback") },
                supportingContent = { Text("A gentle response to selections and adjustments.") },
                trailingContent = { Switch(preferences.haptics, onHaptics, enabled = !saving) })
        }
        item {
            ListItem(headlineContent={Text("Maintenance notifications")},
                supportingContent={Text("A daily reminder for due home care. Android may delay background checks. Due items always remain available in Build.")},
                trailingContent={Switch(preferences.maintenanceNotifications,::notifications,enabled=!saving)})
            if(permissionDenied) {
                Text("Notifications are disabled by Android. You can enable them in app settings, then turn this option on.",color=MaterialTheme.colorScheme.error)
                TextButton(onClick={context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${context.packageName}")))}){Text("Open app settings")}
            }
        }
        item { InfoCard("Your projects stay close", "Project data is stored on this device with Room. No account, paid API or backend is required. Uninstalling clears local data. Export a portable project ZIP from its details screen; import backups from Planner. Selected documents and photos are copied into private storage.", glyph = Glyph.HOME) }
        item { InfoCard("Camera and augmented reality", "Camera access is requested only when you start AR. Dwellora does not record the camera feed. AR uses local ARCore tracking; no cloud anchors, location access or paid APIs are used.", glyph = Glyph.CUBE) }
        item { InfoCard("Dwellora · Design & build", "Version ${BuildConfig.VERSION_NAME}\nVisual Home & Construction Planner\n\nAn original design in forest, ivory, sand and sage. Geometry and illustrations are created in code. The live studio uses Apache-2.0 SceneView and Filament.", glyph = Glyph.CUBE) }
        item { OutlinedButton(onClick={notices=true},modifier=Modifier.fillMaxWidth()){Text("Third-party licences & notices")} }
    }
    if(notices)DependencyNotices{notices=false}
}
