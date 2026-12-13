# Notice of modifications

LoungeView is a modified version of [android-airplay-server](https://github.com/jqssun/android-airplay-server)
v0.0.36 (commit a46cca0), Copyright its authors, licensed under GPL-3.0. The full upstream history is kept in this repository.

Modified in December 2026:

- `renderer/VideoRenderer.kt`, `renderer/VideoPipeline.kt`: wait for the decoder instead of dropping frames, drain output
  independently of input, optional direct output to the display surface, repaint the last picture on a new surface
- `dlna/`: new DLNA media renderer, wired into `service/AirPlayService.kt` and `renderer/AirPlayVideoPlayer.kt`
- `ui/HomeScreen.kt`, `ui/SettingsScreen.kt`, `ui/TvKit.kt`, `ui/MainScreen.kt`, `ui/theme/Theme.kt`: new TV interface;
  the phone interface was removed
- Traditional Chinese translation, reworded English strings, new icon and banner
- Application id, name and default settings; the manifest now requires a TV
- Upstream's store metadata and release workflow were removed; `tools/` and a build and smoke test workflow were added

The native code in `app/src/main/cpp` and its third-party submodules are unchanged.
