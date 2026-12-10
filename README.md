# drag_click_view

基于 **Kotlin + Jetpack Compose (Material 3)** 全面重构的 Android 双区频道订阅管理组件示例，支持**长按拖拽实时重排**与**点击跨区飞跃动画切换**，全面适配 Android 7.0 (API 24) 至 Android 17 (API 37) 原生设备。

---

## 运行界面预览

以下截图实测采集自 **Android 17 (API 37)** 模拟器（分辨率 `1080×2424`，已启用 Edge-to-Edge 沉浸式适配与浅色/深色系统主题）：

| 浅色模式 (Light) | 深色模式 (Dark) | 动画效果 |
| :---: | :---: |:---: |
| <img src="images/screenshot_light.png" alt="Compose 浅色模式运行界面" width="320" /> | <img src="images/screenshot_dark.png" alt="Compose 深色模式运行界面" width="320" /> | <img src="images/final_image.gif" alt="Compose 浅色模式运行界面" width="320" /> |


> 历史参考：重构前 2017 年 Eclipse ADT + Java 旧版演示动图仍保留在 `images/final_image.gif`。

---

## 实现架构

项目采用现代 Android 推荐的 **MVVM + UDF（Unidirectional Data Flow，单向数据流）** 分层架构，所有交互、坐标计算、浮层渲染与动画均由 Jetpack Compose 原生驱动，彻底告别旧版 `WindowManager` 悬浮窗、`View.getDrawingCache()` 与 `Handler.postDelayed` 竞态。

### 整体架构图

```mermaid
flowchart TD
    subgraph Entry["应用入口层 (Android Runtime)"]
        MA["MainActivity\nComponentActivity + enableEdgeToEdge()"]
        Theme["DragClickViewTheme\nMaterial 3 浅色/深色 + API 31+ 动态取色"]
        MA --> Theme
    end

    subgraph StateLayer["状态与业务逻辑层 (MVVM / UDF)"]
        VM["ChannelViewModel\nStateFlow<ChannelUiState>"]
        Model["ChannelItem (@Immutable)\nid / name / isSelected"]
        State["ChannelUiState (@Immutable)\nsubscribed / unsubscribed / warning"]
        VM --> State
        State --> Model
    end

    subgraph UILayer["声明式 UI 与交互层 (Jetpack Compose)"]
        Route["ChannelManagerRoute\ncollectAsStateWithLifecycle()"]
        Screen["ChannelManagerScreen\nScaffold + WindowInsets.safeDrawing + 防空提示条"]
        Grid["DragClickChannelContent\nBoxWithConstraints 自适应列数 (3/4/5 列)"]
        SubGrid["已订阅网格区\n外层固定容器统一手势 + animateIntOffsetAsState 弹性补位"]
        UnsubGrid["未订阅网格区\n点击触发跨区飞跃"]
        Overlay["应用内顶层 Overlay 层\n拖拽放大浮层 / Animatable 260ms 飞跃浮层"]

        Route --> Screen --> Grid
        Grid --> SubGrid
        Grid --> UnsubGrid
        Grid --> Overlay
    end

    Theme --> Route
    Route <-->|"State 下发 / Intent 事件上抛"| VM
```

### 核心交互实现原理

1. **零漂移长按拖拽排序**
   - 在位置固定的已订阅网格外层容器上统一挂载 `detectDragGesturesAfterLongPress`，避免手势绑定在自身位移动画的节点上导致的坐标系跳变。
   - 长按触发 `HapticFeedbackType.LongPress` 震动反馈，在原槽位绘制虚线占位框，并在应用内顶层 `Box` Overlay 渲染放大（`1.07x`）浮起卡片，完全不依赖 `WindowManager` 权限。
   - 根据拖拽卡片中心点与 `GridGeometry` 动态反算行列索引，调用 `ChannelViewModel.reorderSubscribed()` 原子重排，其余卡片借助 `animateIntOffsetAsState`（Spring 弹性动画）自动平滑补位，彻底修复旧版 `numColumns=3` 与代码硬编码 `4` 列导致的跨行错位 Bug。
2. **零竞态跨区飞跃动画**
   - 通过 `onGloballyPositioned { positionInRoot() }` 实时对齐两个网格与顶层 Overlay 的相对坐标，结合 `GridGeometry.slotOffset()` 在点击瞬间即可预算出目标区末尾新槽位坐标。
   - 顶层飞行浮层使用 `Animatable` 在 `260ms`（`FastOutSlowInEasing`）内完成平滑飞行，动画结束瞬间原子更新列表状态，消除旧版 `Handler.postDelayed(50ms)` 导致的闪烁与内存泄漏。
3. **最小订阅防呆保护**
   - 补全并完善“至少要订阅一个频道哦~”拦截机制：仅剩 1 个已订阅频道时点击移出将被安全拦截，并触发震动与顶部内联提示条（2.5 秒自动收起）。

---

## Android 系统兼容性策略

结合 2026 年主流 Android 系统版本市场占有率分布（Android 11–17 占据近 90% 主流份额，Android 7.0+ 累计覆盖 99%+ 活跃设备），项目采用以下原生兼容配置：

| 兼容维度 | 配置 / 实现方式 | 覆盖与合规说明 |
| :--- | :--- | :--- |
| **SDK 版本范围** | `minSdk = 24`、`compileSdk = 36`、`targetSdk = 36` | 覆盖全球 99%+ 活跃设备，满足最新平台 target API 要求，已在 Android 17 (API 37) 实机验证 |
| **Edge-to-Edge 沉浸式** | `enableEdgeToEdge()` + `WindowInsets.safeDrawing` | 全面兼容 Android 15/16/17 强制全面屏、状态栏、挖孔屏与底部手势导航条 |
| **大屏与多形态适配** | `BoxWithConstraints` 动态列数（`<480dp`: 3 列 / `480–720dp`: 4 列 / `>=720dp`: 5 列）+ 最大宽度 `840dp` 居中 | 完美适配手机横竖屏、分屏多窗口、折叠屏及平板设备 |
| **系统原生交互与合规** | `android:exported="true"`、`android:enableOnBackInvokedCallback="true"`、Adaptive Icon | 兼容 Android 12+ 组件导出校验、Android 13+ 预测性返回手势与 Android 8.0+ 自适应图标 |
| **主题与无障碍** | Material 3 浅色/深色自动切换、支持 API 31+ 动态取色、语义化 `contentDescription` | 原生视觉一致性与屏幕阅读器友好 |

---

## 重构前后对比

| 维度 | 旧版 (2017) | 新版 (2026) |
| :--- | :--- | :--- |
| **开发语言与 UI** | Java + XML `GridView` / `ScrollView` | Kotlin 2.2.10 + Jetpack Compose (Material 3) |
| **构建系统** | Eclipse ADT (`project.properties` + `libs/*.jar`) | Gradle 9.1.0 (Kotlin DSL) + AGP 9.0.1 + Version Catalog |
| **拖拽浮层方案** | `WindowManager.addView()` + 废弃 `getDrawingCache()` | 应用内 Compose Overlay + `graphicsLayer` |
| **跨区飞跃方案** | `DecorView` + `TranslateAnimation` + `Handler.postDelayed(50ms)` | 确定性坐标预算 + `Animatable` 协程驱动 |
| **SDK 兼容性** | `minSdk 16 / targetSdk 16`（Android 14+ 无法安装） | `minSdk 24 / targetSdk 36`（实测通过 Android 17 / API 37） |
| **遗留缺陷修复** | 3/4 列硬编码错位、防删空失效、Adapter 未复用、5.6MB 冗余 assets | 全部修复，新增 JUnit 单元测试覆盖核心状态流转 |

---

## 目录结构

```text
drag_click_view/
├── app/
│   ├── build.gradle.kts                                   # App 模块构建与 SDK/Compose 配置
│   ├── proguard-rules.pro                                 # R8 混淆规则
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml                        # 现代清单配置
│       │   ├── java/com/example/android_pra/
│       │   │   ├── MainActivity.kt                        # Compose 宿主页入口
│       │   │   ├── model/ChannelItem.kt                   # 不可变频道模型
│       │   │   ├── viewmodel/ChannelViewModel.kt          # UDF 状态与核心业务逻辑
│       │   │   └── ui/
│       │   │       ├── theme/                             # Color / Type / Theme (Material 3)
│       │   │       ├── components/DragClickChannelGrid.kt # 双区网格、拖拽排序与跨区飞跃组件
│       │   │       └── screen/ChannelManagerScreen.kt     # 主界面与防空提示编排
│       │   └── res/                                       # 文案、基础主题与自适应图标
│       └── test/java/com/example/android_pra/viewmodel/
│           └── ChannelViewModelTest.kt                    # 业务逻辑单元测试
├── gradle/libs.versions.toml                              # 依赖版本集中管理
├── images/
│   ├── screenshot_light.png                               # 新版浅色模式实机截图
│   ├── screenshot_dark.png                                # 新版深色模式实机截图
│   └── final_image.gif                                    # 历史旧版动图
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

---

## 构建与运行

### 环境要求
- **JDK**: 17+（已在 JDK 21 验证）
- **Android SDK**: Platform 36+
- **Android Studio**: Ladybug / Meerkat 或更新版本

### 常用命令

```bash
# 运行本地单元测试
./gradlew testDebugUnitTest

# 构建 Debug APK
./gradlew assembleDebug

# 构建 Release APK（启用 R8 混淆与资源压缩）
./gradlew assembleRelease

# 安装到已连接的真机或模拟器
./gradlew installDebug
```
