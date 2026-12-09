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
| `DayWindow.kt` | 归属日期、窗口起点、**补签截止时刻**（窗口 + 24h） |
| `CheckInService.kt` | 打卡与补签（`CheckInOutcome`）、可补签日期的判断、打卡记录值查询 |
| `Seed.kt` | 相对日期数种子、splitmix64 哈希与确定性随机数 |
| `Record.kt` / `DataPackage.kt` | 记录与数据包的数据模型 |
| `PackageCodec.kt` | 数据包编解码与硬校验，以及用于比较的规范序列化 |
| `PackageTransferService.kt` | 导出数据包、导入合并、软校验告警 |
| `RecordMerge.kt` | 合并：并集、取较早时刻、幂等 |
| `StreakV1.kt` | 断连缓降（打卡记录值） |
| `ArtImageV1.kt` | 抽象图形：确定性几何抽象画，输出 ARGB 像素数组 |
| `QuotePickerV1.kt` | 每日一句话：按种子抽取 |
| `ResetOffsetPlan.kt` | 重置时间改动的生效时刻（下一个窗口） |
| `BackupReminder.kt` | 超过 30 天未导出的提醒措辞 |
| `RecordStore.kt` | 存储契约 + 内存实现（测试用） |

## app 里有什么

| 文件 | 职责 |
|-|-|
| `data/RecordEntity.kt` | Room 实体，主键 `(user, date)` |
| `data/RecordDao.kt` / `data/EverDayDatabase.kt` | DAO 与数据库，schema 导出到 `app/schemas/` |
| `data/RoomRecordStore.kt` | `RecordStore` 的 Room 实现 |
| `data/PackageFileIo.kt` | 通过 `contentResolver` 读写 `.everday` 文件 |
| `data/SettingsStore.kt` | 设备标识、重置偏移（含待生效）、主题、图片源、导入导出时间 |
| `image/DailyImageSources.kt` | **图片源**抽象与注册表（抽象图形 v1；必应/维基待接入） |
| `share/ShareCard.kt` | 用 Canvas 画 1080×1440 的分享图 |
| `share/GallerySaver.kt` | 写入系统相册（API 29+ 走分区存储） |
| `ui/ArtImageRenderer.kt` | 把像素数组转成 `ImageBitmap`，固定 1024 并缓存 |
| `ui/Quotes.kt` | 占位文案库（冻结后才成为 quote v1 的数据） |
| `AppContainer.kt` | 手写依赖容器，无 DI 框架 |
| `ui/TodayViewModel.kt` | 今日页：归属日期、打卡/补签、分享图、备份、图片加载 |
| `ui/HistoryViewModel.kt` | 历史页：任意一天的记录、记录值、图片与一句话 |
| `ui/SettingsViewModel.kt` | 设置页：重置时间（含取消预约）、图片源、主题、数据 |
| `ui/screens/` | 三个页面与共用的图片/日期格式 |

## 图片源

`DailyImageSource` 是唯一的图片入口，`DailyImageSources.all` 是注册表：

```kotlin
interface DailyImageSource {
    val id: String            // 稳定 id，写进设置，永不修改
    val displayName: String   // 例如“抽象图形 v1”“必应每日一图”
    val requiresNetwork: Boolean
    val deprecated: Boolean
    suspend fun load(date: LocalDate, seed: Long): ImageBitmap?
}
```

约定：

- 名称是**描述性的**，不是递增版本号；多套并行存在。
- 废弃的来源保留在列表里并标注“已停用”，不删除代码也不删数据。
- 联网来源必须在 IO 线程调用，抓到的图片缓存到本机；今日可自动抓，历史按需抓。
- 本地来源必须逐像素确定：`ArtImageRenderer` 固定以 1024×1024 生成，再交给 Compose 缩放。**不能**按屏幕尺寸生成——噪点依赖像素坐标，尺寸一变换，不同设备的图片就不一致了。

## 数据流

```
打卡/补签 ──► Room 记录 ──► 导出 .everday（备份）──► 换机导入恢复
     └──► 分享图（PNG）──► 系统相册 ──► 聊天软件
```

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

## 尚未实现

- **联网图片源**（必应每日一图、维基共享资源每日图片）：`DailyImageSource` 接口与设置里的选择已经就绪，具体抓取与缓存待接入。
- 历史页对联网图源的“按需加载”交互（加载中/失败/重试）。
- 图片源切换后，历史页的图片缓存隔离（按 `图源 id + 日期` 分目录）。
- 版本切换界面（需求 §5.5 待定）。

## 已知限制

- **R8 混淆后的行为未在真机验证**：出现找不到类的问题优先怀疑反射，补 keep 规则。
- 分享图写入相册在 Android 8–9 需要存储权限；若用户拒绝，仅提示、不重试。
- 联网图源受第三方站点可用性影响：必应只保留最近 8 天，维基的每日图片可回溯但依赖网络。
