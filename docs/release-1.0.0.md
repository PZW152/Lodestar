**Lodestar 1.0.0**: the first stable release.

### New
- **In-game settings.** Options → **Lodestar...** lists all 70 features in 12 groups, each with a description on hover. Changes are saved at once and apply after a restart. No Mod Menu or Fabric API needed.
- **Works with Lithium, Sodium and the rest of the Fabulously Optimized set.** Tested alone and all together (65 mods) with no mixin failures. With Lithium installed, Lodestar hands its 5 overlapping server features to Lithium automatically.
- **Crash reports name Lodestar.** A `Lodestar:` line lists the version and every disabled or handed-over feature.
- Translations moved to standard language files (English, Traditional Chinese, Simplified Chinese; Hong Kong and Macau use Traditional).

### Changed
- **The compact `.zr` save format is now opt-in.** Vanilla cannot read it, so a player who removed the mod without converting back would see terrain regenerated. New installs start with it off. If you already use it, your setting is kept.

### Fixed
- Turning off `ai.pathtype` alone crashed villagers' pathfinding (`ai.path_neighbors` relied on its cache). It now computes the path type directly when that cache is off.

---

**Lodestar 1.0.0**：第一個正式版。

### 新增
- **遊戲內設定畫面。**「選項」→「**Lodestar...**」分 12 組列出全部 70 項功能，滑鼠移上去有說明；變更立即儲存、重新啟動後生效。不需要 Mod Menu 或 Fabric API。
- **可以和 Lithium、Sodium 以及 Fabulously Optimized 其他效能模組一起裝。** 逐一與全部一起（65 個模組）測試，沒有任何 Mixin 失敗。裝了 Lithium 時，Lodestar 會把 5 項重疊的伺服器功能自動交給 Lithium。
- **當機報告會標出 Lodestar。** 多一行 `Lodestar:`，列出版本與所有被關閉或交出去的功能。
- 翻譯改成標準語言檔（英文、繁體中文、簡體中文；香港、澳門使用繁體）。

### 變更
- **精簡存檔格式 `.zr` 改為預設關閉。** 原版讀不懂這個格式，沒轉回就移除模組的玩家會看到地形被重新生成。新安裝預設關閉；已經在用的人設定照舊保留。

### 修復
- 單獨關閉 `ai.pathtype` 會讓村民尋路當機（`ai.path_neighbors` 依賴它的快取），現在快取關閉時會直接計算。
