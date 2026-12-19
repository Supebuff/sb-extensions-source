# 專案現況

最後核對於 **2026-12-01（Asia/Taipei）**。X1hub 16.7 已完成固定簽名及發布，Windows 網關健康檢查成功。手機環境依使用者回報，最新 ADB 安裝版本核對及首幀量測來自 2026-11-18。

## 2026-12-19 上游更新檢查

- [公開索引](https://github.com/Supebuff/sb-extensions-source/blob/repo/index.min.json)仍是 **X1hub 16.7／木瓜 16.6**；本次未重新核對手機安裝版本。
- [上游比較](https://github.com/Supebuff/sb-extensions-source/compare/dev...salmanbappi:master)：以 fork `46d2baef` 與上游 `de5ee2db` 預演合併，雙方各有 66／218 個獨有提交。七個衝突涉及 CI、README、忽略規則以及 URL 工具與對應測試。
- 上游整合尚未完成。正式分支、發佈索引與簽名未變更；合併前先驗證固定簽名與發佈流程、兩個模組的建置，以及 Animiru／Animetail 手機實測。

## 目前方向

- 以實體手機上的 **Animiru／Animetail** 為主要相容與測試目標。Animetail 已回報 WebView 正常；Animiru 的實際建置版本待補。
- **手機直連優先，Scrapling 作為直連失敗時的備援。** 沿用既有服務位址與金鑰，位址留空可停用備援。
- AniZen 的 WebView 閃退議題暫時擱置，虛擬手機測試亦暫緩。

## 已發布與目前環境

| 項目 | 現況 | 證據／入口 |
| --- | --- | --- |
| 實體手機 | Samsung **SM-S9360**（`pa2q`／`pa2qzhx`），Android **16**（SDK 36，`BP4A.251205.006.S9360ZHSDCZH1`）。 | 使用者回報 |
| AniZen | **0.6.1**（版號代碼 724，`4b73584c9`，建置於 2026-11-27 18:35:56 UTC）。 | [AniZen 0.6.1](https://github.com/salmanbappi/AniZen/releases/tag/v0.6.1) |
| Animetail 測試版 | **0.21.2.0-10009**（版號代碼 144，`3b1014cf3`）。使用者回報這次操作 WebView 時未出現閃退。 | [Animetail 建置提交](https://github.com/Animetailapp/Animetail/commit/3b1014cf32b83b2c2d16e306e20ef8f8825baf21) |
| WebView 與播放器 | Android System WebView **157.0.8103.50**。MPV `6764488`、libplacebo `v7.349.0`、FFmpeg `n7.1`。 | 使用者回報 |
| X1hub | **16.7**（版號代碼 7）已發布。列表、詳情、縮圖及開播前媒體解析優先直連，失敗時使用已設定的 Scrapling 備援。手機最近一次 ADB 版本核對為 16.6，16.7 待實機驗證。 | [APK](https://raw.githubusercontent.com/Supebuff/sb-extensions-source/repo/apk/aniyomi-all.x1hub-v16.7-release.apk) · [發布 CI](https://github.com/Supebuff/sb-extensions-source/actions/runs/46561057762) · [來源說明](../src/all/x1hub/README.md) |
| 木瓜 | 套件庫發布 **16.6**。 | [來源說明](../src/zh/mugua/README.md) |
| Scrapling 網關 | Windows 使用 **Scrapling 0.5.2**。本次電腦端 `/healthz` 回傳 `status: ok`、`api: 1`。 | [網關操作說明](../services/challenge-gateway/README.md) |
| 共用 Kotlin 用戶端 | X1hub 已接入頁面、圖片票證與 MP4 票證。其他來源尚未接入。 | [共用模組](../lib/challenge-gateway/) |
| 專案技能 | 已加入 Scrapling Official 0.5.1、Gradle Best Practices 1.0.1，以及可透過 ADB 收集手機日誌的診斷 Skill。Synaptic 1.2.0 專用 MCP 可查詢本專案。 | [PR #4](https://github.com/Supebuff/sb-extensions-source/pull/4) · [診斷操作](../.agents/skills/gateway-and-streaming-diagnostics/references/measurement.md) |

## 已驗證

| 類型 | 結果 |
| --- | --- |
| X1hub 16.7 建置與發布 | 58 項本機離線 JVM 測試通過，1 項需手動啟用的實站測試略過。CI 通過 Android 建置、X1hub／共用網關／core 測試、固定簽名及套件庫發布。索引確認版號 16.7／代碼 7，APK 下載檢查 HTTP 200。[發布 CI](https://github.com/Supebuff/sb-extensions-source/actions/runs/46561057762) · [PR #11](https://github.com/Supebuff/sb-extensions-source/pull/11) · [PR #12](https://github.com/Supebuff/sb-extensions-source/pull/12) |
| Scrapling 0.5.2 | 26 項網關離線測試及 Chrome 會話啟動通過。2026-11-30 電腦實站抽查取得最新列表、2 張縮圖及影片起始／位移後各 1 KiB（HTTP 206）。2026-12-01 再次確認健康狀態。[升級紀錄](EXTENSION_NOTES.md#2026-11-30-scrapling-052) |
| X1hub 16.6 手機 | 同一部 720p 影片，快取到期後開播取頁 1 次（7.00 秒），手動刷新詳情取頁 1 次（6.02 秒）。刷新後立即開播取頁 0 次。點擊到首幀由到期時的 **45.73 秒**降至立即播放的 **38.08 秒**；兩輪 MPV 開始載入至首幀均約 **38 秒**。 |
| 網關診斷 | 26 項網關離線測試通過，已用兩輪實站圖片與 1 KiB Range 樣本驗證快取分類、首塊及正常完成。其後也在手機上實際收集 ADB 與網關計時。[診斷 CI](https://github.com/Supebuff/sb-extensions-source/actions/runs/44318860686) |
| X1hub 16.5 手機基準 | 2026-11-18，手機透過 Wi-Fi 可存取網關。熱門與最新列表成功，10 筆縮圖網路請求均為 HTTP 200。內建 MPV 有 4 次有效首幀紀錄，約 **4.11 至 9.01 秒**。 |
| 16.5 同片 720p 對照 | 相隔約 18 秒重播。開播前取頁 **6.61 → 6.27 秒**，第一個影片 Range 首塊 **1.44 → 0.94 秒**，MPV 開始載入至首幀 **4.54 → 4.11 秒**。重播的第一個 Range 命中轉址快取。 |

16.5 與 16.6 使用不同影片樣本。16.6 的點擊到首幀使用手機時鐘，另以網關記錄確認取頁次數。[實作背景與歷史量測](EXTENSION_NOTES.md)

## 待辦事項

按目前需要確認的順序安排，尚未完成的項目保持未勾選。

1. [ ] **確認手機安裝與基本功能。** 核對 X1hub 16.7、Animiru／Animetail 實際版本，重新整理列表及詳情。確認熱門、最新、搜尋、分頁、縮圖及畫質選擇。
2. [ ] **驗證直連優先。** 在同一個 App 直連正常時，比對已設定備援與服務位址留空的表現，並確認電腦網關離線時直連功能仍可用。
3. [ ] **驗證自動備援。** 在可重現的直連連線或驗證失敗情況，確認列表、詳情、單張縮圖和 MP4 入口探測能接續使用網關。測試網關離線、錯誤金鑰、404、429／冷卻及使用者取消時的結果。
4. [ ] **量測縮圖與開播速度。** 固定同一 App、同一部影片、同一畫質及網路，記錄首張／首屏縮圖、點擊到首幀及 MPV 載入到首幀，並記錄實際使用直連或備援。舊版 AniZen 的 38–41 秒保留作歷史樣本。
5. [ ] **回歸持續使用。** 快速捲動與離開頁面後的取消、閒置後返回、換畫質、拖曳、續播、下載、外部播放器及長時間播放。
6. [ ] **重測網路切換與偶發連線失敗。** Wi-Fi／行動數據切換、私人 VPN 可達性及 `IO_FAILED`。16.6 曾有手動重試恢復的紀錄，根因待確認。
7. [ ] **確認實際機器人驗證的備援能力。** 取得網站真正提出 Cloudflare 挑戰、Scrapling 自動處理後恢復內容的紀錄。

自動備援涵蓋插件取頁、縮圖及開播前解析。影片交付播放器後的串流中斷由 App 處理。使用者已回報直連感覺較快，目前仍缺同 App、同片的正式對照。

網關目前以手動方式啟動。測試時可依診斷 Skill 暫時開啟分段記錄，完成後恢復日常模式。服務金鑰、原始手機日誌及帶權杖的網址保留在倉庫外。[啟停與設定](../services/challenge-gateway/README.md#windows-執行)
