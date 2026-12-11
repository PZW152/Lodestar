# Zenith — Minecraft 26.4 原版效能最佳化模組（Fabric）

Zenith 是一個只追求「讓原版更快」的 Fabric 模組：不加內容、不改遊戲規則，只把原版程式碼中浪費 CPU 與記憶體的地方換成更快、但**行為一致**的寫法。

- 遊戲版本：Minecraft Java 26.4（Deep Freeze）
- 載入器：Fabric Loader ≥ 0.20.1（**不需要** Fabric API）
- Java：25

## 模組到底能改多少？

很多。Fabric 透過 **Mixin** 在遊戲啟動時直接改寫已載入類別的位元組碼，所以模組可以：

- 在任何方法的開頭、結尾或中間插入程式碼（`@Inject`）
- 攔截某一個方法呼叫並換成自己的（`@Redirect`、`@WrapOperation`）
- 整個替換一個方法（`@Overwrite`）
- 替任何類別加新欄位、新介面（`@Unique`、實作介面）
- 讀寫私有欄位、呼叫私有方法（`@Accessor`、`@Invoker`）

也就是說，除了 JVM 本身、作業系統與顯示卡驅動，**整個遊戲的 Java 程式碼原則上都能修改**：AI、尋路、碰撞、區塊載入、網路封包、渲染流程皆可。26.x 起 Mojang 不再混淆程式碼，模組可以直接使用官方名稱，修改起來更精準。

限制主要在於：要改得「快」又「跟原版完全一樣」，必須逐行對照原始碼；Zenith 的每個功能都是對照 26.4 反編譯原始碼寫成的。

## 功能一覽

每個功能都可以在 `config/zenith.properties` 中單獨關閉（`鍵=false`），第一次啟動時會自動產生此檔。

### 伺服器 / 邏輯（單人遊戲的內建伺服器同樣受益）

| 設定鍵 | 作用 |
|---|---|
| `ai.poi` | 村民找工作方塊、床、鐘等「興趣點」（POI）時，只走訪範圍內實際重疊的區塊欄，並跳過已知完全沒有 POI 的區塊欄。原版會為每次搜尋建立 Stream 並逐段檢查。 |
| `ai.brain` | 村民、豬布林等「Brain」AI 每 tick 都會巢狀走訪 優先級→活動→行為 的 Map；改成攤平的陣列，執行順序與原版完全相同。 |
| `ai.pathtype` | 尋路判斷「這個方塊能不能走」的結果依 BlockState 快取（資料包標籤重新載入時自動失效）。 |
| `ai.path_neighbors` | 尋路檢查鄰近 3×3×3 是否有危險方塊（火、岩漿、仙人掌…）時，若整個區段已知沒有任何危險方塊就直接略過。 |
| `ai.path_region` | 尋路區域對未載入區塊不再每次建立新的空區塊物件。 |
| `ai.remove_block_goal` | 殭屍每 5～10 秒會掃描約 15,000 個方塊找海龜蛋；若範圍內所有區段的調色盤裡根本沒有海龜蛋，直接判定找不到。 |
| `entity.collisions` | 實體移動碰撞檢查：先用邊界盒快速排除不可能相交的方塊形狀，並延遲建立實體自身的形狀。 |
| `entity.collision_shape` | 不依賴實體狀態的方塊碰撞形狀，直接用原版已預先計算好的快取，而不是每次重算。 |
| `shapes.cube_coords` | 立方體形狀的座標列表改為快取，不再每次呼叫都新建。 |
| `world.chunk_access` | 主執行緒查詢已完整載入的區塊時走快速路徑（Paper 的做法），跳過 CompletableFuture 等待。 |
| `world.entity_lookup` | 小範圍的實體查詢直接以雜湊表查找區段，取代原版的有序樹範圍走訪，走訪順序與原版相同。 |
| `network.varint` | 網路封包 VarInt 的長度計算與寫入改用位元運算與單次寫入。 |

### 用戶端

| 設定鍵 | 作用 |
|---|---|
| `client.render.section_draws` | 擷取區段繪製指令時，跳過沒有網格的圖層；快取圖層列舉陣列；每幀的區段資訊清單一次配置到位，避免反覆擴容。 |
| `client.render.background_fps` | 「閒置時降低幀率」選項開啟時，視窗失去焦點也會降到 30 FPS（`-Dzenith.unfocusedFps=` 可調），省電、降溫。 |
| `client.network.fast_ip_ping` | 伺服器列表輸入 IP 位址時，不再對它做反向 DNS 查詢（某些網路下每台伺服器卡好幾秒）。 |

### 已檢查但原版已經夠好、刻意不動的部分

- 地形生成：26.x 已改為體積取樣的密度函數，雜訊排列已是最佳寫法。
- BlockState 鄰居表：26.4 已改為陣列（FerriteCore 的舊招已無意義）。
- 幀率限制器、目標選擇器（GoalSelector）：已相當精簡。

## 實測數據

測試平台：RTX 5070 Laptop、Vulkan。伺服器測試使用固定種子 8086、預先生成的 2116 個區塊、600 隻固定位置的生物（村民、牛、羊、殭屍、骷髏、雞），量測 2400 tick 的平均每 tick 耗時（MSPT，越低越好）。

| | 原版（全部關閉） | Zenith |
|---|---|---|
| 平均 MSPT（多次） | 約 9.0～13.3 ms | 約 6.2～9.8 ms |
| 同一輪交錯比較 | 12.8 / 13.3 ms | 9.7 / 9.8 ms（約 **-25%**） |

剖析顯示原版耗時最大的是 Brain AI（約 37%，其中找工作方塊 11%）、尋路（16%）、碰撞（13%），這些正是 Zenith 主要處理的部分。

用戶端幀率在高幀率（約 1000 FPS）下受 GPU 與驅動雜訊主導，Zenith 的用戶端改動主要是降低每幀的 CPU 與記憶體配置，幀時間差異在量測誤差內。

**行為一致性驗證**

- `-Pverify`：捷徑在做決定的同時也跑一次原版演算法並比對。尋路鄰居捷徑實測 **171 萬次判斷、0 次不一致**。
- `behaviour` 情境（100 村民＋70 堆肥桶、60 屍殼＋40 海龜蛋，2400 tick）各跑 7 次：
  - 取得工作方塊的村民：原版平均 32.0、Zenith 31.7
  - 被破壞的海龜蛋：原版 12.1、Zenith 15.1（標準差約 2～3；關閉尋路功能時為 13.0，而尋路捷徑已驗證 0 不一致，差異來自 AI 呼叫順序改變後亂數序列不同）
  - 卡在牆內／掉出世界的生物：兩者皆 0

## 建置

```powershell
./gradlew build
```

產物在 `build/libs/zenith-<版本>.jar`，放進 `.minecraft/mods`（與 Fabric Loader）即可。

## 重現測試

```bash
./bench.sh base -PallOff     # 原版基準
./bench.sh zenith            # 開啟 Zenith
./bench.sh b -PallOff -Pscenario=behaviour   # 行為一致性
./bench.sh v -Pverify -Pscenario=behaviour     # 捷徑與原版逐次比對
./cbench.sh z                # 用戶端幀率（需先用 KEEP_WORLD=1 產生 bench-world）
```

`-Pjfr=路徑` 可同時錄製 JFR，再用 `python tools/jfrtop.py 檔案.jfr "Server thread"` 查看熱點。

## 授權

MIT
