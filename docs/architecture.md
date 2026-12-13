# 工程结构

> 配套：[`requirements.md`](./requirements.md)（需求）、[`data-package.md`](./data-package.md)（数据包规范）、[`release.md`](./release.md)（真机测试）

## 模块

```
ever-day/
├─ core/     纯 JVM 模块：领域逻辑，无任何 Android 依赖，可脱离模拟器测试
└─ app/      Android 应用：Compose UI + Room 持久化 + 图片源 + 分享图，依赖 :core
```

依赖方向严格单向：`app → core`。`core` 不得反过来引用 Android API，否则单元测试就跑不起来。

持久化通过 `core` 里的 `RecordStore` 接口反转：`core` 只定义契约与打卡逻辑（`CheckInService`），`app` 提供 Room 实现（`RoomRecordStore`）。这样打卡规则可以用内存实现做纯 JVM 测试，Room 的映射另有 Robolectric 测试。

## core 里有什么

| 文件 | 职责 |
|-|-|
| `CheckInWindow.kt` | 窗口模型：开始/结束延迟、是否开放、窗口状态、仍可补签的日期 |
| `CheckInService.kt` | 打卡（`CheckInOutcome`）、补签候选、是否补签、打卡记录值查询 |
| `Seed.kt` | 相对日期数种子、splitmix64 哈希与确定性随机数 |
| `Record.kt` / `DataPackage.kt` | 记录与数据包的数据模型 |
| `PackageCodec.kt` | 数据包编解码与硬校验，以及用于比较的规范序列化 |
| `PackageTransferService.kt` | 导出数据包、导入合并、软校验告警 |
| `RecordMerge.kt` | 合并：并集、取较早时刻、幂等 |
| `StreakV1.kt` | 断连缓降（打卡记录值） |
| `ArtImageV1.kt` | 抽象图形：确定性几何抽象画，输出 ARGB 像素数组 |
| `QuotePickerV1.kt` | 每日一句话：按种子从冻结的句子库里抽取（返回句子与出处） |
| `ResetOffsetPlan.kt` → **已删除** | 旧的“预约生效”机制被窗口模型取代，改动立即生效 |
| `BackupReminder.kt` | 超过 30 天未导出的提醒措辞 |
| `RecordStore.kt` | 存储契约 + 内存实现（测试用） |

## app 里有什么

| 文件 | 职责 |
|-|-|
| `data/RecordEntity.kt` | Room 实体，主键 `(user, date)` |
| `data/RecordDao.kt` / `data/EverDayDatabase.kt` | DAO 与数据库，schema 导出到 `app/schemas/` |
| `data/RoomRecordStore.kt` | `RecordStore` 的 Room 实现 |
| `data/PackageFileIo.kt` | 通过 `contentResolver` 读写 `.everday` 文件 |
| `data/SettingsStore.kt` | 设备标识、开始/结束延迟、主题、图源集合、导入导出时间 |
| `data/QuoteRepository.kt` | 读取内嵌的句子库与生成清单（进程内只解析一次） |
| `image/DailyImageSources.kt` | **图片源**抽象与注册表（抽象图形 v1；必应/维基待接入） |
| `share/ShareCard.kt` | 用 Canvas 画 1080×1760 的分享图（含图片出处） |
| `share/GallerySaver.kt` | 写入系统相册（API 29+ 走分区存储） |
| `ui/ArtImageRenderer.kt` | 把像素数组转成 `ImageBitmap`，固定 1024 并缓存 |
| `ui/Quotes.kt` | 占位文案库（冻结后才成为 quote v1 的数据） |
| `AppContainer.kt` | 手写依赖容器，无 DI 框架 |
| `ui/TodayViewModel.kt` | 今日页：今天窗口状态、可补签日期、分享图、备份、图片加载 |
| `ui/HistoryViewModel.kt` | 历史页：任意一天的记录、记录值、图片与一句话、是否补签 |
| `ui/SettingsViewModel.kt` | 设置页：开始/结束延迟（立即生效）、图源集合、主题、数据 |
| `ui/screens/` | 三个页面与共用的图片/日期格式 |

## 图片源

`DailyImageSource` 是唯一的图片入口，`DailyImageSources` 是注册表（构造时注入 `Context` 与 HTTP 实现）：

```kotlin
interface DailyImageSource {
    val id: String            // 稳定 id，写进设置，永不修改
    val displayName: String   // “抽象图形 v1”“必应每日一图”“维基共享资源每日图片”
    val requiresNetwork: Boolean
    val deprecated: Boolean
    fun cached(date: LocalDate): ImageBitmap?          // 只读缓存，绝不联网
    suspend fun load(date: LocalDate): ImageBitmap?    // 可能联网，必须在 IO 线程
}
```

| 来源 | id | 接口 | 说明 |
|-|-|-|-|
| 抽象图形 v1 | `abstract-v1` | 本地算法 | 逐像素确定，固定 1024×1024 |
| 必应每日一图 | `bing-daily` | `HPImageArchive.aspx?n=8` | 一次取 8 天归档，按 `startdate` 精确匹配目标日期；匹配不到就是无图。**只有“今天”**在匹配不到时退回归档里最新一张（实测必应会滞后一天） |
| 维基共享资源每日图片 | `wikimedia-daily` | `feed/v1/wikipedia/en/featured/yyyy/MM/dd` | 任意历史日期，取 960px 缩略图 |

约定：

- 名称是**描述性的**，多套并行；废弃的来源保留并标注“已停用”。
- **可以同时启用多个**：设置里存的是 id 列表（`enabledImageSourceIds`），`resolveEnabled` 过滤未知 id、去重、按注册表顺序返回；空列表回退到默认图源。首页逐个加载并展示，分享图按“单图一行、多图两列”排布。
- HTTP 语义：**网络故障抛异常，只有 404/410 这类“对方明确说没有”才返回 null**。这样界面能区分“这一天没图”和“网络不好、请重试”——早期版本把两者都当成 null，断网时会误报“没有可用的图片”。
- 联网来源抓到后写入 `filesDir/daily-images/<id>/<yyyy-MM-dd>.img`，只在这一个地方缓存；不同图源互不干扰。
- 放 `filesDir` 而不是 `cacheDir`：系统清缓存后，必应只保留 8 天，历史图片就永久丢了。
- **每个图源上限 40 MB**（约 130 张）：写入后按文件名（即日期）从旧到新删除，直到不超限；出处文件一并计入与删除。
- **今日自动抓取，历史按需抓取**：今日页直接 `load`；历史页先 `cached`，没有就显示“加载当日图片”按钮，避免翻页把流量打光。
- HTTP 通过 `HttpFetcher` 接口注入，单元测试用假实现，不需要真的联网。
- 维基的缩略图是 960px，足够界面（历史页 240dp）与分享图（936px）使用，不下载几 MB 的原图。
- **出处标注**：`credit(date)` 返回作者/版权文本（必应取 `copyright`，维基拼 `artist · license`），与图片一起缓存到 `<date>.credit`，所以离线也能标注。分享图底部按字符折行画出“图片：<图源>（<出处>）；……”，过长的才截断。

## 打卡窗口

`CheckInWindow` 是唯一的时间口径，全部是纯函数：

```
窗口(d) = [d 00:00 + 开始延迟, d+1 00:00 + 结束延迟)
```

- 开始延迟 0–23，结束延迟 0–24，窗口长度 1–48 小时 → **相邻窗口可以重叠**。
- 因此“补签”没有单独机制：`openPastDates` 直接列出仍开放且未打卡的过去日期，今日页把它们渲染成按钮。
- 今天窗口可能还没开始（开始延迟较大时），界面显示“还没到打卡时间”而不是给一个点了会失败的按钮。
- 记录里仍保存 `resetOffsetMinutes`（= 当时的开始延迟），用于事后核对；导入时用它判断“打卡时刻是否早于该日窗口起点”。
- 旧的单偏移 + 预约机制（`ResetOffsetPlan`）已删除；两个延迟立即生效。

## 数据流

```
打卡/补签 ──► Room 记录 ──► 导出 .everday（备份）──► 换机导入恢复
     └──► 分享图（PNG）──► 系统相册 ──► 聊天软件
```

换机导入时有个容易漏的点：记录以 `deviceId` 归属，新机若继续用自己新生成的 id，导入回来的历史就查不到。因此导入前先判断本机是否为空，**空设备才继承备份里的 `deviceId`**（`SettingsStore.adoptDeviceId`，只接受合法格式），已有数据的设备保持自己的标识、只做合并。

## 句子库

数据来自 [一言 sentences-bundle](https://github.com/hitokoto-osc/sentences-bundle)（AGPL-3.0），**内嵌固定快照**，运行时不联网。

```
vendor/sentences-bundle/          # 浅克隆的上游副本，已 gitignore
tools/build_quotes.py             # 生成脚本（Python 3，无第三方依赖）
app/src/main/assets/quotes/
├── v0.json                       # 当前数据集：草稿快照（不保留）
└── manifest.json                 # 上游 commit、bundle 版本、条数、sha256、是否保留、过滤规则版本
```

数据集版本与算法版本分开：`QuoteRepository.DATASET` 决定读哪个文件（现在是 `v0`），`QuotePickerV1.VERSION` 是抽取算法的版本。v0 是草稿，换成正式的 `v1` 时新增 `v1.json`、改 `DATASET` 常量，然后可以删掉 v0。

重新生成：

```bash
git clone --depth 1 https://github.com/hitokoto-osc/sentences-bundle.git vendor/sentences-bundle
python tools/build_quotes.py
```

约定：

- 只取 a/b/c/d/i 五个分类；按“分类顺序 + id”输出，因此同样输入必然逐字节相同。
- 文本去重、跳过空句与超长句（>100 字）；`from` 含链接或超长则留空，句子本身保留。
- `generated_at` 取上游 commit 时间而不是当前时间，保证可复现。
- 资产是**冻结快照**：要更新内容就新增数据集版本并保留旧版；v0 是特例（草稿，正式发布前可丢弃）。
- 应用侧 `QuoteRepository` 解析后缓存；资产缺失或损坏时退化成一句中性文案，不崩溃。

## 图标

```
art/                             # 不参与构建，只作留档
├── generate_clock_icon.py       # 生成 SVG 的脚本（由 ChatGPT 编写）
├── clock-icon.svg               # 脚本产物，图标的设计源
└── clock-icon.png               # 1024px 预览图，仅用于文档
```

应用内的图标是手写 VectorDrawable，不由构建脚本生成：

- `drawable/ic_launcher_foreground.xml`：按 SVG 逐元素转写（表圈、12 个刻度、三支指针、中心圆点），用 `<group android:rotation>` 复现 SVG 的 `transform="rotate(...)"`；整体缩放到 **0.55**。注意前景层虽然是 108dp，系统只显示中间的 72dp，所以留白要按 72dp 算：表盘约 47dp，占可见区域 65%。
- `drawable/ic_launcher_background.xml`：纯白，与 SVG 背景一致。
- `drawable/launch_background.xml`：白底 + 居中图标，作为启动窗口背景。
- minSdk 26，只需 `mipmap-anydpi-v26` 的自适应图标，不需要位图兜底。

## 构建环境

| 项 | 值 | 说明 |
|-|-|-|
| JDK | 17 | AGP 8.6 要求 17–21；`:core` 与 `:app` 的字节码目标都是 17 |
| Gradle | 8.7（wrapper 已提交） | |
| AGP | 8.6.0 | |
| Kotlin | 1.9.0 / Compose 编译器 1.5.0 | 两者必须版本配对 |
| KSP | 1.9.0-1.0.13 | Room 注解处理，版本必须与 Kotlin 一致 |
| Room | 2.6.1 | schema 导出到 `app/schemas/`，需提交 |
| compileSdk / minSdk | 34 / 26 | `java.time` 需要 API 26+ |

调试签名用 `keystore/debug.keystore`（本地生成，已 gitignore）。

## 常用命令

```bash
./gradlew :core:test              # 纯 JVM 单元测试，不需要模拟器
./gradlew :app:testDebugUnitTest  # Robolectric：Room、设置、分享图
./gradlew :app:assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
```

沙箱/无人值守环境里构建时注意：

- `GRADLE_USER_HOME` 需要指向可写目录（本机用 `.gradle-user/`，已 gitignore）；
- Kotlin 编译守护进程无法创建 IPC 对象，已在 `gradle.properties` 设置 `kotlin.compiler.execution.strategy=in-process`，并关闭文件监听；
- Robolectric 需要可写的 `user.home` 放下载锁与 android-all 缓存，`app/build.gradle.kts` 已指向 `build/test-home/`（首次约 150 MB）。

## 发布构建

| 项 | 位置 |
|-|-|
| `versionCode` / `versionName` | `app/build.gradle.kts` 的 `defaultConfig`（当前 4 / 0.2.0） |
| 签名信息 | `keystore.properties`（不入库，模板见 `keystore.properties.example`） |
| R8 规则 | `app/proguard-rules.pro` |

```bash
./gradlew :app:assembleRelease
```

没有 `keystore.properties` 时产出 `app-release-unsigned.apk`。开启混淆与资源压缩后 release 的 dex 约 1.9 MB。

## 图源切换

设置页勾选**同时启用**的图源集合（写进 `SettingsStore.enabledImageSourceIds`，至少一个）。首页按启用顺序逐个加载并展示。

历史页顶部有一排 `FilterChip`，可以在**不改设置**的前提下临时换一个图源看某一天——这是「历史可回看」里“允许用户自由选择查看哪一种”的落地方式。切换后沿用同一套规则：先看缓存，联网图源的历史日期仍需手动点“加载当日图片”。

## 已知限制

- **R8 混淆后的行为未在真机验证**：出现找不到类的问题优先怀疑反射，补 keep 规则。
- 分享图写入相册在 Android 8–9 需要存储权限；若用户拒绝，仅提示、不重试。
- 联网图源受第三方站点可用性影响：必应只保留最近 8 天，维基的每日图片可回溯但依赖网络。
