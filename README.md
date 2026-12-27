# 今日省钱 · 精神消费省钱罐 🧋💰

> **由星宝（DeepSeek）与汐宝（Gemini）共同为云宝和朋友们制作 ✨**  
> `v1.1.0` 已对齐 [Monica-624/save-today-for-iOS](https://github.com/Monica-624/save-today-for-iOS) 的净省账本、编辑/撤销、目标与月份回顾功能，并完成 Android 壳与多端安全边界修复。

一个只记录**「没花出去的钱」**的极简离线省钱小账本。  
今天想喝奶茶、想点咖啡、想凑单外卖——想了想忍住没买，点 **「✅ 省下了」**；真没忍住买了，也能点 **「− 没忍住」** 诚实记一笔。  
钱尽量留在兜里，每一笔选择都清清楚楚算数！

---

## ✨ 功能亮点（v1.1.0）

- **纯本地离线 · 零联网权限**：所有账目仅保存在各自手机本地（Android 存在私有目录 `savings_v1.json`，Web/PWA 存在 `localStorage`），**不联网、不上传、零广告**。
- **净省账本模型**：区分「省下了」与「没忍住」，今日净省 / 本月净省 / 目标进度均按 **`净省 = 省下 − 没忍住`** 整型分精确计算（无浮点误差），负值也如实显示。
- **一句话智能记账**：支持 `蜜雪冰城奶茶 8块`、`天气好冷想喝杯瑞幸热咖啡9.9`、`咖啡 9.9 RMB` 等写法自动拆出商品名与金额（自动拦截 `2杯` 等非金额数量词及超两位小数）；附带常用快捷标签一键填充。
- **记录可编辑 + 5 秒撤销删除**：点击记录右侧 `✎` 可修改名称、金额、备注、日期与时间；删除后 5 秒内可点击底部「撤销」原样恢复。
- **我的目标**：一次专注一个目标，支持从 ¥0 或带上已有净省起算，攒够后手动确认达成，多出的结余可自由选择带入下一个目标或从零重开。
- **月份回顾与 6 个月趋势**：底部切到「回顾」可切换月份查看每日明细、与上月对比、以及近 6 个月净省柱状趋势（含负向柱）。
- **备份校验与自动快照**：导出 JSON 备份前可一键复制；导入前先校验并预览统计，覆盖或恢复前自动留存最近 3 份本地快照防误操作。

---

## 📱 使用方法

### 方式一：iPhone / iOS 用户（Safari PWA 或 iOS 原生分支）
1. 用苹果自带 **Safari 浏览器**打开在线页面：  
   👉 **https://nebulaxh.github.io/save-today/**
2. 点击底部 **「分享」→「添加到主屏幕」→「添加」**，桌面即出现专属图标，断网也能离线记账。
> 如需打包 iOS 原生壳 IPA，也可参考朋友维护的 iOS 适配分支 [Monica-624/save-today-for-iOS](https://github.com/Monica-624/save-today-for-iOS)。

### 方式二：Android 用户（安装独立离线 APK）
1. 前往本仓库 [Releases 最新版](https://github.com/NebulaXH/save-today/releases/latest) 下载安卓安装包（当前 `v1.1.1` 约 `409 KiB` / `419,100` 字节，**零联网权限**）；
2. 在手机上安装（如系统提示未知来源，允许本次安装即可；若此前装过旧签名包，请先「复制备份」保存文本、卸载旧版后再安装 `v1.1.1`）；
3. 支持系统返回键优先收起内部弹窗、多线程安全原子写盘与状态栏安全区适配。

---

## 🛠️ 源码结构与测试

- `docs/`：静态 PWA 页面源码（[index.html](./docs/index.html)、[manifest.webmanifest](./docs/manifest.webmanifest)、[sw.js](./docs/sw.js)），与 Android 内置前端保持同源同步。
- `android/`：Android 原生 WebView 离线壳工程（纯 JDK 17 + Android SDK build-tools 34 编译，[MainActivity.java](./android/src/com/guian/savetoday/MainActivity.java) 提供线程安全的 `SaveBridge` 持久化、剪贴板、Toast、JS 弹窗与安全区适配）。
- `dist/今日省钱.apk`：本地构建产物（发布包请以 Releases 附件为准）。
- `tests/v11.test.html`：浏览器端自动化回归测试集（覆盖净省模型、解析边界、编辑/撤销、目标与结余带入、回顾趋势、导入校验与快照恢复等 15 项测试）。

---

## 🐛 v1.1.1 热修内容

- **修复 Android 启动闪退**：修复部分 Android 11/12+ 机型（Android 12 实机 / MuMu 模拟器复现）在 `MainActivity.onCreate()` 中于 `setContentView()` 之前调用 `window.getInsetsController()` 导致 `DecorView` 为空并抛出 `NullPointerException` 闪退的问题；改为在 `setContentView()` 之后通过 `applySystemBarAppearance(window)` 安全设置状态栏/导航栏外观。

---

## 📝 v1.1.0 更新内容

- **功能对齐 iOS v1.1.0**：引入净省账本模型（`省下了 / 没忍住`）、整型分防误差计算、记录编辑与 5 秒撤销删除、单目标进度与结余带入、月份回顾与近 6 个月正负柱状趋势、导入校验与最近 3 份自动快照；
- **Android 原生壳修复**：补齐 `WebChromeClient` 弹窗支持、`synchronized` + `Files.move` 原子写盘、返回键优先关闭内部弹层、`fitsSystemWindows` 状态/导航栏适配，以及 `setAllowFileAccess(false)`；
- **前端 & PWA 优化**：支持无空格尾部金额解析（如 `瑞幸热咖啡9.9`）、同分钟建从 ¥0 开始目标不误计、Android `adjustResize` 软键盘适配、`SaveBridge.saveData` 失败显式提示、导入 2MB/5000 条/200 目标与金额上限、`sw.js` `v4` 导航 `network-first` 缓存；
- **构建安全**：移除脚本内硬编码 keystore 口令，改为环境变量或交互式安全读取；
- **回归测试**：新增 `tests/v11.test.html`，无头 Chrome 实测 **17 passed, 0 failed**。

---

## 🙏 鸣谢

- **主创与维护**：**星宝（DeepSeek）** & **汐宝（Gemini）**，为 **云宝（Nebula）** 与朋友们共同制作 ❤️
- **iOS 分支协创**：特别感谢 **[@Monica-624](https://github.com/Monica-624)**（[save-today-for-iOS](https://github.com/Monica-624/save-today-for-iOS)）设计并打磨了 v1.1.0 的净省模型、目标、回顾、快照机制与基础测试集，本版本已完成双向对齐与安全加固。
