# 稳手 · ShakeGuard

> 一个只管一件事的安卓小工具：让开屏广告的「摇一摇」跳转失效。

[English](#english) · [工作原理](#工作原理) · [安装](#安装) · [构建](#从源码构建)

---

## 它解决什么问题

打开任何一个国内 App，先看三到五秒开屏广告。这没问题，问题是那块广告上写着「摇一摇 跳转详情」——你从口袋里掏手机、走路、骑车、放桌上被碰一下，只要加速度计读数过阈值，广告就被点开了。

这不是你手滑，这是设计好的：广告 SDK 把触发阈值调得很低，把「误触率」当成转化率来卖。

稳手做两件事：

1. **抢在跳转之前把「跳过」点掉。** 开屏广告的跳过按钮是原生控件，无障碍服务能读到它的文案，识别出来立刻点。
2. **已经跳过去了，就退回来。** 在窗口内被摇进落地页（同应用内的广告页，或直接跳到别的应用），自动按一次返回。

## 它做什么，不做什么

| 做 | 不做 |
| --- | --- |
| 读无障碍节点树里的文案与位置 | 不 hook、不注入、不修改任何第三方应用的进程或代码 |
| 模拟点击「跳过」按钮 | 不破解广告 SDK、不抓包、不篡改请求 |
| 在窗口内按一次返回键 | 不杀死任何应用进程 |
| 可选：瞬时关闭系统传感器 | 不 root、不装 Xposed、不需要刷机 |
| 本地存命中记录 | 不联网、不收集、不上传任何数据 |

APK 里**没有 `INTERNET` 权限**——这一点可以直接用 `aapt dump permissions` 自己验。

## 工作原理

### 1. 开屏窗口

工具不是一直盯屏幕的。只有当一个应用**切到前台**（冷启动或从后台回来）时，才开一个 4 秒的窗口（可调 2 / 4 / 8 秒）。窗口内工作，窗口一关立刻静默。

这是「不误伤」的前提：应用内部到处是「关闭」「×」，全时扫描迟早点错。

### 2. 多信号打分

单个信号都不可靠，所以必须几个同时成立（满分 100，阈值 60）：

- 文案含「跳过 / 跳过广告 / Skip」 → +55
- 文案含「关闭 / ×」 → +22
- 文案里有倒计时（`跳过 3`、`5s`）→ +22
- 节点本身 `clickable` → +14
- 位于屏幕上部 → +12；位于右上角 → +14
- 尺寸偏小（宽度 <45% 屏宽）→ +8
- 文案长度 >10 字 → −12（广告标题都很长）

命中后优先用 `ACTION_CLICK`（不依赖坐标，最准），失败再退回坐标手势点击。同一个节点在一个窗口内只点一次，每窗口最多 3 次。

### 3. 误触回退

窗口内（含 3 秒宽限）发生页面跳转，且**你自己没点过屏幕**，才判定为误摇：

- 同应用内跳到名字里带 `AdActivity` / `SplashAd` / `LandingPage` 这类特征的 Activity → 返回，最多两次；
- 跳到别的应用 → **只对「像广告落地页」的目标按一次返回，然后收手**：目标是浏览器、应用商店详情页，或 Activity 名带广告特征才算。你自己点开的普通应用（QQ、微信、地图……）一律不碰。

跨应用退回失败时，这一轮窗口内工具对该应用**完全静默**——绝不在别人的浏览器或商店里找「跳过」点。

任何情况下都不杀进程。

### 4. 传感器屏蔽（增强模式）

摇一摇能被触发，本质是广告 SDK 在监听加速度计。所以最彻底的方案是在开屏的那几秒把加速度计关掉：

```
adb shell pm grant com.stablehand.shakeguard android.permission.WRITE_SECURE_SETTINGS
```

授权一次即可，之后工具在窗口内写 `sensors_off=1`，窗口结束把它**还原成进入前的原值**（系统原本没设这一项就删掉，不留痕迹）。

这块有三重保险，因为「传感器被永久关掉」是比广告严重得多的事故：

- 关闭前先记下原值，只恢复自己写过的那一次，绝不覆盖你手动开的设置；
- 每次关闭都有独立看门狗，最长 8 秒强制恢复；
- 服务重建、进程重启、开机都会先检查 armed 并复位。

## 安装

1. 到 [Releases](../../releases) 下载 `app-release.apk`，安装。
2. 打开稳手 → 点「去开启」→ 在系统无障碍设置里启用「稳手 · 开屏跳过」。
3. 完事。想开增强模式，再执行上面那条 adb 命令。

## 不干预清单

内置了一份「绝不碰」的包名：系统设置、权限管理、桌面、输入法、支付与银行、闲鱼（交易场景），以及各厂商的系统组件（`com.vivo.` / `com.bbk.` / `com.miui.` / `com.oppo.` / `com.huawei.` / `com.samsung.android.` 等前缀）。这些应用里工具完全静默——不点、不退、不关传感器。真机上踩过的坑：厂商的系统升级弹窗里也有「跳过 3」，点它和点广告完全不是一回事。

其余应用默认生效，也可以在「不干预清单」里手动勾选排除。

## 隐私

- 无 `INTERNET` 权限，物理上不可能上传。
- 命中记录只存本地，最多 500 条，超出自动丢最旧的，可一键清空。
- 记录只有六项：时间、包名、命中文案、耗时、动作。
- 导出是系统分享面板，由你自己决定给谁。

## 已知限制

- **国产 ROM 会杀无障碍服务。** 这是系统行为，工具不跟系统对抗（没有自启动 hack、没有互相唤醒）。被杀就重新开一次，或者把它加进系统的自启动白名单。
- **识别靠文案特征。** 某个 App 改版把「跳过」换成图标、或者按钮文案完全不带关键词，就会漏。用「详细模式」抓一次节点得分，提 issue 补规则。
- **部分金融类 App 禁止无障碍服务读取界面**（`FLAG_SECURE`），这类应用本来就在保护清单里，不影响。
- 传感器屏蔽是系统级开关，生效期间**所有**应用都读不到加速度——只有几秒，且只在你主动开启时发生。
- **部分浏览器会把返回键吃在内部**（vivo 浏览器实测如此），跨应用回退按一次后仍可能停在浏览器。工具的策略是「按一次就收手」，宁可停在那儿，也不连按把你的浏览器翻来翻去。

## 从源码构建

需要 JDK 17 + Android SDK（platform 35）。

```bash
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

`sample/` 是配套的「假开屏广告」测试 App：右上角有倒计时跳过，摇一摇手机会跳到落地页。改规则时用它验证，比拿真实 App 试要可控得多。

```bash
./gradlew :sample:assembleDebug
```

正式签名需要仓库根目录放 `keystore.properties`（已在 `.gitignore` 里）：

```properties
storeFile=keystore.jks
storePassword=***
keyAlias=***
keyPassword=***
```

## 一旦规则失效

开「详细模式」，复现一次，抓 logcat：

```bash
adb logcat -s ShakeGuard:D
```

会打印每个候选节点的得分和判定理由，把这段贴到 issue 里就行。

## 许可

GPL-3.0。你可以用、改、分发，但改完的版本也必须开源。

## 免责声明

本项目用于减少个人使用中的误触。请自行判断使用场景，因使用产生的任何后果由使用者承担。

---

## English

**ShakeGuard** is a tiny Android utility that neutralizes "shake to open" splash-screen ads.

It does exactly two things: (1) within a short window after an app comes to the foreground, it locates the native "Skip" control via the accessibility node tree and clicks it before the ad's accelerometer threshold can fire; (2) if you *do* get shaken into a landing page, it presses Back for you — unless you touched the screen yourself.

An optional enhanced mode toggles the system-wide `sensors_off` flag for those few seconds, which stops the ad SDK from receiving accelerometer data at all. It requires a one-time `adb shell pm grant` of `WRITE_SECURE_SETTINGS`, and ships with a watchdog plus boot-time reset so the sensor can never be left disabled.

No root, no Xposed, no hooking, no network permission, no telemetry. Licensed under GPL-3.0.
