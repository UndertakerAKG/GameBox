# 🎮 游戏盒子 · GameBox (Android)

一款基于 **Kotlin + Jetpack Compose + Material 3** 开发的原生安卓离线小游戏合集，**100% 离线运行、零广告、纯代码绘制动效与合成音效**，内置 **13 款经典小游戏** 并支持 **自行导入离线游戏包**，适配手机与平板横竖屏，并针对中老年玩家提供 4 挡适老化大按键模式。

> 📦 **直接下载安装包**：前往 [Releases](https://github.com/UndertakerAKG/GameBox/releases) 下载最新 APK（支持 Android 7.0 / API 24 及以上）。

---

## 🕹️ 内置 13 款小游戏

| # | 游戏 | 亮点玩法 |
| :-: | :--- | :--- |
| 1 | 🧪 **彩虹倒水瓶** | 弧线倾斜倒水动画、无限递增关卡、每 5 关盲盒 `?` 挑战、AI 求解提示、3 款瓶身与主题 |
| 2 | 🔢 **经典 2048** | 滑屏 + 十字方向盘双控、方块弹出与合成粒子、撤销一步、无尽冲分 |
| 3 | 🧩 **数独谜阵** | 入门/标准/高手 3 难度、宽大 2 行 5+5 数字键盘、实时冲突提示、整行/列/九宫完成特效、笔记模式 |
| 4 | 💣 **经典扫雷** | 首步绝对安全、挖开/插旗切换与长按插旗、点击数字快开安全区、3 难度计时 |
| 5 | 🏯 **三国华容道** | 弹簧丝滑拖块、8 大由易到难经典名局（★ ~ ★★★★★，含横刀立马、近在咫尺等）、随时悔棋 |
| 6 | 🍉 **合成大西瓜** | 60fps 真实 2D 物理引擎、11 级水果合体、**重力感应倾斜滚动 & 摇晃手机重排水果**、爆汁粒子与精准瞄准按键 |
| 7 | 🧱 **俄罗斯方块** | 7 种标准方块与贴墙踢转、落点虚影投影、瞬落撞击回弹与连消火花 |
| 8 | 🍓 **水果连连看** | 20 种图案、两折含外围绕行闪电连线、随关卡解锁大棋盘 / 重力下落 / 限时挑战 |
| 9 | ⚫ **五子棋大师** | 15×15 木纹棋盘、智能攻防 AI / 双人同屏对弈、落子水波纹与五连光晕 |
| 10 | 🐍 **贪吃蛇大作战** | 滑屏 + 十字方向盘双控、经典撞墙 / 穿墙循环双模式、30 分限时金苹果 |
| 11 | 🃏 **记忆翻牌** | 3D 翻牌动画、配对绿光粒子与连击加分、4×3 / 4×4 / 6×4 三种规格 |
| 12 | 💎 **宝石消消乐** | 多阶段连贯动效（滑换/回弹/闪白粒子/重力补位/自动连消）、随关卡解锁 8×8 大盘、石块障碍与 7 色宝石 |
| 13 | 🏰 **星界守望** | **100 关 10 章节魔法塔防图鉴版** · 4 种守护塔 + 2 种魔法 + 8 种怪物图鉴 + 3 种特别玩法 + 4 首原创地形音乐 |

---

## ✨ 核心体验特性

- **📱 旗舰手机 & 大屏平板深度适配（v2.7.0 升级）**：针对 2.2:1 超长旗舰屏（如 OPPO Find X8 Ultra，挖孔安全区防遮挡 + 紧凑横屏操作区 + 120Hz 广色域）与 12.1 英寸 7:5 大屏平板（如 OPPO Pad Air 6，横屏 4 列大厅 + 7:5 黄金棋盘比例 + 竖屏控件居中限宽）精细化调优。
- **👴 适老化 4 挡按键大小**：全局设置支持 **小号 / 中号 / 大号 / 超大号** 自由调节，重构十字方向盘、拆分式俄罗斯方块手柄及 2 行大号数独键盘。
- **💾 全游戏残局续玩**：退出自动保存残局进度，再次进入可弹窗提醒「是否要继续上一局游戏？」，并支持设置为 *每次询问 / 自动继续 / 每次新开*。
- **🔓 自由选关不丢最新进度**：关卡制游戏可任意选择任意关卡重玩或跳关，独立保留「最新进度」并支持一键返回。
- **🎓 零门槛入门**：每款游戏均附带图文规则说明（`?`）与首次自动触发的手把手互动教程关。
- **⚡ 原生 Kotlin / Jetpack Compose 插件热导入（v2.4.0 新增）**：无需重新安装 App，直接导入编译好的 `.gbplugin` / `.zip` 原生插件包（`plugin.json` + `classes.dex`），宿主通过 `InMemoryDexClassLoader`（Android 14+ 安全合规）动态加载并原生渲染 Jetpack Compose UI，零 WebView 开销，同 ID 覆盖升级不丢进度！同时向下兼容纯离线 `.html` / `.zip` 小游戏包。
- **☁️ 国内免梯子双轨 OTA 在线更新（v2.6.0 升级）**：
  - **第一优先主线路：GitCode 国内直连（`zeroone01/GameBox`）**，全链路免梯子、免登录实时直连拉取（无 CDN 缓存延迟），同时保留国内实时加速镜像与 GitHub 作为自动容灾备用线路！
  - **在线游戏插件库 OTA**：在「➕ 导入 → ☁️ 在线游戏库」一键拉取 [plugins/catalog.json](plugins/catalog.json)，1 秒热下载或热升级原生 `.gbplugin` 游戏插件，免重装 App！
  - **应用本体一键 OTA**：在「⚙ 全局设置」点击「🔄 检查应用更新」，直连检查 [ota/latest.json](ota/latest.json) 与最新 Release、显示下载进度并自动校验 APK 完整性，通过 `FileProvider` 一键唤起系统覆盖安装器且保留全部进度。所有游戏游玩过程依然 100% 纯离线。

---

## ⚡ 原生 Kotlin / Jetpack Compose 插件开发与导入

项目采用多模块架构：
- `:plugin-api`：稳定的宿主-插件通信协议（`NativeGamePlugin`、`PluginHostBridge`）
- `:plugin-space-shooter`：示例纯原生 Kotlin/Compose 游戏插件 **「🚀 星际战机」**（完整 60fps Canvas 弹幕射击、Boss 波次、三发散射/护盾/全屏脉冲道具、适老化按键与残局续玩）

### 一键编译新的 `.gbplugin` 原生插件包

```bash
# 编译并打包成仅 ~52 KB 的独立原生插件包（plugin.json + classes.dex）
./gradlew :plugin-space-shooter:packagePlugin --no-configuration-cache
```

生成的 `.gbplugin` 位于 `plugin-space-shooter/build/outputs/plugin/`（也会自动同步到 `app/src/main/assets/sample_games/` 作为内置一键体验示例）。

### 插件协议 (`:plugin-api`)

插件模块只需以 `compileOnly` 引入 `:plugin-api` 与 Compose 依赖，实现 `NativeGamePlugin` 接口：

```kotlin
class MyNativeGamePlugin : NativeGamePlugin {
    override val pluginId = "my_native_game"
    override val title = "我的原生游戏"
    override val subtitle = "纯原生 Kotlin/Compose"
    override val version = "1.0.0"
    override val iconEmoji = "🎮"

    @Composable
    override fun Content(host: PluginHostBridge) {
        // 直接使用原生 Jetpack Compose UI / Canvas 与宿主原生音效、存档、适老大按键交互！
    }
}
```

宿主自动将 `NativeGamePlugin`、Compose Runtime、Material 3 和 Kotlin 标准库通过双亲委派共享给插件 `classes.dex`，无需在插件内重复打包框架代码。

---

## 🛠️ 本地构建与测试

需要 **JDK 17+** 与 **Android SDK (API 36)**：

```bash
# 1. 编译示例原生插件包 (.gbplugin)
./gradlew :plugin-space-shooter:packagePlugin --no-configuration-cache

# 2. 编译游戏盒子 Debug APK
./gradlew :app:assembleDebug

# 3. 运行全部 25 项核心引擎与插件导入单元测试
./gradlew :app:testDebugUnitTest
```

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。
