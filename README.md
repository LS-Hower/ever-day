# ever-day

简单的双人打卡 app（安卓）。

当前状态：需求与数据包规范已定稿，工程骨架可构建（`:core` 领域逻辑已有单元测试，`:app` 为最小 Compose 界面）。

## 文档

| 文件 | 内容 |
|-|-|
| [`docs/requirements.md`](docs/requirements.md) | 需求说明（定稿 v1.3）：功能、时间口径、数据模型、首版范围 |
| [`docs/data-package.md`](docs/data-package.md) | 数据包格式规范 v1：两机交换格式、合并算法、兼容规则、一致性测试 |
| [`docs/architecture.md`](docs/architecture.md) | 工程结构：模块划分、算法版本策略、构建环境与命令 |
| [`docs/release.md`](docs/release.md) | 真机测试指南：签名、安装、验收清单、已知限制 |
| [`docs/schema/data-package-v1.schema.json`](docs/schema/data-package-v1.schema.json) | 上述格式的 JSON Schema（draft 2020-12） |
| [`docs/schema/example-package.json`](docs/schema/example-package.json) | 示例数据包 |
| [`docs/requirements-raw.md`](docs/requirements-raw.md) | 原始想法留档，不再修改，仅供追溯 |

## 要点

- 没有服务器、没有账号：两台设备靠互扫二维码配对，靠手动传递 `.everday` 数据包同步与备份。
- 每日图片与一句话由“相对日期数”作为种子确定性生成，两台设备结果逐像素一致。
- 断连不清零，按 `2^(n-1)` 衰减（“打卡记录值”）。

## 每日图片长这样

同一天在任何设备上都会生成同一张图（尺寸固定 1024×1024，显示时再缩放）：

| 2026-12-10（种子 −6） | 2027-01-15（种子 30） |
|-|-|
| ![](docs/samples/art-2026-12-10.png) | ![](docs/samples/art-2027-01-15.png) |

生成算法见 [`docs/architecture.md`](docs/architecture.md)，样例由 `:core` 的 `ArtImageSampleTest` 导出。

## 构建

需要 JDK 17 与 Android SDK（`local.properties` 里写 `sdk.dir`）。

```bash
./gradlew :core:test              # 纯 JVM 单元测试，无需模拟器
./gradlew :app:testDebugUnitTest  # Robolectric：Room 与设置的持久化测试
./gradlew :app:assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
```
