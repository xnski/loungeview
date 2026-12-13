![LoungeView：手機畫面，直接投到電視](docs/hero-zh.jpg)

# LoungeView

**繁體中文** · [English](README.en.md)

在 Android TV 或 Google TV 上裝一個 App，就能把 iPhone、iPad、Mac 的畫面無線投到電視。手機不用裝任何東西，用內建的「螢幕鏡像輸出」就行。

免費、沒有廣告、不用註冊，程式碼全部公開。

**[下載安裝檔](../../releases)**

> [!NOTE]
> 這是測試版，目前只在一台 Chromecast with Google TV（4K）上實際測過。別的電視盒應該也能裝，但不保證順。

## 適合拿來做什麼

- 跟家人一起看手機裡的照片和影片
- 在大螢幕上看雜誌、漫畫、食譜這類小字很多的東西
- 開會時把 iPad 或 Mac 的畫面投出來

Netflix、Apple TV 這類有版權保護的影片投不出來，會是黑畫面。這是內容商的限制，請直接用電視上的 App 看。

## 怎麼裝

1. 在電視的 Google Play 搜尋 **Downloader**，安裝並打開。第一次使用時，照畫面指示允許它安裝 App。
2. 在 Downloader 輸入 `github.com/xnski/loungeview`，進入 Releases，下載 `loungeview.apk` 並安裝。
3. 打開 LoungeView。看到大大的時鐘就完成了。

## 怎麼投

1. 手機和電視連同一個 Wi-Fi。
2. 在 iPhone 或 iPad 上打開控制中心，按「螢幕鏡像輸出」。
3. 選你的電視。

![待機畫面](docs/home-zh.jpg)

想在看別的 App 時也自動跳出投影畫面，到 **設定 → 一般 → 連線時自動打開 App** 打開。

## 有什麼不一樣

**小字看得清楚。** 很多 4K 電視盒的操作介面其實只有 1080p，投影畫面跟著變糊。LoungeView 繞過介面，直接用手機傳來的解析度顯示。

![清晰度對照示意圖](docs/sharp-zh.jpg)

*局部放大的示意圖，實際清晰度會受 Wi-Fi 和手機的壓縮影響。圖片：[葛飾北齋《神奈川沖浪裏》](https://www.metmuseum.org/art/collection/search/45434)，大都會藝術博物館，公眾領域。*

**連上就能看。** 有些電視盒剛投影時畫面會卡住，要斷線重連才會好。這裡修正了我們在測試機上遇到的這個問題。

**影片 App 也能投。** 有些 App 只有自己的投屏按鈕，不支援 AirPlay。打開 DLNA 功能後，這類 App 也可能找得到你的電視。

## 常見問題

**手機找不到電視**

確認兩邊在同一個 Wi-Fi，並關掉手機的 VPN。還是不行，就把電視和手機的 Wi-Fi 都關掉再打開。

**畫面會頓**

多半是 Wi-Fi 的問題。讓手機和電視靠近分享器，或把 **設定 → 畫面 → 解析度** 調成 1920x1080。

**影片 App 找不到電視**

到 **設定 → 進階 → DLNA 投放** 打開。要注意 DLNA 沒有密碼，打開後，同一個 Wi-Fi 的人都能投影片到你的電視，所以預設是關的。在外面或共用網路時不建議打開。

**安全嗎？**

程式碼全部公開，任何人都能檢查。App 不需要帳號，也沒有廣告或追蹤。請只從這個頁面下載，每個版本都附上檔案指紋（SHA-256）可以核對。

**Android 手機能投嗎？**

鏡像是用 Apple 的 AirPlay，Android 手機沒有內建。支援 DLNA 的 App 可以投影片。

**手機或平板能裝嗎？**

不行，這個版本只給電視用。手機請用[原版](https://github.com/jqssun/android-airplay-server)。

## 遇到問題

請到 [Issues](../../issues) 留言，附上電視型號、Android 版本，以及 **設定 → 進階 → 紀錄** 的內容。紀錄裡會有裝置名稱和區域網路位址，貼出來之前可以先遮掉。

## 給開發者

測試範圍、編譯方式和技術細節請看[英文說明](README.en.md#for-developers)。

## 致謝

LoungeView 改自 jqssun 的 [android-airplay-server](https://github.com/jqssun/android-airplay-server)。最難的部分，也就是接收 AirPlay 和播放聲音影片，都是原作和 [UxPlay](https://github.com/FDH2/UxPlay) 完成的。另外用到 [FFmpeg](https://ffmpeg.org) 和 [Next Player](https://github.com/anilbeesetti/nextplayer)。

採用 [GPL-3.0](LICENSE) 授權，改動清單在 [NOTICE.md](NOTICE.md)。與 Apple、Google 無關；AirPlay 是 Apple Inc. 的商標，Chromecast、Google TV 是 Google LLC 的商標。
