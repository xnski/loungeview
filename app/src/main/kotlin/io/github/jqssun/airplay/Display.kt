package io.github.jqssun.airplay

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display

// physical panel resolution
fun Context.realDisplaySize(): Pair<Int, Int> {
    val mode = getSystemService(DisplayManager::class.java)
        ?.getDisplay(Display.DEFAULT_DISPLAY)?.mode
    return if (mode != null) mode.physicalWidth to mode.physicalHeight
    else resources.displayMetrics.let { it.widthPixels to it.heightPixels }
}

// tvs commonly render a 1080p ui on a 4k panel; anything drawn through the ui is then upscaled
fun Context.uiBelowPanelResolution(): Boolean {
    val (w, h) = realDisplaySize()
    val ui = resources.displayMetrics
    return w.toLong() * h > ui.widthPixels.toLong() * ui.heightPixels * 3 / 2
}

// the name the user gave this device, used until they pick another one
fun Context.deviceName(): String =
    (if (Build.VERSION.SDK_INT >= 25) Settings.Global.getString(contentResolver, Settings.Global.DEVICE_NAME) else null)
        ?.takeIf { it.isNotBlank() } ?: Build.MODEL
