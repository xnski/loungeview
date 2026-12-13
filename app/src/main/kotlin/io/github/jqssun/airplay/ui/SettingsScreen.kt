package io.github.jqssun.airplay.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.jqssun.airplay.Pref
import io.github.jqssun.airplay.Prefs
import io.github.jqssun.airplay.R
import io.github.jqssun.airplay.appSettingsIntent
import io.github.jqssun.airplay.deviceName
import io.github.jqssun.airplay.service.AirPlayService.ServerState
import io.github.jqssun.airplay.viewmodel.MainViewModel

enum class SettingsPage(val label: Int) {
    GENERAL(R.string.page_general), PICTURE(R.string.page_picture), SOUND(R.string.page_sound), ADVANCED(R.string.page_advanced)
}

@Composable
fun SettingsScreen(viewModel: MainViewModel, page: SettingsPage, onPage: (SettingsPage) -> Unit, onLogs: () -> Unit) {
    var help by remember { mutableStateOf("") }
    val tabs = remember { SettingsPage.entries.associateWith { FocusRequester() } }
    LaunchedEffect(Unit) { tabs.getValue(page).requestFocusUntilLanded() }

    Row(Modifier.fillMaxSize().background(TvColors.bg).padding(start = 48.dp, end = 48.dp)) {
        Column(Modifier.width(220.dp).fillMaxHeight().padding(top = 48.dp, bottom = 40.dp)) {
            Text(
                stringResource(R.string.tab_settings), color = TvColors.ink, fontSize = 31.sp,
                fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 15.dp, bottom = 24.dp)
            )
            // coming back from the list lands on the open page, not the nearest one
            Column(Modifier.focusProperties { onEnter = { tabs.getValue(page).requestFocus() } }.focusGroup()) {
                SettingsPage.entries.forEach { p ->
                    var focused by remember { mutableStateOf(false) }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (focused) TvColors.ink else if (p == page) TvColors.raised else TvColors.bg)
                            .focusRequester(tabs.getValue(p))
                            .onFocusChanged { focused = it.isFocused; if (it.isFocused) { help = ""; onPage(p) } }
                            .clickable(remember { MutableInteractionSource() }, null) { onPage(p) }
                            .padding(horizontal = 15.dp, vertical = 10.dp)
                    ) {
                        Text(
                            stringResource(p.label), fontSize = 18.sp, fontWeight = FontWeight.Medium,
                            color = if (focused) TvColors.bg else if (p == page) TvColors.ink else TvColors.sub
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(help, color = TvColors.sub, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(start = 15.dp))
        }
        Spacer(Modifier.width(40.dp))
        CompositionLocalProvider(LocalRowHelp provides { help = it }) {
            key(page) {
                val first = remember { FocusRequester() }
                Column(
                    // always start at the top: the nearest row could be a switch further down
                    Modifier.focusProperties { onEnter = { first.requestFocus() } }.focusGroup()
                        .weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 52.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (page) {
                        SettingsPage.GENERAL -> General(viewModel, first)
                        SettingsPage.PICTURE -> Picture(viewModel, first)
                        SettingsPage.SOUND -> Sound(viewModel, first)
                        SettingsPage.ADVANCED -> Advanced(viewModel, first, onLogs)
                    }
                }
            }
        }
    }
}

@Composable
private fun Toggle(vm: MainViewModel, pref: Pref<Boolean>, title: Int, help: Int) {
    val v by vm.pref(pref).collectAsState()
    TvSwitchRow(stringResource(title), stringResource(help), v) { vm.set(pref, it) }
}

@Composable
private fun Number(vm: MainViewModel, pref: Pref<Int>, range: IntRange, title: Int, help: String) {
    val v by vm.pref(pref).collectAsState()
    TvTextRow(stringResource(title), help, v.toString(), numeric = true,
        valid = { it.toIntOrNull()?.let { n -> n in range } == true }) { vm.set(pref, it.toInt()) }
}

@Composable
private fun First(requester: FocusRequester, row: @Composable () -> Unit) =
    Box(Modifier.focusRequester(requester).focusGroup()) { row() }

@Composable
private fun tri() = listOf(
    Prefs.AUTO to stringResource(R.string.chip_auto),
    Prefs.ON to stringResource(R.string.chip_on),
    Prefs.OFF to stringResource(R.string.chip_off),
)

@Composable
private fun General(vm: MainViewModel, first: FocusRequester) {
    val ctx = LocalContext.current
    val name by vm.pref(Prefs.SERVER_NAME).collectAsState()
    First(first) {
        TvTextRow(stringResource(R.string.setting_server_name), stringResource(R.string.setting_server_name_desc), name.ifBlank { ctx.deviceName() }) {
            vm.set(Prefs.SERVER_NAME, it)
        }
    }
    AutoLaunch(vm)
    Toggle(vm, Prefs.BOOT_AUTO_START, R.string.setting_boot_auto_start, R.string.setting_boot_auto_start_desc)
    Toggle(vm, Prefs.REQUIRE_PIN, R.string.setting_require_pin, R.string.setting_require_pin_desc)
    val direct by vm.pref(Prefs.DIRECT_OUTPUT).collectAsState()
    TvChoiceRow(
        stringResource(R.string.setting_quality), stringResource(R.string.setting_quality_desc), direct,
        listOf(
            Prefs.AUTO to stringResource(R.string.chip_auto),
            Prefs.ON to stringResource(R.string.quality_full),
            Prefs.OFF to stringResource(R.string.quality_standard)
        ),
        { vm.set(Prefs.DIRECT_OUTPUT, it) }
    )
    val state by vm.serverState.collectAsState()
    TvSwitchRow(stringResource(R.string.setting_receiving), stringResource(R.string.setting_receiving_desc), state == ServerState.RUNNING) {
        if (it) vm.startServer() else vm.stopServer()
    }
}

@Composable
private fun AutoLaunch(vm: MainViewModel) {
    val wanted by vm.pref(Prefs.LAUNCH_ON_CONNECT).collectAsState()
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var allowed by remember { mutableStateOf(canAutoLaunch(ctx)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) allowed = canAutoLaunch(ctx) }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    TvSwitchRow(
        stringResource(R.string.setting_launch_on_connect),
        stringResource(if (wanted && !allowed) R.string.setting_launch_on_connect_no_permission else R.string.setting_launch_on_connect_desc),
        wanted && allowed
    ) {
        vm.set(Prefs.LAUNCH_ON_CONNECT, it)
        if (it && !canAutoLaunch(ctx)) _openOverlaySettings(ctx)
    }
}

@Composable
private fun Picture(vm: MainViewModel, first: FocusRequester) {
    val custom = stringResource(R.string.chip_custom)
    First(first) { Toggle(vm, Prefs.AUTO_FULLSCREEN, R.string.setting_auto_fullscreen, R.string.setting_auto_fullscreen_desc) }

    val res by vm.pref(Prefs.RESOLUTION).collectAsState()
    var editRes by remember { mutableStateOf(false) }
    val resTitle = stringResource(R.string.setting_resolution)
    TvChoiceRow(
        resTitle, stringResource(R.string.setting_resolution_desc), res,
        listOf(
            Prefs.AUTO to stringResource(R.string.chip_auto),
            "1280x720" to "1280x720", "1920x1080" to "1920x1080", "3840x2160" to "3840x2160",
            Prefs.PORTRAIT to stringResource(R.string.chip_device_portrait),
            Prefs.LANDSCAPE to stringResource(R.string.chip_device_landscape)
        ),
        { vm.set(Prefs.RESOLUTION, it) }, custom, { editRes = true }
    )
    if (editRes) TvEditDialog(
        resTitle, if (SIZE.matches(res)) res else "1920x1080", false, { SIZE.matches(it) }, { editRes = false }
    ) { vm.set(Prefs.RESOLUTION, it) }

    val fps by vm.pref(Prefs.MAX_FPS).collectAsState()
    var editFps by remember { mutableStateOf(false) }
    val fpsTitle = stringResource(R.string.setting_max_fps)
    TvChoiceRow(
        fpsTitle, stringResource(R.string.setting_max_fps_desc), fps, listOf(24, 30, 60, 120).map { it to it.toString() },
        { vm.set(Prefs.MAX_FPS, it) }, custom, { editFps = true }
    )
    if (editFps) TvEditDialog(
        fpsTitle, fps.toString(), true, { (it.toIntOrNull() ?: 0) > 0 }, { editFps = false }
    ) { vm.set(Prefs.MAX_FPS, it.toInt()) }

    Toggle(vm, Prefs.OVERSCANNED, R.string.setting_overscanned, R.string.setting_overscanned_desc)
    Toggle(vm, Prefs.KEEP_SCREEN_ON, R.string.setting_keep_screen_on, R.string.setting_keep_screen_on_desc)
    val h265 by vm.pref(Prefs.H265).collectAsState()
    TvChoiceRow(stringResource(R.string.setting_h265), stringResource(R.string.setting_h265_desc), h265, tri(), { vm.set(Prefs.H265, it) })
    Toggle(vm, Prefs.ENFORCE_SDR, R.string.setting_enforce_sdr, R.string.setting_enforce_sdr_desc)
    Toggle(vm, Prefs.ADVERTISE_MIRRORING, R.string.setting_advertise_mirroring, R.string.setting_advertise_mirroring_desc)
    Toggle(vm, Prefs.ADVERTISE_VIDEO, R.string.setting_advertise_video, R.string.setting_advertise_video_desc)
    Toggle(vm, Prefs.IDLE_PREVIEW, R.string.setting_idle_preview, R.string.setting_idle_preview_desc)
}

private val SIZE = Regex("[1-9]\\d{0,4}x[1-9]\\d{0,4}")

@Composable
private fun Sound(vm: MainViewModel, first: FocusRequester) {
    First(first) { Toggle(vm, Prefs.SYNC_CLIENT_VOLUME, R.string.setting_sync_client_volume, R.string.setting_sync_client_volume_desc) }
    Toggle(vm, Prefs.ADVERTISE_AUDIO, R.string.setting_advertise_audio, R.string.setting_advertise_audio_desc)

    val delay by vm.pref(Prefs.AUDIO_LATENCY_MS).collectAsState()
    val ms = @Composable { v: Int -> stringResource(R.string.audio_delay_value, v) }
    TvChoiceRow(
        stringResource(R.string.setting_audio_delay), stringResource(R.string.setting_audio_delay_desc), delay,
        listOf(-1 to stringResource(R.string.chip_auto)) + (0..1000 step 50).map { it to ms(it) },
        { vm.set(Prefs.AUDIO_LATENCY_MS, it) }, fallback = ms(delay)
    )

    Toggle(vm, Prefs.AUDIO_AUTO_BUFFER, R.string.setting_audio_auto_buffer, R.string.setting_audio_auto_buffer_desc)
    val auto by vm.pref(Prefs.AUDIO_AUTO_BUFFER).collectAsState()
    if (auto) {
        val step by vm.pref(Prefs.AUDIO_ADAPTIVE_STEP).collectAsState()
        TvChoiceRow(
            stringResource(R.string.setting_audio_balance), stringResource(R.string.setting_audio_balance_desc), step,
            stringArrayResource(R.array.audio_adaptive_step_names).mapIndexed { i, n -> i to n },
            { vm.set(Prefs.AUDIO_ADAPTIVE_STEP, it) }
        )
    } else {
        Number(vm, Prefs.AUDIO_CUSHION_MS, 1..1000, R.string.setting_audio_cushion_ms, stringResource(R.string.setting_audio_cushion_ms_desc))
    }
    Number(vm, Prefs.OBOE_BUFFER_FRAMES, 0..8192, R.string.setting_oboe_buffer_frames, stringResource(R.string.setting_oboe_buffer_frames_desc))
    Toggle(vm, Prefs.LOW_LATENCY, R.string.setting_low_latency, R.string.setting_low_latency_desc)
    Toggle(vm, Prefs.KEY_PRIORITY, R.string.setting_realtime_decoder_priority, R.string.setting_realtime_decoder_priority_desc)
    Toggle(vm, Prefs.AAC_ENABLED, R.string.setting_aac, R.string.setting_aac_desc)
    Toggle(vm, Prefs.FORCE_SW_AAC, R.string.setting_sw_aac, R.string.setting_sw_aac_desc)
    Toggle(vm, Prefs.ALAC_ENABLED, R.string.setting_alac, R.string.setting_alac_desc)
    Toggle(vm, Prefs.FORCE_SW_ALAC, R.string.setting_sw_alac, R.string.setting_sw_alac_desc)
}

@Composable
private fun Advanced(vm: MainViewModel, first: FocusRequester, onLogs: () -> Unit) {
    First(first) { Toggle(vm, Prefs.RUN_IN_BACKGROUND, R.string.setting_run_in_background, R.string.setting_run_in_background_desc) }
    Toggle(vm, Prefs.AUTO_START, R.string.setting_auto_start, R.string.setting_auto_start_desc)
    Toggle(vm, Prefs.ALLOW_NEW_CONN, R.string.setting_allow_new_conn, R.string.setting_allow_new_conn_desc)
    Toggle(vm, Prefs.DLNA, R.string.setting_dlna, R.string.setting_dlna_desc)
    val usb by vm.pref(Prefs.USB_ONLY).collectAsState()
    TvChoiceRow(
        stringResource(R.string.setting_discovery),
        stringResource(if (usb) R.string.setting_discovery_usb_desc else R.string.setting_discovery_all_desc), usb,
        listOf(false to stringResource(R.string.chip_all_networks), true to stringResource(R.string.chip_usb_only)),
        { vm.set(Prefs.USB_ONLY, it) }
    )
    Number(vm, Prefs.SERVER_PORT, 1..65535, R.string.setting_server_port, "")
    Toggle(vm, Prefs.KEY_ALLOW_FRAME_DROP, R.string.setting_key_allow_frame_drop, R.string.setting_key_allow_frame_drop_desc)
    Toggle(vm, Prefs.SCHEDULED_OUTPUT_BUFFER_RELEASE, R.string.setting_scheduled_output_buffer_release, R.string.setting_scheduled_output_buffer_release_desc)
    val rate by vm.pref(Prefs.OPERATING_RATE).collectAsState()
    TvChoiceRow(stringResource(R.string.setting_operating_rate), stringResource(R.string.setting_operating_rate_desc), rate, tri(), { vm.set(Prefs.OPERATING_RATE, it) })
    Toggle(vm, Prefs.DEBUG_ENABLED, R.string.setting_debug_overlay, R.string.setting_debug_overlay_desc)
    Toggle(vm, Prefs.BENCHMARK_LOG, R.string.setting_benchmark_log, R.string.setting_benchmark_log_desc)
    TvValueRow(stringResource(R.string.tab_logs), stringResource(R.string.logs_desc), "›", onLogs)
}

private fun canAutoLaunch(ctx: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(ctx)

// overlay settings screen may not exist on some builds
private fun _openOverlaySettings(ctx: Context) {
    val overlay = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
    try {
        ctx.startActivity(overlay.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        ctx.startActivity(ctx.appSettingsIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
