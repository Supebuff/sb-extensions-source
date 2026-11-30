# 專案現況

手機環境於 **2026-11-30（Asia/Taipei）** 回報，**2026-12-01** 補上同一台手機的 Animetail 對照。下方開播實測基準來自 **2026-11-18** 的 AniZen 0.5.220／Android 16。

## 已發布與目前環境

| 項目 | 現況 | 證據／入口 |
| --- | --- | --- |
| 實體手機 | Samsung **SM-S9360**（`pa2q`／`pa2qzhx`），Android **16**（SDK 36，`BP4A.251205.006.S9360ZHSDCZH1`）。 | 使用者回報 |
| AniZen | **0.6.1**（版號代碼 724，`4b73584c9`，建置於 2026-11-27 18:35:56 UTC）。 | [AniZen 0.6.1](https://github.com/salmanbappi/AniZen/releases/tag/v0.6.1) |
| Animetail 測試版 | **0.21.2.0-10009**（版號代碼 144，`3b1014cf3`）。使用者回報這次操作 WebView 時未出現閃退。 | [Animetail 建置提交](https://github.com/Animetailapp/Animetail/commit/3b1014cf32b83b2c2d16e306e20ef8f8825baf21) |
| WebView 與播放器 | Android System WebView **157.0.8103.50**。MPV `6764488`、libplacebo `v7.349.0`、FFmpeg `n7.1`。 | 使用者回報 |
| X1hub | **16.6**（版號代碼 6）已發布，本次 ADB 查驗也確認手機已安裝 16.6。Scrapling 模式會合併同一影片的取頁請求，開播可重用 20 秒內的播放資料。 | [APK](https://raw.githubusercontent.com/Supebuff/sb-extensions-source/repo/apk/aniyomi-all.x1hub-v16.6-release.apk) · [PR #5](https://github.com/Supebuff/sb-extensions-source/pull/5) · [來源說明](../src/all/x1hub/README.md) |
| 木瓜 | 套件庫發布 **16.6**。 | [來源說明](../src/zh/mugua/README.md) |
| Scrapling 網關 | Windows 日常服務使用 **Scrapling 0.5.2**，`/healthz` 回傳 `status: ok`、`api: 1`。 | [網關操作說明](../services/challenge-gateway/README.md) |
| 共用 Kotlin 用戶端 | X1hub 已接入頁面、圖片票證與 MP4 票證。其他來源尚未接入。 | [共用模組](../lib/challenge-gateway/) |
| 專案技能 | 已加入 Scrapling Official 0.5.1、Gradle Best Practices 1.0.1，以及可透過 ADB 收集手機日誌的診斷 Skill。Synaptic 1.2.0 專用 MCP 可查詢本專案。 | [PR #4](https://github.com/Supebuff/sb-extensions-source/pull/4) · [診斷操作](../.agents/skills/gateway-and-streaming-diagnostics/references/measurement.md) |

## 已驗證

| 類型 | 結果 |
| --- | --- |
| X1hub 16.6 建置與發布 | 43 項本機 JVM 測試通過。CI 通過 Android 建置、X1hub／共用網關／core 測試、固定簽名及套件庫發布。[發布 CI](https://github.com/Supebuff/sb-extensions-source/actions/runs/44331425133) |
| X1hub 16.6 手機 | 同一部 720p 影片，快取到期後開播取頁 1 次（7.00 秒），手動刷新詳情取頁 1 次（6.02 秒）。刷新後立即開播取頁 0 次。點擊到首幀由到期時的 **45.73 秒**降至立即播放的 **38.08 秒**；兩輪 MPV 開始載入至首幀均約 **38 秒**。 |
| 網關診斷 | 26 項網關離線測試通過，已用兩輪實站圖片與 1 KiB Range 樣本驗證快取分類、首塊及正常完成。其後也在手機上實際收集 ADB 與網關計時。[診斷 CI](https://github.com/Supebuff/sb-extensions-source/actions/runs/44318860686) |
| X1hub 16.5 手機基準 | 2026-11-18，手機透過 Wi-Fi 可存取網關。熱門與最新列表成功，10 筆縮圖網路請求均為 HTTP 200。內建 MPV 有 4 次有效首幀紀錄，約 **4.11 至 9.01 秒**。 |
| 16.5 同片 720p 對照 | 相隔約 18 秒重播。開播前取頁 **6.61 → 6.27 秒**，第一個影片 Range 首塊 **1.44 → 0.94 秒**，MPV 開始載入至首幀 **4.54 → 4.11 秒**。重播的第一個 Range 命中轉址快取。 |

16.5 與 16.6 使用不同影片樣本。16.6 的點擊到首幀使用手機時鐘，另以網關記錄確認取頁次數。[實作背景與歷史量測](EXTENSION_NOTES.md)

## 尚待確認

- **WebView 閃退。** Animetail 測試版在同一台手機及同一版 WebView 未觀察到閃退。AniZen 0.6.1 仍保留舊版閃退堆疊中的 `loadUrl()` 呼叫，待用同一來源與操作確認兩個宿主的差異。[AniZen 0.6.1](https://github.com/salmanbappi/AniZen/blob/v0.6.1/app/src/main/java/eu/kanade/presentation/webview/WebViewScreenContent.kt#L154-L173) · [Animetail 導覽回呼](https://github.com/Animetailapp/Animetail/blob/3b1014cf32b83b2c2d16e306e20ef8f8825baf21/app/src/main/java/eu/kanade/presentation/webview/WebViewScreenContent.kt#L173-L208)
- **部分影片開播慢。** 0.5.220 的同片樣本從 MPV 開始載入到首幀約 38–41 秒。待用 AniZen 0.6.1 和 Scrapling 0.5.2，以同一部影片、同一畫質重測。
- **持續使用。** 分頁、閒置後返回、快速捲動取消縮圖、換畫質、續播、下載、外部播放器與長時間播放仍待逐項確認。
- **連線失敗與切網路。** 16.6 首次載入最新列表曾出現 `IO_FAILED`，手動重試成功。根因仍待確認。手機切換網路或經私人 VPN 連網關仍待實測。
- **真實網站驗證。** 尚無本站提出 Cloudflare 挑戰且 Scrapling 自動解開的成功紀錄。

網關目前以手動方式啟動。測試時可依診斷 Skill 暫時開啟分段記錄，完成後恢復日常模式。服務金鑰、原始手機日誌及帶權杖的網址保留在倉庫外。[啟停與設定](../services/challenge-gateway/README.md#windows-執行)
