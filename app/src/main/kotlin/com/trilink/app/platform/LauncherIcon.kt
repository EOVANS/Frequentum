package com.trilink.app.platform

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import com.trilink.app.R

private val isGooglePixel: Boolean =
    Build.MANUFACTURER.equals("Google", ignoreCase = true) &&
        (Build.MODEL.equals("Pixel", ignoreCase = true) || Build.MODEL.startsWith("Pixel ", ignoreCase = true))

@DrawableRes
internal fun deviceLauncherIconResource(): Int =
    if (isGooglePixel) R.mipmap.ic_frequentum_launcher_pixel else R.mipmap.ic_frequentum_launcher

internal fun Context.applyDeviceLauncherIcon() {
    val defaultEntry = ComponentName.createRelative(this, ".MainActivity")
    val pixelEntry = ComponentName.createRelative(this, ".PixelLauncher")
    // Restore manifest defaults when using the default icon, and enable the selected entry first.
    val desiredStates =
        if (isGooglePixel) {
            listOf(
                pixelEntry to PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                defaultEntry to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            )
        } else {
            listOf(
                defaultEntry to PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                pixelEntry to PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
            )
        }
    val manager = packageManager
    val changes = desiredStates.filter { (entry, state) -> manager.getComponentEnabledSetting(entry) != state }
    if (changes.isEmpty()) return

    val flags = PackageManager.DONT_KILL_APP
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        manager.setComponentEnabledSettings(
            changes.map { (entry, state) -> PackageManager.ComponentEnabledSetting(entry, state, flags) },
        )
    } else {
        changes.forEach { (entry, state) -> manager.setComponentEnabledSetting(entry, state, flags) }
    }
}
