package io.github.jqssun.airplay.ui

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jqssun.airplay.Prefs
import io.github.jqssun.airplay.R
import io.github.jqssun.airplay.deviceName
import io.github.jqssun.airplay.service.AirPlayService.ServerState
import io.github.jqssun.airplay.viewmodel.LocalNetworkAccess
import io.github.jqssun.airplay.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    video: @Composable () -> Unit,
    onFullscreen: () -> Unit,
    onPip: () -> Unit,
    onSettings: () -> Unit,
    onLocalNetwork: () -> Unit,
    showAudioMode: Boolean
) {
    val state by viewModel.serverState.collectAsState()
    val localNetwork by viewModel.localNetwork.collectAsState()
    val connections by viewModel.connectionCount.collectAsState()
    val context = LocalContext.current
    val customName by viewModel.pref(Prefs.SERVER_NAME).collectAsState()
    val serverName = customName.ifBlank { context.deviceName() }
    val idlePreview by viewModel.pref(Prefs.IDLE_PREVIEW).collectAsState()
    val mirroringActive by viewModel.mirroringActive.collectAsState()
    val debugEnabled by viewModel.pref(Prefs.DEBUG_ENABLED).collectAsState()
    val debugInfo by viewModel.debugInfo.collectAsState()

    val running = state == ServerState.RUNNING
    val grant = !running && localNetwork != LocalNetworkAccess.GRANTED
    val connected = running && connections > 0
    val audio = connected && showAudioMode
    val showVideo = running && !audio && (mirroringActive || idlePreview)

    // primary action first so one press does the expected thing
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(running, grant, showVideo) { firstFocus.requestFocusUntilLanded() }

    Box(Modifier.fillMaxSize().background(TvColors.bg)) {
        if (!showVideo && !audio) Rings()

        Clock(Modifier.padding(start = 58.dp, top = 40.dp))

        Column(Modifier.align(Alignment.BottomStart).padding(start = 65.dp, bottom = 44.dp).width(330.dp)) {
            Text(
                serverName, color = TvColors.ink, fontSize = 31.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            val status = when {
                grant -> stringResource(R.string.local_network_label)
                state == ServerState.ERROR -> stringResource(R.string.error_starting_server)
                state == ServerState.STOPPED -> stringResource(R.string.server_stopped)
                connected && !mirroringActive && !audio -> stringResource(R.string.waiting_for_playback)
                connected -> stringResource(R.string.connected_count, connections)
                else -> stringResource(R.string.home_waiting)
            }
            Text(status, color = if (grant || state == ServerState.ERROR) Color(0xFFF2A79B) else TvColors.sub, fontSize = 17.sp)
            if (running && connections == 0) {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.home_how), color = TvColors.sub, fontSize = 15.sp, maxLines = 1, softWrap = false)
            }
        }

        if (showVideo || audio) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 48.dp, end = 48.dp)
                    .width(if (audio) 470.dp else 500.dp)
                    .then(if (audio) Modifier.height(400.dp) else Modifier.aspectRatio(16f / 9f))
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (audio) TvColors.row else Color.Black),
                contentAlignment = Alignment.Center
            ) { if (audio) NowPlayingContent(viewModel) else video() }
        }

        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 48.dp, bottom = 44.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val first = Modifier.focusRequester(firstFocus)
            val mirrorButtons = running && mirroringActive && !audio
            when {
                grant -> TvButton(
                    stringResource(if (localNetwork == LocalNetworkAccess.SETTINGS) R.string.btn_open_settings else R.string.btn_allow),
                    onLocalNetwork, first
                )
                !running -> TvButton(stringResource(R.string.btn_start), viewModel::startServer, first)
                mirrorButtons -> {
                    TvButton(stringResource(R.string.cd_fullscreen), onFullscreen, first)
                    TvButton(stringResource(R.string.cd_pip), onPip)
                }
            }
            TvButton(stringResource(R.string.tab_settings), onSettings, if (running && !mirrorButtons) first else Modifier)
        }

        if (debugEnabled && connections > 0) {
            DebugOverlay(debugInfo, Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
    }
}

@Composable
private fun Clock(modifier: Modifier) {
    var now by remember { mutableStateOf(Date()) }
    val context = LocalContext.current
    val locale = Locale.getDefault()
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(60_000 - System.currentTimeMillis() % 60_000)
        }
    }
    Column(modifier) {
        Text(
            SimpleDateFormat(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", Locale.US).format(now), color = TvColors.ink,
            fontSize = 124.sp, lineHeight = 130.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp
        )
        Text(
            SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"), locale).format(now), color = TvColors.sub,
            fontSize = 17.sp, modifier = Modifier.padding(start = 7.dp)
        )
    }
}

@Composable
private fun Rings() {
    val radii = listOf(.5125f, .4125f, .31875f, .23125f, .15f, .075f)
    // static on purpose: animating this cost half a cpu core on a Chromecast, all day long
    Canvas(Modifier.fillMaxSize()) {
        radii.forEachIndexed { i, r ->
            drawCircle(TvColors.rings[i], size.width * r, Offset(size.width * .806f, size.height * .711f))
        }
    }
}
