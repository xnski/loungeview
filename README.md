# LoungeView

**English** · [繁體中文](README.zh-Hant.md)

Turn an Android TV or Google TV box into a wireless screen for iPhone, iPad and Mac. Free, open source, no ads, no account.

![Home screen](docs/home.jpg)

LoungeView is a fork of [android-airplay-server](https://github.com/jqssun/android-airplay-server) by jqssun, which does the hard part: the AirPlay protocol, audio and video playback. This fork is reworked for the living room.

> [!NOTE]
> Beta. Developed and tested on one device, a Chromecast with Google TV (4K). See [what has been tested](#tested) before you rely on it.

## What is different from upstream

- **Mirroring in the sender's full resolution.** Most 4K TV boxes draw their interface in 1080p, and a mirrored picture drawn through it is scaled down to 1080p as well. LoungeView sends the decoder's output straight to the video layer, so small text stays sharp.
- **No more frozen picture right after connecting.** A decoder that is still starting up can refuse input for a moment. Dropping a frame then breaks every frame after it, until you reconnect. LoungeView waits instead.
- **DLNA receiver.** For video apps that have a cast button but no AirPlay. Off by default.
- **An interface made for a TV and a remote**, in English and Traditional Chinese.

![Settings](docs/settings.jpg)

Phones and tablets are not supported. Use upstream there.

## Install

1. Download the APK from [Releases](../../releases).
2. Get it onto the TV, for example with the *Downloader* app, a USB stick, or `adb install loungeview.apk`.
3. Open LoungeView. On your iPhone or iPad: **Control Center → Screen Mirroring**, then pick your TV.

The phone and the TV must be on the same network. A VPN on the phone can hide the TV.

To have the picture appear by itself while another app is open, turn on **Settings → General → Open when a device connects** and allow "Display over other apps".

## DLNA

Turn it on under **Settings → Advanced → DLNA**. The TV then shows up in the cast list of apps that support DLNA.

DLNA has no authentication. While it is on, anyone on your network can play a video on the TV, and the PIN does not apply. LoungeView only answers devices on the local network, only opens `http` and `https` addresses, and only sends status events back to the device that asked for them.

## Limits

- Protected content (Apple TV, Netflix and similar) cannot be mirrored.
- With DLNA, the sending app decides the video quality.
- On HDMI devices the system volume is usually fixed. DLNA volume then changes the video's own volume, not the TV's.

## Tested

| | |
|---|---|
| Chromecast with Google TV (4K), Android 14, 32-bit | Mirroring, full resolution, remote navigation, DLNA |
| Android 14 emulator, x86_64 | Starts, every settings page opens, receivers start |
| 64-bit ARM devices | Built, **not tested** |
| Other TV boxes and TVs | **Not tested** |

Mirroring from a real iPad was used during development. The automated tests replay recorded video instead. H.265 over DLNA decodes, but the picture has not been confirmed by eye.

Reports from other devices are welcome. Please include the model, the Android version, and the log from **Settings → Advanced → Logs**.

## Build

```bash
git clone --recursive https://github.com/xnski/loungeview.git
cd loungeview
./gradlew assembleRelease
```

Needs JDK 21 and the Android SDK with NDK 27.0.12077973. CI publishes unsigned APKs; releases are signed by the maintainer.

```bash
tools/smoke_test.sh app.apk                # walks the app on a connected device
python3 tools/dlna_test.py <tv-ip> a.mp4   # acts as a DLNA sender
```

Settings can also be read and changed over ADB, as in upstream:

```bash
adb shell am broadcast -n io.github.xnski.loungeview/io.github.jqssun.airplay.SettingsReceiver \
  -a io.github.jqssun.airplay.LIST_SETTINGS
```

## License and credits

[GPL-3.0](LICENSE), like upstream. [NOTICE.md](NOTICE.md) lists what was changed.

- [android-airplay-server](https://github.com/jqssun/android-airplay-server) by jqssun, the project this is built on
- [UxPlay](https://github.com/FDH2/UxPlay), the AirPlay implementation
- [FFmpeg](https://ffmpeg.org) and [Next Player](https://github.com/anilbeesetti/nextplayer)

Not affiliated with Apple or Google. AirPlay is a trademark of Apple Inc.; Chromecast and Google TV are trademarks of Google LLC.
