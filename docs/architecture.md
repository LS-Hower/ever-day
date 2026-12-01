# 工程结构

> 配套：[`requirements.md`](./requirements.md)（需求）、[`data-package.md`](./data-package.md)（数据包规范）

## 模块

```
ever-day/
├─ core/     纯 JVM 模块：领域逻辑，无任何 Android 依赖，可脱离模拟器测试
└─ app/      Android 应用：Compose UI + Room 持久化，依赖 :core
```

依赖方向严格单向：`app → core`。`core` 不得反过来引用 Android API，否则单元测试就跑不起来。

持久化通过 `core` 里的 `RecordStore` 接口反转：`core` 只定义契约与打卡逻辑（`CheckInService`），`app` 提供 Room 实现（`RoomRecordStore`）。这样打卡规则可以用内存实现做纯 JVM 测试，Room 的映射另有 Robolectric 测试。

### core 里有什么

| 文件 | 职责 |
|-|-|
| `DayWindow.kt` | 归属日期计算：`[d 00:00+offset, d+1 00:00+offset)` |
| `Seed.kt` | 相对日期数种子、splitmix64 哈希与确定性随机数 |
| `Record.kt` / `DataPackage.kt` | 记录与数据包的数据模型 |
| `PackageCodec.kt` | 数据包编解码与硬校验（规范 §7.1），以及用于比较的规范序列化 |
| `RecordMerge.kt` | 导入合并：并集、取较早时刻、幂等 |
| `StreakV1.kt` | 断连缓降 v1（打卡记录值） |
| `ArtImageV1.kt` | 每日图片 v1：抽象画，返回 ARGB 像素数组 |
| `QuotePickerV1.kt` | 每日一句话 v1：按种子抽取 |
| `RecordStore.kt` | 存储契约 + 内存实现（测试用） |
| `CheckInService.kt` | 打卡写入（幂等）、打卡记录值查询 |
| `PackageTransferService.kt` | 导出数据包、导入合并、软校验告警（规范 §7.2） |

### app 里有什么

| 文件 | 职责 |
|-|-|
| `data/RecordEntity.kt` | Room 实体，主键 `(user, date)`，以及到 `Record` 的映射 |
| `data/RecordDao.kt` | 阻塞式 DAO（调用方负责切到 IO 线程） |
| `data/EverDayDatabase.kt` | Room 数据库，导出 schema 到 `app/schemas/` |
| `data/RoomRecordStore.kt` | `RecordStore` 的 Room 实现 |
| `data/SettingsStore.kt` | SharedPreferences：设备标识、重置偏移、对方设备标识、导入导出时间 |
| `data/PackageFileIo.kt` | 通过 `contentResolver` 读写 `.everday` 文件 |
| `ui/ArtImageRenderer.kt` | 把像素数组渲染成 `ImageBitmap`；固定 1024 尺寸并按种子缓存 |
| `ui/Quotes.kt` | 占位文案库（按版本冻结后才会成为 quote v1 的数据） |
| `AppContainer.kt` | 手写依赖容器，无 DI 框架 |
| `ui/Theme.kt` | 预设主题色与 `EverDayTheme` |
| `ui/TodayViewModel.kt` | 今日页状态：归属日期、种子、打卡状态、打卡记录值、对方状态、图片、导入导出结果 |
| `ui/HistoryViewModel.kt` | 历史页状态：任意一天的打卡情况、当日打卡记录值、图片与一句话 |
| `ui/SettingsViewModel.kt` | 设置页状态：重置时间（含待生效值）、主题、设备、导入导出时间 |
| `ui/PairingViewModel.kt` | 配对页状态：本机配对码、二维码、对方设备标识 |
| `ui/QrCode.kt` | 用 zxing 把配对身份编码成二维码位图 |
| `ui/screens/` | 四个页面：`TodayScreen`、`HistoryScreen`、`SettingsScreen`、`PairingScreen`，以及共用的图片与日期格式 |
| `reminder/ReminderScheduler.kt` | 计算下次提醒时刻并通过 AlarmManager 注册一次性闹钟 |
| `reminder/ReminderReceiver.kt` | 到点时再查一次库，未打卡才发通知，然后重排下一次 |
| `reminder/BootReceiver.kt` | 重启、改时间/时区、应用更新后重排 |
| `reminder/Notifications.kt` | 通知渠道与通知内容 |

### 算法版本策略

算法类以版本号为后缀（`StreakV1`、`ArtImageV1`、`QuotePickerV1`），各自持有 `const val VERSION`。
新增版本 = 新加一个 `*V2` 类，旧类保留且不修改；选择哪个版本由调用方决定。这与需求 §5.4「旧版本永久保留」对应。

图片生成返回 `IntArray` 而不是 `Bitmap`，正是为了让它能在纯 JVM 测试里验证「同一种子逐像素一致」。Android 侧再把它转成 `Bitmap`。

## 数据流

```
打卡 ──► 本地记录 ──► 导出 .everday ──► 任意渠道 ──► 对方导入 ──► 合并（取并集，冲突取较早）
```

## 构建环境

| 项 | 值 | 说明 |
|-|-|-|
| JDK | 17（Microsoft OpenJDK） | AGP 8.6 要求 17–21；`:core` 与 `:app` 的字节码目标都是 17，Android 侧才能消费 |
| Gradle | 8.7（wrapper 已提交） | |
| AGP | 8.6.0 | |
| Kotlin | 1.9.0 / Compose 编译器 1.5.0 | 两者必须版本配对 |
| KSP | 1.9.0-1.0.13 | Room 注解处理，版本必须与 Kotlin 一致 |
| Room | 2.6.1 | schema 导出到 `app/schemas/`，需提交 |
| compileSdk / minSdk | 34 / 26 | `java.time` 需要 API 26+ |
| SDK 路径 | `local.properties` 的 `sdk.dir` | 不入版本库 |

调试签名用 `keystore/debug.keystore`（本地生成，已加入 `.gitignore`）。没有它 `assembleDebug` 会因无法写入用户目录的默认调试密钥库而失败。

## 常用命令

```bash
./gradlew :core:test              # 纯 JVM 单元测试，不需要模拟器
./gradlew :app:testDebugUnitTest  # Robolectric：Room + Settings 持久化
./gradlew :app:assembleDebug      # 产出 app/build/outputs/apk/debug/app-debug.apk
```

在沙箱/无人值守环境里构建时，注意三点：

- `GRADLE_USER_HOME` 需要指向可写目录（本机用的是 `.gradle-user/`，已 gitignore）；
- Kotlin 编译守护进程无法创建 IPC 对象，已在 `gradle.properties` 里设置 `kotlin.compiler.execution.strategy=in-process`，并关闭文件监听；
- Robolectric 需要一个可写的 `user.home` 来放下载锁和 android-all 缓存，`app/build.gradle.kts` 已把它指向 `build/test-home/`（首次运行会下载约 150 MB 的 android-all jar）。

## 发布构建

| 项 | 位置 |
|-|-|
| `versionCode` / `versionName` | `app/build.gradle.kts` 的 `defaultConfig`（当前 1 / 0.1.0） |
| 签名信息 | `keystore.properties`（不入库，模板见 `keystore.properties.example`） |
| R8 规则 | `app/proguard-rules.pro`（Gson 手工构造 JSON，无需保留模型类；只保留 zxing 与 Room 基类） |

```bash
./gradlew :app:assembleRelease
```

- 没有 `keystore.properties` 时产出 `app-release-unsigned.apk`，可以先装、可以测，但发布前必须补签名。
- 开启 `isMinifyEnabled` 与 `isShrinkResources` 后，release 的 dex 约 1.9 MB（debug 约 24 MB，含 tooling 与未混淆代码）。
- **R8 后的行为无法在本环境真机验证**：如果真机上出现找不到类的问题，优先怀疑自定义 View、反射或序列化，必要时补 keep 规则。

## 图标与启动

- 自适应图标是纯矢量：`drawable/ic_launcher_background.xml`（品牌绿 + 淡对角带）与 `drawable/ic_launcher_foreground.xml`（米色圆盘 + 细环 + 绿点），在 `mipmap-anydpi-v26/ic_launcher.xml` 里组合。minSdk 26 故不需要位图兜底。
- 启动时用 `drawable/launch_background.xml`（品牌绿底 + 居中图标）作为 `windowBackground`，避免白屏闪烁。它同时是应用主题的一部分，Compose 首帧会覆盖掉。

## 尚未实现

- 通知提醒的真机验证（静音、Doze、电池优化等行为只能在实际设备上确认）。

## 打卡提醒

- 规则全在 core 的 `ReminderSchedule`（纯函数，有测试）：从窗口起点开始每 n 小时一个时段，落在静默时段的推到静默结束，错过多个时段不补发。
- 用**一次性** `AlarmManager` 闹钟而不是重复闹钟：Doze 下重复闹钟会被合并、漂移；每次触发后重排还能顺便重新判断“是否已打卡”“是否跨天”。
- 触发时**必须再查一次库**：闹钟排下之后用户可能已经打卡，或已经跨天。
- 权限：`POST_NOTIFICATIONS`（Android 13+ 运行时申请）、`SCHEDULE_EXACT_ALARM`（Android 12+，Android 14 起对 targetSdk ≥ 33 默认拒绝，需要在设置页引导用户去系统设置开启）。没有精确权限时退化为 `setAndAllowWhileIdle`，可能晚几分钟到一小时。
- 自愈：`BOOT_COMPLETED`、`TIME_SET`、`TIMEZONE_CHANGED`、`MY_PACKAGE_REPLACED` 以及每次冷启动都会重排；已排期时刻存在 `SettingsStore` 里。
- 电池优化：国产 ROM 常会限制后台运行，所以设置页显示当前是否已被排除在电池优化之外，并提供按钮走 `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`；部分 ROM 不认这个 intent 时退回 `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` 列表页，再不行就给文字路径。从系统设置返回时用 `OnResume` 重新读取状态。
- 通知是普通渠道（`IMPORTANCE_DEFAULT`），不指定铃声、不做全屏；响不响取决于用户自己的通知设置。
- 扫码配对的**真机验证**：本环境没有相机也没有模拟器，只做到编译通过与“二维码能被 zxing 自己解码回来”的测试。

## 配对

两种入口，走同一段逻辑（`PairingViewModel.pairWith`）：

1. **扫码**：本机显示由 `PairingIdentityCodec` 生成的二维码（zxing 生成位图），对方用 `zxing-android-embedded` 的扫描界面读回同一段文本。
2. **身份包**：把同一段文本导出成小的 `.json` 文件交换，作为没有相机或扫码失败时的退路。

配对身份是一段 140 字上下的 JSON（`format/formatVersion/deviceId/appVersion/createdAt`），只包含设备标识，不含任何个人信息。`deviceId` 与 `user` 字段的对应关系见 [`data-package.md`](./data-package.md) §5。

配对是**双向**的：A 显示、B 扫描只让 B 认识 A；要让 A 也认识 B，需要反向再扫一次（或用身份包反向交换）。界面文案明确写了这一点。

## 重置时间的生效规则

需求 §5.3 要求「修改在下一个窗口生效」。实现分两步：

1. `ResetOffsetPlan.nextWindowStart` 算出当前窗口的结束时刻；
2. 把新偏移作为“待生效值”连同生效时刻写进 `SettingsStore`，`effectiveResetOffsetMinutes(now)` 在到点后才晋升为当前值。

这样做是为了避免在窗口末尾改设置时，把“今天”的归属日期追溯性地改掉。若在 23:00 把重置时间从 0 点改成 8 点，今天仍按 0 点归因，新规则从明天 00:00 起生效。

## 主题

五个预设主题色存在 `SettingsStore.themeIndex`，`EverDayTheme(themeIndex)` 用它生成 `lightColorScheme`。新增主题只能追加到 `ThemeOptions` 末尾——下标是持久化数据。

## 图片渲染

`ArtImageV1` 生成几何抽象画：有限色板（背景、主色、强调色、暗色）+ 圆/环/方块/楔形等实心形状，边缘柔化约 2.5‰，再叠加轻微噪点。样例见 [`README`](../README.md) 与 `docs/samples/`，由 `ArtImageSampleTest` 导出。

**v1 尚未发布**，因此在首个正式版本发布前仍可调整；一旦发布就按需求 §5.4 冻结，改动必须新增 `ArtImageV2`。

[`ArtImageRenderer`](../app/src/main/kotlin/app/nanahower/everday/ui/ArtImageRenderer.kt) 固定以 1024×1024 生成，再交给 Compose 缩放显示。**不能**按屏幕尺寸生成——噪点依赖像素坐标，尺寸一变换，两台设备的图片就不一致了。结果按种子缓存在内存里（最多 3 张，约 12 MB）。

## 历史页

左右翻页浏览任意一天：图片、一句话、双方打卡情况、当日结算的打卡记录值。未来日期没有打卡记录，但图片与一句话照常显示（两者对任意日期都是确定的）。快速翻页时用请求令牌丢弃过期结果，避免旧日期覆盖新日期。

注意：读库与渲染图片必须放在**同一个协程里顺序执行**。0.1.0 曾把两者并发，渲染先完成写入图片，随后读库结果（`image = null`）把状态整个覆盖，导致“看过的图再回来就空白”。现在只有一个协程写状态。

## 导入导出的当前行为

- 导出：`CreateDocument` 选择保存位置，文件名形如 `ever-day-20261201-2030-a3f9c1.everday`，内容是 UTF-8 JSON。
- 导入：`OpenDocument` 选任意文件；硬校验失败时提示错误且本地数据不变，软校验只给告警（记录时刻与日期不符、包比上次导入更旧、包来自更新版本的应用）。
- 导入成功后立即刷新今日页，并更新“对方数据更新至”的依据时间（今日页会显示这个时间）。
