package io.github.jqssun.airplay.dlna

import android.util.Log
import io.github.jqssun.airplay.dlna.DlnaXml.Service
import java.io.BufferedInputStream
import java.io.InputStream
import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

interface DlnaHost {
    data class Status(
        val active: Boolean, val playing: Boolean, val buffering: Boolean, val positionMs: Long, val durationMs: Long
    )
    val dlnaStatus: Status
    var dlnaVolume: Int
    var dlnaMute: Boolean
    fun dlnaPlay(uri: String, title: String, hls: Boolean)
    fun dlnaSetPlaying(playing: Boolean)
    fun dlnaSeek(positionMs: Long)
    fun dlnaStop()
    fun dlnaLog(msg: String)
}

// UPnP MediaRenderer: lets apps that only know DLNA hand over a video url.
// The protocol has no authentication, so everything here is limited to the local network.
class DlnaRenderer(private val name: String, uuid: UUID, private val host: DlnaHost) {
    private val udn = "uuid:$uuid"
    private val http = ServerSocket()
    private val workers = ThreadPoolExecutor(0, 12, 30, TimeUnit.SECONDS, java.util.concurrent.SynchronousQueue()) { r, pool ->
        // over the limit: drop the connection instead of queueing behind slow peers
        if (!pool.isShutdown) Log.w(TAG, "too many requests")
        (r as? Conn)?.close()
    }
    private val events = ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, LinkedBlockingQueue(64), ThreadPoolExecutor.DiscardOldestPolicy())
    @Volatile private var running = false

    @Volatile private var uri = ""
    @Volatile private var meta = ""
    @Volatile private var started = false

    private class Sub(val service: Service, val callback: URI, @Volatile var expires: Long) { var seq = 0L }
    private val subs = ConcurrentHashMap<String, Sub>()

    fun start() {
        running = true
        http.reuseAddress = true
        http.bind(InetSocketAddress(0))
        thread(name = "dlna-http", isDaemon = true) {
            while (running) {
                val s = try { http.accept() } catch (_: Exception) { break }
                workers.execute(Conn(s))
            }
        }
        thread(name = "dlna-ssdp", isDaemon = true) { _ssdp() }
        thread(name = "dlna-events", isDaemon = true) { _watch() }
    }

    fun stop() {
        if (!running) return
        running = false
        runCatching { http.close() }
        workers.shutdown()
        events.shutdownNow()
    }

    // ---- discovery

    private fun _lan(): Pair<NetworkInterface, InetAddress>? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isPointToPoint && it.supportsMulticast() }
            .sortedBy { if (it.name.startsWith("wlan") || it.name.startsWith("eth")) 0 else 1 }
            .firstNotNullOfOrNull { n ->
                n.inetAddresses.toList().firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.let { n to it }
            }
    }.getOrNull()

    private fun _targets() = listOf("upnp:rootdevice", udn, DlnaXml.DEVICE) + Service.entries.map { it.type }
    private fun _usn(t: String) = if (t == udn) udn else "$udn::$t"
    private fun _location(ip: InetAddress) = "http://${ip.hostAddress}:${http.localPort}/device.xml"

    private fun _ssdp() {
        var socket: MulticastSocket? = null
        var lan: Pair<NetworkInterface, InetAddress>? = null
        var nextAlive = 0L
        var first = true
        while (running) {
            try {
                val now = System.currentTimeMillis()
                if (now >= nextAlive) {
                    val cur = _lan()
                    if (cur?.second != lan?.second || socket == null) {
                        socket?.close()
                        lan = cur
                        socket = cur?.let { (iface, _) ->
                            MulticastSocket(null).apply {
                                reuseAddress = true
                                bind(InetSocketAddress(SSDP_PORT))
                                networkInterface = iface
                                timeToLive = 2
                                soTimeout = 1000
                                joinGroup(InetSocketAddress(SSDP_GROUP, SSDP_PORT), iface)
                            }
                        }
                        if (cur != null) host.dlnaLog("DLNA ready at ${cur.second.hostAddress}:${http.localPort}")
                    }
                    val s = socket; val l = lan
                    if (s != null && l != null) repeat(if (first) 2 else 1) { _notify(s, l.second, "ssdp:alive") }
                    first = false
                    nextAlive = now + if (s == null) 5_000 else ALIVE_MS
                }
                val s = socket; val l = lan
                if (s == null || l == null) { Thread.sleep(1000); continue }
                val p = DatagramPacket(ByteArray(2048), 2048)
                try { s.receive(p) } catch (_: SocketTimeoutException) { continue }
                if (!p.address.isSiteLocalAddress) continue
                val msg = String(p.data, 0, p.length)
                if (!msg.startsWith("M-SEARCH", true) || !msg.contains("ssdp:discover", true)) continue
                val st = Regex("(?im)^ST:\\s*(\\S+)").find(msg)?.groupValues?.get(1) ?: continue
                val hits = if (st == "ssdp:all") _targets() else _targets().filter { it == st }
                if (hits.isNotEmpty()) Thread.sleep((20L..150L).random())
                hits.forEach { t ->
                    _send(s, p.address, p.port, "HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\nEXT:\r\nLOCATION: ${_location(l.second)}\r\n" +
                        "SERVER: $SERVER\r\nST: $t\r\nUSN: ${_usn(t)}\r\n\r\n")
                }
            } catch (e: Exception) {
                if (running) Log.w(TAG, "ssdp", e)
                socket?.close(); socket = null
                nextAlive = System.currentTimeMillis() + 3000
                runCatching { Thread.sleep(1000) }
            }
        }
        val s = socket; val l = lan
        if (s != null && l != null) runCatching { _notify(s, l.second, "ssdp:byebye") }
        socket?.close()
    }

    private fun _notify(s: MulticastSocket, ip: InetAddress, nts: String) = _targets().forEach { t ->
        _send(s, InetAddress.getByName(SSDP_GROUP), SSDP_PORT, "NOTIFY * HTTP/1.1\r\nHOST: $SSDP_GROUP:$SSDP_PORT\r\n" +
            "CACHE-CONTROL: max-age=1800\r\nLOCATION: ${_location(ip)}\r\nNT: $t\r\nNTS: $nts\r\nSERVER: $SERVER\r\nUSN: ${_usn(t)}\r\n\r\n")
    }

    private fun _send(s: MulticastSocket, to: InetAddress, port: Int, text: String) {
        val b = text.toByteArray()
        s.send(DatagramPacket(b, b.size, to, port))
    }

    // ---- http

    private inner class Conn(val socket: Socket) : Runnable {
        fun close() { runCatching { socket.close() } }

        override fun run() = try {
            if (socket.inetAddress.isSiteLocalAddress) {
                socket.soTimeout = 8000
                _serve(BufferedInputStream(socket.getInputStream()))
            } else Unit
        } catch (e: Exception) {
            Log.d(TAG, "request failed: $e"); Unit
        } finally { close() }

        private fun _line(i: InputStream): String {
            val b = StringBuilder()
            while (true) {
                val c = i.read()
                if (c < 0 || c == '\n'.code) break
                if (b.length > 8192) error("line too long")
                b.append(c.toChar())
            }
            return b.toString().trimEnd('\r')
        }

        private fun _serve(i: InputStream) {
            val req = _line(i).split(" ")
            if (req.size < 2) return
            val h = HashMap<String, String>()
            while (true) {
                val l = _line(i)
                if (l.isEmpty()) break
                if (h.size > 64) error("too many headers")
                h[l.substringBefore(":").trim().lowercase()] = l.substringAfter(":").trim()
            }
            if (h["expect"].equals("100-continue", true)) socket.getOutputStream().write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray())
            val path = req[1].substringBefore("?").let { if (it.startsWith("http://")) "/" + it.substring(7).substringAfter("/") else it }
            val service = Service.entries.firstOrNull { path.startsWith("/${it.path}/") }
            val method = req[0].uppercase()
            when {
                (method == "GET" || method == "HEAD") && path == "/device.xml" -> _reply(200, DlnaXml.device(name, udn), head = method == "HEAD")
                method == "GET" && service != null && path.endsWith("/scpd.xml") -> _reply(200, DlnaXml.scpd(service))
                method == "POST" && service != null && path.endsWith("/control") -> {
                    val action = h["soapaction"]?.trim('"')?.substringAfter("#") ?: ""
                    val body = _body(i, h)
                    try {
                        _reply(200, DlnaXml.reply(service, action, _action(service, action, body, h["user-agent"])))
                    } catch (e: UpnpError) {
                        host.dlnaLog("DLNA $action refused: ${e.code} ${e.message}")
                        _reply(500, DlnaXml.fault(e.code, e.message ?: ""))
                    }
                }
                method == "SUBSCRIBE" && service != null -> _subscribe(service, h)
                method == "UNSUBSCRIBE" -> { h["sid"]?.let { subs.remove(it) }; _reply(200, "") }
                else -> _reply(404, "")
            }
        }

        private fun _body(i: InputStream, h: Map<String, String>): String {
            val out = java.io.ByteArrayOutputStream()
            fun take(n: Int) {
                if (n < 0 || out.size() + n > MAX_BODY) error("body too large")
                val b = ByteArray(n); var got = 0
                while (got < n) { val r = i.read(b, got, n - got); if (r < 0) error("eof"); got += r }
                out.write(b)
            }
            if (h["transfer-encoding"].equals("chunked", true)) {
                while (true) {
                    val n = _line(i).substringBefore(";").trim().toInt(16)
                    if (n == 0) break
                    take(n); _line(i)
                }
            } else take(h["content-length"]?.toIntOrNull() ?: 0)
            return out.toString("UTF-8")
        }

        private fun _reply(code: Int, body: String, extra: String = "", head: Boolean = false) {
            val b = body.toByteArray()
            val text = when (code) { 200 -> "OK"; 404 -> "Not Found"; 412 -> "Precondition Failed"; else -> "Internal Server Error" }
            val o = socket.getOutputStream()
            o.write(("HTTP/1.1 $code $text\r\nCONTENT-TYPE: text/xml; charset=\"utf-8\"\r\nCONTENT-LENGTH: ${b.size}\r\nEXT:\r\n" +
                "SERVER: $SERVER\r\n${extra}CONNECTION: close\r\n\r\n").toByteArray())
            if (!head) o.write(b)
            o.flush()
        }

        private fun _subscribe(service: Service, h: Map<String, String>) {
            val expires = System.currentTimeMillis() + SUB_SECONDS * 1000L
            val old = h["sid"]
            val sid: String
            if (old != null) {
                (subs[old] ?: return _reply(412, "")).expires = expires
                sid = old
            } else {
                // events only ever go back to whoever subscribed, never to a third party
                val cb = Regex("<(http://[^>]+)>").findAll(h["callback"] ?: "").map { it.groupValues[1] }
                    .mapNotNull { runCatching { URI(it) }.getOrNull() }
                    .firstOrNull { it.host == socket.inetAddress.hostAddress } ?: return _reply(412, "")
                if (subs.size >= 24) return _reply(412, "")
                sid = "uuid:${UUID.randomUUID()}"
                subs[sid] = Sub(service, cb, expires)
            }
            _reply(200, "", "SID: $sid\r\nTIMEOUT: Second-$SUB_SECONDS\r\n")
            if (old == null) subs[sid]?.let { _event(sid, it) }
        }
    }

    // ---- control

    private class UpnpError(val code: Int, msg: String) : Exception(msg)

    private fun _state(): String {
        val s = host.dlnaStatus
        return when {
            uri.isEmpty() -> "NO_MEDIA_PRESENT"
            !started || !s.active -> "STOPPED"
            s.buffering && s.positionMs == 0L -> "TRANSITIONING"
            s.playing -> "PLAYING"
            else -> "PAUSED_PLAYBACK"
        }
    }

    private fun _action(service: Service, action: String, body: String, agent: String?): List<Pair<String, Any>> {
        fun arg(n: String) = DlnaXml.tag(body, n)?.let(DlnaXml::unesc) ?: ""
        val s = host.dlnaStatus
        if (!action.startsWith("Get")) host.dlnaLog("DLNA $action ${if (action == "Seek") arg("Target") else ""} (${agent ?: "?"})")
        val ours = started && s.active
        return when (action) {
            "SetAVTransportURI" -> {
                val u = arg("CurrentURI")
                // only network media: file:// or content:// would expose this device's own files
                if (!u.startsWith("http://", true) && !u.startsWith("https://", true)) throw UpnpError(716, "Resource not found")
                uri = u; meta = arg("CurrentURIMetaData"); started = false
                val safe = runCatching { URI(u).let { "${it.scheme}://${it.host}${it.path}" } }.getOrDefault("?")
                host.dlnaLog("DLNA media: $safe [${_protocolInfo()}]")
                if (s.active && ours) _play()
                emptyList()
            }
            "SetNextAVTransportURI", "SetPlayMode", "SelectPreset" -> emptyList()
            "Play" -> {
                if (uri.isEmpty()) throw UpnpError(701, "Transition not available")
                if (ours) host.dlnaSetPlaying(true) else _play()
                emptyList()
            }
            "Pause" -> { if (ours) host.dlnaSetPlaying(false); emptyList() }
            "Stop" -> { if (ours) host.dlnaStop(); started = false; emptyList() }
            "Seek" -> {
                if (arg("Unit") !in setOf("REL_TIME", "ABS_TIME")) throw UpnpError(710, "Seek mode not supported")
                val t = parseTime(arg("Target")) ?: throw UpnpError(711, "Illegal seek target")
                if (ours) host.dlnaSeek(t)
                emptyList()
            }
            "Next", "Previous" -> throw UpnpError(701, "Transition not available")
            "GetTransportInfo" -> listOf("CurrentTransportState" to _state(), "CurrentTransportStatus" to "OK", "CurrentSpeed" to "1")
            "GetPositionInfo" -> {
                val pos = if (ours) formatTime(s.positionMs) else "00:00:00"
                listOf("Track" to if (uri.isEmpty()) 0 else 1, "TrackDuration" to if (ours) formatTime(s.durationMs) else "00:00:00",
                    "TrackMetaData" to meta, "TrackURI" to uri, "RelTime" to pos, "AbsTime" to pos, "RelCount" to Int.MAX_VALUE, "AbsCount" to Int.MAX_VALUE)
            }
            "GetMediaInfo" -> listOf("NrTracks" to if (uri.isEmpty()) 0 else 1, "MediaDuration" to if (ours) formatTime(s.durationMs) else "00:00:00",
                "CurrentURI" to uri, "CurrentURIMetaData" to meta, "NextURI" to "", "NextURIMetaData" to "", "PlayMedium" to "NETWORK",
                "RecordMedium" to "NOT_IMPLEMENTED", "WriteStatus" to "NOT_IMPLEMENTED")
            "GetDeviceCapabilities" -> listOf("PlayMedia" to "NETWORK", "RecMedia" to "NOT_IMPLEMENTED", "RecQualityModes" to "NOT_IMPLEMENTED")
            "GetTransportSettings" -> listOf("PlayMode" to "NORMAL", "RecQualityMode" to "NOT_IMPLEMENTED")
            "GetCurrentTransportActions" -> listOf("Actions" to "Play,Pause,Stop,Seek")
            "GetVolume" -> listOf("CurrentVolume" to host.dlnaVolume)
            "SetVolume" -> { host.dlnaVolume = (arg("DesiredVolume").toIntOrNull() ?: throw UpnpError(402, "Invalid args")).coerceIn(0, 100); emptyList() }
            "GetMute" -> listOf("CurrentMute" to if (host.dlnaMute) 1 else 0)
            "SetMute" -> { host.dlnaMute = arg("DesiredMute").lowercase() in setOf("1", "true", "yes"); emptyList() }
            "ListPresets" -> listOf("CurrentPresetNameList" to "FactoryDefaults")
            "GetProtocolInfo" -> listOf("Source" to "", "Sink" to SINK)
            "GetCurrentConnectionIDs" -> listOf("ConnectionIDs" to "0")
            "GetCurrentConnectionInfo" -> listOf("RcsID" to 0, "AVTransportID" to 0, "ProtocolInfo" to "", "PeerConnectionManager" to "",
                "PeerConnectionID" to -1, "Direction" to "Input", "Status" to "OK")
            else -> throw UpnpError(401, "Invalid Action")
        }
    }

    private fun _protocolInfo() = Regex("protocolInfo=\"([^\"]*)\"").find(meta)?.groupValues?.get(1) ?: ""

    private fun _play() {
        val title = DlnaXml.tag(meta, "title")?.let(DlnaXml::unesc) ?: ""
        val hls = listOf(uri.substringBefore("?"), _protocolInfo()).any { it.contains("m3u8", true) || it.contains("mpegurl", true) }
        started = true
        host.dlnaPlay(uri, title, hls)
    }

    // ---- events

    private fun _lastChange(service: Service): List<Pair<String, String>> {
        val s = host.dlnaStatus
        fun change(ns: String, vararg v: Pair<String, Any>) = "<Event xmlns=\"urn:schemas-upnp-org:metadata-1-0/$ns/\"><InstanceID val=\"0\">" +
            v.joinToString("") { (k, x) -> "<$k ${if (k == "Volume" || k == "Mute") "channel=\"Master\" " else ""}val=\"${DlnaXml.esc(x.toString())}\"/>" } + "</InstanceID></Event>"
        return when (service) {
            Service.AVTransport -> listOf("LastChange" to change("AVT", "TransportState" to _state(), "TransportStatus" to "OK",
                "CurrentTrackDuration" to formatTime(s.durationMs), "CurrentMediaDuration" to formatTime(s.durationMs),
                "AVTransportURI" to uri, "CurrentTrackURI" to uri, "CurrentTransportActions" to "Play,Pause,Stop,Seek"))
            Service.RenderingControl -> listOf("LastChange" to change("RCS", "Volume" to host.dlnaVolume, "Mute" to if (host.dlnaMute) 1 else 0))
            Service.ConnectionManager -> listOf("SourceProtocolInfo" to "", "SinkProtocolInfo" to SINK, "CurrentConnectionIDs" to "0")
        }
    }

    private fun _watch() {
        var avt = ""; var rc = ""
        while (running) {
            runCatching {
                val now = System.currentTimeMillis()
                subs.entries.removeAll { it.value.expires < now }
                val a = "${_state()}|${host.dlnaStatus.durationMs}|$uri"
                val r = "${host.dlnaVolume}|${host.dlnaMute}"
                if (a != avt) { avt = a; _fire(Service.AVTransport) }
                if (r != rc) { rc = r; _fire(Service.RenderingControl) }
            }
            Thread.sleep(400)
        }
    }

    private fun _fire(service: Service) = subs.forEach { (sid, sub) -> if (sub.service == service) _event(sid, sub) }

    private fun _event(sid: String, sub: Sub) {
        val body = DlnaXml.event(_lastChange(sub.service)).toByteArray()
        runCatching {
            events.execute {
                runCatching {
                    Socket().use { c ->
                        c.connect(InetSocketAddress(sub.callback.host, sub.callback.port.takeIf { it > 0 } ?: 80), 1500)
                        c.soTimeout = 1500
                        val p = (sub.callback.rawPath.ifEmpty { "/" }) + (sub.callback.rawQuery?.let { "?$it" } ?: "")
                        c.getOutputStream().apply {
                            write(("NOTIFY $p HTTP/1.1\r\nHOST: ${sub.callback.host}:${sub.callback.port}\r\nCONTENT-TYPE: text/xml; charset=\"utf-8\"\r\n" +
                                "NT: upnp:event\r\nNTS: upnp:propchange\r\nSID: $sid\r\nSEQ: ${sub.seq++}\r\nCONTENT-LENGTH: ${body.size}\r\nCONNECTION: close\r\n\r\n").toByteArray())
                            write(body); flush()
                        }
                        c.getInputStream().read()
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "DlnaRenderer"
        private const val SSDP_GROUP = "239.255.255.250"
        private const val SSDP_PORT = 1900
        private const val ALIVE_MS = 30_000L
        private const val SUB_SECONDS = 1800
        private const val MAX_BODY = 256 * 1024
        private const val SERVER = "Android UPnP/1.0 LoungeView/1.0"
        private val SINK = listOf("video/mp4", "video/x-matroska", "video/webm", "video/mpeg", "video/mp2t", "video/quicktime", "video/3gpp",
            "video/x-flv", "application/vnd.apple.mpegurl", "application/x-mpegURL", "audio/mpeg", "audio/mp4", "audio/aac", "audio/flac", "audio/x-wav", "video/*", "audio/*")
            .joinToString(",") { "http-get:*:$it:*" }

        fun formatTime(ms: Long): String = (ms.coerceAtLeast(0) / 1000).let { "%02d:%02d:%02d".format(java.util.Locale.US, it / 3600, it / 60 % 60, it % 60) }

        fun parseTime(t: String): Long? {
            val p = t.trim().split(":").map { it.toDoubleOrNull() ?: return null }
            if (p.isEmpty() || p.size > 3 || p.any { it < 0 || it.isNaN() || it > 1e6 }) return null
            return (p.fold(0.0) { a, x -> a * 60 + x } * 1000).toLong()
        }
    }
}
