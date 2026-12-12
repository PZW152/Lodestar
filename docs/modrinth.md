**Performance and bug fixes for every layer of Minecraft 26.4, with results identical to vanilla.**

Lodestar works through the whole game: server ticks, chunk generation and saving, terrain meshing, per-frame drawing, GPU presentation, input, and the GUI. Every change is written against the 26.4 source, and every shortcut that can be checked automatically is compared against the vanilla algorithm call by call in a verification mode (`-Pverify`), with zero mismatches across hundreds of millions of checks. It also adds a small set of vanilla-style conveniences. Each feature can be switched off on its own.

**Requirements:** Minecraft 26.4, Fabric Loader 0.20.1+, Java 25. Fabric API is **not** needed.

> ⚠️ **Convert your worlds back before removing Lodestar.** Lodestar stores chunks in its own compressed region format (`.zr`, 34% smaller), which vanilla cannot read. Before removing the mod, set `world.region_format=false` in `config/lodestar.properties` and open each world once: every `.zr` file converts back to vanilla `.mca`. Existing worlds convert to the new format automatically the first time you open them.

## Results

Same machine (RTX 5070 Laptop, 20 threads, Vulkan), vanilla and Lodestar run back to back.

| Scenario | Vanilla | Lodestar |
|---|---|---|
| Max settings, flying at 20 blocks/s into new terrain: avg FPS (1% low) | 59–327 (29–111) | **564 (175)** |
| Frames over 33 ms while flying (out of 10,000) | 7–2,677 | **4–9** |
| 600 mobs, average server tick time | 12.97 ms | **9.14 ms** |
| 8,000 TNT chain explosion, total server time | 19.1 s | **5.4 s** |
| Generating 6,400 new chunks | 24.1 s | **15.9 s** |
| Opening a world with 7,056 force-loaded chunks | 194 s | **1.7 s** |
| Autosave stall | 356–740 ms | **40–55 ms** |
| World save size | 75.5 MB | **50.1 MB** |
| "Save and Quit" freeze | 2,679 ms | **5 ms** |

Against the full performance set of Fabulously Optimized (Sodium, Lithium, Entity Culling, ImmediatelyFast, FerriteCore and others), Lodestar matched or beat it on server tick time, memory and world loading, and flew far ahead at max settings, but was still slower on low-settings scenes with many entities. Sodium replaces vanilla's terrain renderer; Lodestar keeps vanilla's renderer and makes each stage faster or spreads it across CPU cores.

## What it does

- **Server ticks:** random ticks skip sections and blocks that cannot tick, the ticking-chunk list is cached, explosions are computed on all cores, collision gathering and entity lookups are rewritten, and villager brains and pathfinding allocate far less.
- **Worlds and saving:** feature generation runs in parallel (+52% generation speed), chunk loading is no longer capped at single-thread speed, compression moves off the IO thread (full saves 5–7× faster), autosaves are spread over later ticks, and a new zstd region format with a trained dictionary makes saves 34% smaller.
- **Terrain meshing:** biome blending computes a whole 16×16 layer at once (it was 43% of mesh time at 15×15 blend), block reads use a decoded array, and the smooth-lighting cache grows from 100 to 4,096 entries.
- **Every frame:** the terrain draw list is built on all cores and reuses last frame's objects (render-thread allocation 501 → 82 KB per frame), draw commands are written to the GPU in parallel, entities behind walls are culled using background ray casts, and large particle batches are prepared in parallel.
- **Presentation and input:** the frame limiter no longer gets stuck at 30 FPS on Windows, a frame-tearing race in the Vulkan/DXGI path is fixed, V-Sync latency is reduced, the Vulkan pipeline cache is kept on disk, IME composition no longer leaks Enter/Backspace/Esc into the game, and 8000 Hz mice are handled without flooding the event queue.
- **GUI:** an O(n²) overlap check run for every GUI element is replaced with per-layer bounds.
- **Bug fixes:** 20+ Mojira bugs, including MC-206922 (lightning burning the drops it just created), MC-93018 (wolves that fall in love but can never breed), MC-46766, MC-176559, MC-143474, MC-88371 and more. Telemetry is turned off.
- **Vanilla-style extras:** dynamic lights from held and dropped light sources and burning mobs, a zoom key, saturation shown on the hunger bar, food values, durability readouts and warnings, horse stats, compass and clock readouts, death coordinates, hunger and XP bars while riding, fast leaf decay, and a 1,000-line chat history.

Full feature list, every config key, measurements and verification counts: [GitHub README](https://github.com/PZW152/Lodestar#readme) (Traditional Chinese).

Formerly named **Zenith**. Upgrading from Zenith keeps your settings and worlds as they are.

---

## 繁體中文

**Minecraft 26.4 的全面效能最佳化與錯誤修復，結果與原版相同。**

Lodestar（北辰）從遊戲的每一層下手：伺服器每刻的計算、區塊生成與存檔、地形網格建構、每幀的繪製、GPU 呈現、輸入法與滑鼠、介面。每一項改動都對照 26.4 原始碼撰寫，能自動比對的捷徑都在 `-Pverify` 模式下與原版演算法逐次比對，數億次比對 0 不一致。另附一組像原版本來就該有的便利功能。每一項都能單獨關閉。

**需求：** Minecraft 26.4、Fabric Loader 0.20.1 以上、Java 25。**不需要** Fabric API。

> ⚠️ **移除前要先轉回原版存檔格式。** Lodestar 用自己的壓縮區域檔（`.zr`，小 34%）儲存區塊，原版讀不懂。移除模組前，把 `config/lodestar.properties` 的 `world.region_format` 改成 `false`，每個世界用 Lodestar 開一次，所有 `.zr` 會自動轉回原版的 `.mca`。舊世界第一次開啟時會自動轉成新格式。

### 實測

| 情境 | 原版 | Lodestar |
|---|---|---|
| 畫質全開、以 20 格／秒向新區域飛行：平均 FPS（1% low） | 59～327（29～111） | **564（175）** |
| 飛行時超過 33 ms 的幀（10,000 幀中） | 7～2,677 | **4～9** |
| 600 隻生物，伺服器平均每刻耗時 | 12.97 ms | **9.14 ms** |
| 8,000 顆 TNT 連鎖爆炸，伺服器總耗時 | 19.1 秒 | **5.4 秒** |
| 生成 6,400 個新區塊 | 24.1 秒 | **15.9 秒** |
| 開啟有 7,056 個強制載入區塊的世界 | 194 秒 | **1.7 秒** |
| 自動存檔卡頓 | 356～740 ms | **40～55 ms** |
| 存檔大小 | 75.5 MB | **50.1 MB** |
| 「儲存並離開」卡住畫面 | 2,679 ms | **5 ms** |

和 Fabulously Optimized 的全部效能模組（Sodium、Lithium、Entity Culling、ImmediatelyFast、FerriteCore 等）正面比較：伺服器每刻耗時、記憶體與進入世界追平或勝出，畫質全開飛行大幅領先；低畫質、大量實體的場景仍輸給 Sodium。

### 內容

- **伺服器每刻**：隨機刻跳過不會生長的區段與方塊、快取要刻的區塊清單、爆炸用所有核心計算、碰撞與實體查詢改寫、村民 AI 與尋路少配置大量物件。
- **世界與存檔**：地物生成平行化（生成 +52%）、區塊載入不再被限制在單執行緒速度、壓縮移出 IO 執行緒（完整存檔快 5～7 倍）、自動存檔分散到之後的每刻、新的 zstd 區域檔格式讓存檔小 34%。
- **地形網格**：生物群系混合整層一次算完、讀方塊改讀陣列、平滑光照快取從 100 格擴到 4,096 格。
- **每幀**：地形繪製清單由所有核心建立並沿用上一幀的物件（渲染執行緒配置 501 → 82 KB／幀）、繪製指令平行寫入 GPU、牆後的實體以背景射線剔除、大量粒子平行準備。
- **呈現與輸入**：修正 Windows 上幀率限制器卡 30 FPS、修正 Vulkan／DXGI 畫面撕裂競態、降低垂直同步延遲、Vulkan 管線快取存到硬碟、中文輸入法組字時 Enter／Backspace／Esc 不再漏進遊戲、8000 Hz 滑鼠不再塞爆事件佇列。
- **介面**：把每個介面元素都要做的 O(n²) 重疊檢查改成每層外框判斷。
- **錯誤修復**：20 多個 Mojira 錯誤，包括 MC-206922（閃電燒掉自己剛造成的掉落物）、MC-93018（野狼會冒愛心卻永遠不能繁殖）等；關閉遙測。
- **原版風味功能**：手持與掉落的發光物品、著火生物的動態光源、縮放鍵、飢餓條上的飽和度、食物數值、耐久度顯示與提醒、馬匹屬性、指南針與時鐘讀數、死亡座標、騎乘時保留飢餓與經驗條、樹葉快速凋落、1,000 則聊天記錄。

完整功能、所有設定鍵、量測與比對次數見 [GitHub README](https://github.com/PZW152/Lodestar#readme)。

本模組原名 **Zenith**，從舊版升級時設定與存檔都會沿用。
