# LoungeView

[English](README.md) · **繁體中文**

把 Android TV／Google TV 電視盒變成 iPhone、iPad、Mac 的無線螢幕。免費、開源、沒有廣告，不用註冊帳號。

![待機畫面](docs/home.jpg)

LoungeView 改自 jqssun 的 [android-airplay-server](https://github.com/jqssun/android-airplay-server)。最難的部分（AirPlay 協定、聲音和影片播放）都是原作完成的，這個版本是針對客廳電視重新調整。

> [!NOTE]
> 測試版。目前只在一台 Chromecast with Google TV（4K）上開發和測試，使用前請先看[測試範圍](#測試範圍)。

## 跟原版的差別

- **用手機傳來的完整解析度顯示。** 多數 4K 電視盒的介面其實是 1080p，投影畫面經過介面繪製，也會跟著縮成 1080p。LoungeView 讓解碼後的畫面直接走影片通道，小字更清楚。
- **剛連上不會卡住。** 解碼器還在啟動時，會有一小段時間收不進畫面。這時丟掉一張，後面就會全部壞掉，要重新連線才會好。LoungeView 改成等它準備好。
- **支援 DLNA。** 給有投屏按鈕、但不支援 AirPlay 的影片 App 用，預設關閉。
- **為電視和遙控器設計的介面**，有繁體中文和英文。

![設定](docs/settings.jpg)

不支援手機和平板，請改用原版。

## 安裝

1. 到 [Releases](../../releases) 下載 APK。
2. 裝到電視上，可以用 *Downloader* App、隨身碟，或 `adb install loungeview.apk`。
3. 打開 LoungeView。在 iPhone 或 iPad 上：**控制中心 → 螢幕鏡像輸出**，選你的電視。

手機和電視要在同一個網路。手機開著 VPN 時，可能會找不到電視。

想在看別的 App 時也自動跳出投影，請打開 **設定 → 一般 → 連線時自動打開 App**，並允許「顯示在其他應用程式上層」。

## DLNA

到 **設定 → 進階 → DLNA 投放** 打開，支援 DLNA 的 App 就能在投屏清單裡找到電視。

DLNA 沒有任何身分驗證。打開後，同一個網路的人都能投影片到電視上，PIN 碼也擋不住。LoungeView 只回應區域網路內的裝置，只開啟 `http`／`https` 網址，狀態通知也只會送回提出要求的那台裝置。

## 限制

- 有版權保護的內容（Apple TV、Netflix 等）無法鏡像。
- 用 DLNA 時，影片畫質由投放的 App 決定。
- 接 HDMI 的裝置，系統音量通常是固定的。這時 DLNA 調的是影片本身的音量，不是電視音量。

## 測試範圍

| | |
|---|---|
| Chromecast with Google TV（4K）、Android 14、32 位元 | 鏡像、完整解析度、遙控器操作、DLNA |
| Android 14 模擬器、x86_64 | 能啟動、設定各頁能開、接收功能能啟動 |
| 64 位元 ARM 裝置 | 有編譯，**沒測過** |
| 其他電視盒和電視 | **沒測過** |

開發期間用過真的 iPad 投影；自動測試則是重播錄好的影像。透過 DLNA 播 H.265 時能正常解碼，但還沒有用肉眼確認過畫面。

歡迎回報其他裝置的狀況，請附上型號、Android 版本，以及 **設定 → 進階 → 紀錄** 的內容。

## 授權與致謝

採用 [GPL-3.0](LICENSE)，與原作相同。改了哪些地方列在 [NOTICE.md](NOTICE.md)。編譯方式請看[英文說明](README.md#build)。

- jqssun 的 [android-airplay-server](https://github.com/jqssun/android-airplay-server)，本專案的基礎
- [UxPlay](https://github.com/FDH2/UxPlay)，AirPlay 協定的實作
- [FFmpeg](https://ffmpeg.org)、[Next Player](https://github.com/anilbeesetti/nextplayer)

與 Apple、Google 無關。AirPlay 是 Apple Inc. 的商標，Chromecast、Google TV 是 Google LLC 的商標。
