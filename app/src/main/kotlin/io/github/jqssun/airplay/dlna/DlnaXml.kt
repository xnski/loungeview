package io.github.jqssun.airplay.dlna

internal object DlnaXml {
    const val DEVICE = "urn:schemas-upnp-org:device:MediaRenderer:1"
    private const val HEAD = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"

    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    fun unesc(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.takeIf { it in 1..0xFFFF }?.toChar()?.toString() ?: "" }
        .replace("&amp;", "&")

    // senders disagree on namespace prefixes, so match local names only
    fun tag(xml: String, name: String): String? =
        Regex("<(?:[\\w.-]+:)?$name(?:\\s[^>]*)?>(.*?)</(?:[\\w.-]+:)?$name\\s*>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(xml)?.groupValues?.get(1)?.trim()?.removePrefix("<![CDATA[")?.removeSuffix("]]>")

    enum class Service(val path: String, val vars: String, val actions: String) {
        AVTransport("avt",
            "TransportState:string,TransportStatus:string,TransportPlaySpeed:string,NumberOfTracks:ui4,CurrentTrack:ui4," +
                "CurrentTrackDuration:string,CurrentMediaDuration:string,CurrentTrackMetaData:string,CurrentTrackURI:string," +
                "AVTransportURI:string,AVTransportURIMetaData:string,NextAVTransportURI:string,NextAVTransportURIMetaData:string," +
                "PlaybackStorageMedium:string,RecordStorageMedium:string,RecordMediumWriteStatus:string,CurrentPlayMode:string," +
                "CurrentRecordQualityMode:string,PossiblePlaybackStorageMedia:string,PossibleRecordStorageMedia:string," +
                "PossibleRecordQualityModes:string,RelativeTimePosition:string,AbsoluteTimePosition:string,RelativeCounterPosition:i4," +
                "AbsoluteCounterPosition:i4,CurrentTransportActions:string,LastChange:string!,A_ARG_TYPE_SeekMode:string," +
                "A_ARG_TYPE_SeekTarget:string,A_ARG_TYPE_InstanceID:ui4",
            """SetAVTransportURI >CurrentURI=AVTransportURI >CurrentURIMetaData=AVTransportURIMetaData
SetNextAVTransportURI >NextURI=NextAVTransportURI >NextURIMetaData=NextAVTransportURIMetaData
GetMediaInfo <NrTracks=NumberOfTracks <MediaDuration=CurrentMediaDuration <CurrentURI=AVTransportURI <CurrentURIMetaData=AVTransportURIMetaData <NextURI=NextAVTransportURI <NextURIMetaData=NextAVTransportURIMetaData <PlayMedium=PlaybackStorageMedium <RecordMedium=RecordStorageMedium <WriteStatus=RecordMediumWriteStatus
GetTransportInfo <CurrentTransportState=TransportState <CurrentTransportStatus=TransportStatus <CurrentSpeed=TransportPlaySpeed
GetPositionInfo <Track=CurrentTrack <TrackDuration=CurrentTrackDuration <TrackMetaData=CurrentTrackMetaData <TrackURI=CurrentTrackURI <RelTime=RelativeTimePosition <AbsTime=AbsoluteTimePosition <RelCount=RelativeCounterPosition <AbsCount=AbsoluteCounterPosition
GetDeviceCapabilities <PlayMedia=PossiblePlaybackStorageMedia <RecMedia=PossibleRecordStorageMedia <RecQualityModes=PossibleRecordQualityModes
GetTransportSettings <PlayMode=CurrentPlayMode <RecQualityMode=CurrentRecordQualityMode
GetCurrentTransportActions <Actions=CurrentTransportActions
Stop
Play >Speed=TransportPlaySpeed
Pause
Seek >Unit=A_ARG_TYPE_SeekMode >Target=A_ARG_TYPE_SeekTarget
Next
Previous"""),
        RenderingControl("rc",
            "Volume:ui2,Mute:boolean,PresetNameList:string,LastChange:string!,A_ARG_TYPE_Channel:string,A_ARG_TYPE_InstanceID:ui4,A_ARG_TYPE_PresetName:string",
            """ListPresets <CurrentPresetNameList=PresetNameList
SelectPreset >PresetName=A_ARG_TYPE_PresetName
GetVolume >Channel=A_ARG_TYPE_Channel <CurrentVolume=Volume
SetVolume >Channel=A_ARG_TYPE_Channel >DesiredVolume=Volume
GetMute >Channel=A_ARG_TYPE_Channel <CurrentMute=Mute
SetMute >Channel=A_ARG_TYPE_Channel >DesiredMute=Mute"""),
        ConnectionManager("cm",
            "SourceProtocolInfo:string!,SinkProtocolInfo:string!,CurrentConnectionIDs:string!,A_ARG_TYPE_ConnectionStatus:string," +
                "A_ARG_TYPE_ConnectionManager:string,A_ARG_TYPE_Direction:string,A_ARG_TYPE_ProtocolInfo:string," +
                "A_ARG_TYPE_ConnectionID:i4,A_ARG_TYPE_AVTransportID:i4,A_ARG_TYPE_RcsID:i4",
            """GetProtocolInfo <Source=SourceProtocolInfo <Sink=SinkProtocolInfo
GetCurrentConnectionIDs <ConnectionIDs=CurrentConnectionIDs
GetCurrentConnectionInfo >ConnectionID=A_ARG_TYPE_ConnectionID <RcsID=A_ARG_TYPE_RcsID <AVTransportID=A_ARG_TYPE_AVTransportID <ProtocolInfo=A_ARG_TYPE_ProtocolInfo <PeerConnectionManager=A_ARG_TYPE_ConnectionManager <PeerConnectionID=A_ARG_TYPE_ConnectionID <Direction=A_ARG_TYPE_Direction <Status=A_ARG_TYPE_ConnectionStatus""");

        val type = "urn:schemas-upnp-org:service:$name:1"
    }

    fun device(name: String, udn: String) = HEAD + """<root xmlns="urn:schemas-upnp-org:device-1-0" xmlns:dlna="urn:schemas-dlna-org:device-1-0">
<specVersion><major>1</major><minor>0</minor></specVersion>
<device><deviceType>$DEVICE</deviceType><friendlyName>${esc(name)}</friendlyName>
<manufacturer>LoungeView</manufacturer><modelName>LoungeView</modelName><modelDescription>Media Renderer</modelDescription>
<UDN>$udn</UDN><dlna:X_DLNADOC>DMR-1.50</dlna:X_DLNADOC>
<serviceList>${Service.entries.joinToString("") { "<service><serviceType>${it.type}</serviceType><serviceId>urn:upnp-org:serviceId:${it.name}</serviceId><SCPDURL>/${it.path}/scpd.xml</SCPDURL><controlURL>/${it.path}/control</controlURL><eventSubURL>/${it.path}/event</eventSubURL></service>" }}</serviceList>
</device></root>"""

    fun scpd(s: Service) = HEAD + "<scpd xmlns=\"urn:schemas-upnp-org:service-1-0\"><specVersion><major>1</major><minor>0</minor></specVersion><actionList>" +
        s.actions.lines().joinToString("") { line ->
            val p = line.split(" ")
            val instance = if (s == Service.ConnectionManager) "" else arg("InstanceID", "in", "A_ARG_TYPE_InstanceID")
            "<action><name>${p[0]}</name><argumentList>$instance" + p.drop(1).joinToString("") {
                val (n, v) = it.drop(1).split("=")
                arg(n, if (it[0] == '>') "in" else "out", v)
            } + "</argumentList></action>"
        } + "</actionList><serviceStateTable>" + s.vars.split(",").joinToString("") {
            val (n, t) = it.split(":")
            val range = if (n == "Volume") "<allowedValueRange><minimum>0</minimum><maximum>100</maximum><step>1</step></allowedValueRange>" else ""
            "<stateVariable sendEvents=\"${if (t.endsWith("!")) "yes" else "no"}\"><name>$n</name><dataType>${t.removeSuffix("!")}</dataType>$range</stateVariable>"
        } + "</serviceStateTable></scpd>"

    private fun arg(n: String, dir: String, v: String) =
        "<argument><name>$n</name><direction>$dir</direction><relatedStateVariable>$v</relatedStateVariable></argument>"

    fun reply(s: Service, action: String, out: List<Pair<String, Any>>) = envelope(
        "<u:${action}Response xmlns:u=\"${s.type}\">${out.joinToString("") { (k, v) -> "<$k>${esc(v.toString())}</$k>" }}</u:${action}Response>"
    )

    fun fault(code: Int, text: String) = envelope(
        "<s:Fault><faultcode>s:Client</faultcode><faultstring>UPnPError</faultstring><detail><UPnPError xmlns=\"urn:schemas-upnp-org:control-1-0\">" +
            "<errorCode>$code</errorCode><errorDescription>$text</errorDescription></UPnPError></detail></s:Fault>"
    )

    private fun envelope(body: String) = HEAD + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
        "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body>$body</s:Body></s:Envelope>"

    fun event(values: List<Pair<String, String>>) = HEAD + "<e:propertyset xmlns:e=\"urn:schemas-upnp-org:event-1-0\">" +
        values.joinToString("") { (k, v) -> "<e:property><$k>${esc(v)}</$k></e:property>" } + "</e:propertyset>"
}
