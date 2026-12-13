![LoungeView: your phone, on your TV](docs/hero-en.jpg)

# LoungeView

[繁體中文](README.md) · **English**

Install one app on your Android TV or Google TV, and show your iPhone, iPad or Mac on it wirelessly. Nothing to install on the phone: it uses the built-in Screen Mirroring.

Free, no ads, no account, and fully open source.

**[Download](../../releases)**

> [!NOTE]
> This is a beta. It has only been tested on one device, a Chromecast with Google TV (4K). Other boxes should be able to install it, but may not run as well.

## What it is good for

- Looking at photos and videos from your phone together
- Reading magazines, comics or recipes with small print on a big screen
- Showing an iPad or Mac in a meeting

Protected video such as Netflix or Apple TV shows a black picture. That is the provider's restriction; use their app on the TV.

## Install

1. On the TV, search Google Play for **Downloader**, install and open it. Allow it to install apps when asked.
2. Enter `github.com/xnski/loungeview`, open Releases, then download and install `loungeview.apk`.
3. Open LoungeView. If you see a large clock, you are done.

## Use

1. Put the phone and the TV on the same Wi-Fi.
2. On your iPhone or iPad, open Control Center and tap Screen Mirroring.
3. Pick your TV.

![Home screen](docs/home-en.jpg)

To have the picture appear while another app is open, turn on **Settings → General → Open when a device connects**.

## What is different

**Small text stays sharp.** Many 4K TV boxes draw their interface in 1080p, and a mirrored picture gets blurred along with it. LoungeView bypasses the interface and shows the resolution your phone sends.

![Sharpness comparison, simulated](docs/sharp-en.jpg)

*Simulated and enlarged. Wi-Fi and the phone's own compression also affect the result. Image: [Katsushika Hokusai, Under the Wave off Kanagawa](https://www.metmuseum.org/art/collection/search/45434), The Metropolitan Museum of Art, public domain.*

**It works on the first try.** On some boxes the picture freezes right after connecting, until you reconnect. LoungeView fixes the cause we found on our test device.

**Video apps can cast too.** Some apps have their own cast button but no AirPlay. With DLNA turned on, they may find your TV as well.

## Questions

**My phone cannot find the TV.** Check that both are on the same Wi-Fi and turn off any VPN on the phone.

**The picture stutters.** Usually Wi-Fi. Move closer to the router, or set **Settings → Picture → Resolution** to 1920x1080.

**A video app cannot find the TV.** Turn on **Settings → Advanced → DLNA**. DLNA has no password: anyone on your Wi-Fi can then play a video on your TV, so it is off by default. Leave it off on shared networks.

**Can I use it on a phone or tablet?** No, this version is for TVs. Use [upstream](https://github.com/jqssun/android-airplay-server).

**Reporting a problem.** Open an [issue](../../issues) with the TV model, the Android version and **Settings → Advanced → Logs**. The log contains device names and local addresses; remove them first if you prefer.

## For developers

### Tested

| | |
|---|---|
| Chromecast with Google TV (4K), Android 14, 32-bit | Mirroring, full resolution, remote navigation, DLNA |
| Android TV 16 emulator, x86_64 | Starts, settings pages open, receivers start |
| 64-bit ARM devices | Built, **not tested** |
| Other TV boxes and TVs | **Not tested** |

A real iPhone and iPad were used during development. Mirroring from a Mac is supported upstream but was not tested here. The automated tests replay recorded video. H.265 over DLNA decodes, but the picture has not been confirmed by eye.

### How it differs from upstream

- A decoder that is still starting can refuse input. Dropping a frame then breaks every later frame until the sender reconnects, so LoungeView waits instead.
- On TVs whose interface runs below the panel resolution, the decoder renders straight to the display surface instead of through OpenGL.
- The DLNA renderer only answers the local network, only opens `http` and `https` addresses, and only sends events back to the device that subscribed.
- On HDMI devices the system volume is usually fixed, so DLNA volume changes the player's volume instead.

### Build

```bash
git clone --recursive https://github.com/xnski/loungeview.git
cd loungeview
./gradlew assembleRelease
```

Needs JDK 21 and the Android SDK with NDK 27.0.12077973. CI builds unsigned APKs; releases are signed by the maintainer.

```bash
tools/smoke_test.sh app.apk                # walks the app on a connected device
python3 tools/dlna_test.py <tv-ip> a.mp4   # acts as a DLNA sender
```

Settings can be read and changed over ADB, as in upstream:

```bash
adb shell am broadcast -n io.github.xnski.loungeview/io.github.jqssun.airplay.SettingsReceiver \
  -a io.github.jqssun.airplay.LIST_SETTINGS
```

## License and credits

LoungeView is a fork of jqssun's [android-airplay-server](https://github.com/jqssun/android-airplay-server), which together with [UxPlay](https://github.com/FDH2/UxPlay) does the hard part: receiving AirPlay and playing sound and video. It also uses [FFmpeg](https://ffmpeg.org) and [Next Player](https://github.com/anilbeesetti/nextplayer).

[GPL-3.0](LICENSE). Changes are listed in [NOTICE.md](NOTICE.md). Not affiliated with Apple or Google. AirPlay is a trademark of Apple Inc.; Chromecast and Google TV are trademarks of Google LLC.
