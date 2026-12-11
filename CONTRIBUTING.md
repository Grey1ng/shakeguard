# 参与开发

## 环境

- JDK 17
- Android SDK Platform 35 + Build-Tools 35.0.0

```bash
./gradlew test          # 打分逻辑的单元测试
./gradlew assembleDebug # 出包
```

## 改规则往哪改

判定的全部逻辑在 `app/src/main/java/com/stablehand/shakeguard/engine/NodeScorer.kt`，它不依赖任何 Android 类型，所以可以直接用 JVM 单测来试：

```bash
./gradlew :app:testDebugUnitTest --tests '*NodeScorerTest*'
```

加一个用例 → 跑一遍 → 看分数是否跨过阈值。**不要**在提 PR 的时候只贴一张截图说「这样应该能点到」。

## 验证

`sample/` 是配套的假开屏广告 App：

```bash
./gradlew :sample:assembleDebug
```

装上以后可以复现两种场景：倒计时跳过按钮、摇一摇跳落地页。改完规则先在这里跑通，再去真实 App 上试。

## 提 PR 之前

- `./gradlew test` 通过
- 不在代码里加任何联网、统计、上报的东西（这个项目永远不会有 `INTERNET` 权限）
- 不引入 hook / 注入 / 修改第三方应用进程的方案
- 新的内置「不干预」包名，请说明为什么它属于高风险场景

## 提交信息

一句话说清改了什么，例如：

```
scorer: 支持「跳過」繁体文案
service: 窗口内用户点击后不再触发回退
```
