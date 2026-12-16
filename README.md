# ever-day

简单的**单人**每日打卡 app（安卓）。

当前状态：**0.9.0**，功能齐备，已通过真机验收。

## 文档

| 文件 | 内容 |
|-|-|
| [`docs/requirements.md`](docs/requirements.md) | 需求说明（v2.1）：单人、打卡窗口、分享图、多图源、句子库 |
| [`docs/data-package.md`](docs/data-package.md) | 数据包格式规范 v1：备份与恢复、合并算法 |
| [`docs/schema/data-package-v1.schema.json`](docs/schema/data-package-v1.schema.json) | 上述格式的 JSON Schema |
| [`docs/architecture.md`](docs/architecture.md) | 工程结构：模块划分、图片源与句子库、构建环境 |
| [`docs/release.md`](docs/release.md) | 真机测试指南：签名、安装、验收清单、已知限制 |
| [`docs/roadmap.md`](docs/roadmap.md) | 未来改进方向（删除记录、抽象图形 v2 等） |
| [`CHANGELOG.md`](CHANGELOG.md) | 版本更新记录 |
| [`NOTICE.md`](NOTICE.md) | 许可证与第三方数据来源 |

## 要点

- 没有账号、没有服务器、没有“对方”：两个人各用各的，打卡后把生成的图片发到聊天软件里。
- 每天点一下打卡；窗口可调（开始/结束延迟），窗口重叠时能补上前一天。
- 每日图片由多种图源提供，可同时启用多个：本地生成的「抽象图形 v1」、「必应每日一图」、「维基共享资源每日图片」。
- 每日一句话来自内嵌的一言句子库快照（约 5500 条），同一日期结果固定。
- 断连不清零，按 `2^(n-1)` 衰减（“打卡记录值”）。
- 备份靠导出 `.everday` 文件，换机导入即可恢复。

## 每日图片长这样

同一天在任何设备上都会生成同一张图（尺寸固定 1024×1024，显示时再缩放）：

| 2026-12-08（种子 −8） | 2026-12-16（种子 0） | 2026-12-25（种子 9） |
|-|-|-|
| ![](docs/samples/art-2026-12-08.png) | ![](docs/samples/art-2026-12-16.png) | ![](docs/samples/art-2026-12-25.png) |

生成算法见 [`docs/architecture.md`](docs/architecture.md)，样例由 `:core` 的 `ArtImageSampleTest` 导出。

## 构建

需要 JDK 17 与 Android SDK（`local.properties` 里写 `sdk.dir`）。

```bash
./gradlew :core:test              # 纯 JVM 单元测试，无需模拟器
./gradlew :app:testDebugUnitTest  # Robolectric：Room、设置、分享图、句子库
./gradlew :app:assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
```

句子库是已提交的生成产物，正常构建不需要重新生成；要更新内容时见
[`docs/architecture.md`](docs/architecture.md#句子库)。

## 许可证

本项目以 **GNU AGPL-3.0** 发布，原因是内嵌的句子库来自一言
（[sentences-bundle](https://github.com/hitokoto-osc/sentences-bundle)），其授权为 AGPL-3.0。

- 完整许可证：[`LICENSE`](LICENSE)
- 第三方数据、快照 commit 与分类说明：[`NOTICE.md`](NOTICE.md)

## 署名与来源

| 内容 | 来源 |
|-|-|
| 应用代码 | **绝大部分由 DeepSeek 编写**（AI 辅助开发），少量人工调整 |
| 图标生成脚本 [`art/generate_clock_icon.py`](art/generate_clock_icon.py) | 由 **ChatGPT** 编写；生成的 `art/clock-icon.svg` 用作应用图标 |
| 每日一句话数据 | **一言（Hitokoto）** 的 sentences-bundle，AGPL-3.0，见 [`NOTICE.md`](NOTICE.md) |

<img src="art/clock-icon.png" width="160" alt="ever-day 图标">

