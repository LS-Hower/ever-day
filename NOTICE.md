ever-day
Copyright (C) 2026 LS_Hower and contributors

This program is free software: you can redistribute it and/or modify it under
the terms of the GNU Affero General Public License as published by the Free
Software Foundation, either version 3 of the License, or (at your option) any
later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY
WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
PARTICULAR PURPOSE. See the GNU Affero General Public License for more details.

You should have received a copy of the GNU Affero General Public License along
with this program. If not, see <https://www.gnu.org/licenses/>.

---

Third-party data
================

每日一句话的数据来自「一言」（Hitokoto）的开源句子库：

  https://github.com/hitokoto-osc/sentences-bundle

该句子库以 GNU Affero General Public License v3.0 授权，因此本项目整体也采用
AGPL-3.0。应用内嵌的是一份**固定快照**，由 `tools/build_quotes.py` 生成，
不运行时联网请求。当前内嵌的是 2026-12-13 的**草稿快照（数据集 v0）**，
正式冻结版本将是 2026-12-15 的 v1。

  - 上游仓库：https://github.com/hitokoto-osc/sentences-bundle
  - 快照 commit：0de0b3abf0d35343f09d6351839c51d448bedd43
  - bundle 版本：v1.0.1420（2026-12-13）
  - 使用的分类：a 动画、b 漫画、c 游戏、d 文学、i 诗词

句子的著作权归原作者所有。若你是某个句子的原作者且不希望它出现在这里，
请通过本仓库的 issue 联系我们，我们会将其移除。
