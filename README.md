# 《云朵小镇 · Cloud Town》

一座悬浮在真实桌面上的 **MR 情绪减压与微叙事治愈沙盘**（Android Studio + Kotlin Compose + PICO Spatial SDK 6.2.8 + `PicoTheme` + `DefaultWindowContainer` + 原生 SpatialUI，零 Material / Material3）。

---

## 工程信息

- **工程名**：`cloud_town`
- **包名**：`com.example.cloudtown.p62c0a1b`
- **版本**：`versionCode = 1`、`versionName = "1.0"`
- **编译配置**：`compileSdk = 35`、`minSdk = 35`、`targetSdk = 35`、`arm64-v8a`
- **Spatial SDK**：`com.pico.spatial:spatial-sdk-bom:6.2.8`
- **空间架构**：1 个真 3D 体积主舞台（`Form.Volumetric` + `StageStyle.Mixed`）+ 3 个支持独立弹出 `WindowContainer` 的悬浮窗口，通过 `CloudTownUiState` + `StateFlow` 双向实时联动。

---

## 已验证实现的功能清单

1. **原生 MR 透视桌面悬浮**
   - 启用 `StageStyle.Mixed` 透视混合背景，不进封闭黑屋，让云朵小镇直接悬浮于真实环境桌面之上。
   - 集成 `PlaneTrackingManager`（需授予 `com.picovr.permission.SPATIAL_DATA` 权限），已在模拟器实测检出真实 `TABLE` 水平桌面锚点。

2. **首次进入克制展开与多窗双向联动**
   - 首次进入默认克制展示 3D 主舞台、顶部一句话引导条（「点云朵或选天气为花圃降雨 · 点太阳/月亮球切昼夜 · 凑近听空间声场」）与左侧「气象与氛围控制台」；云朵外圈与左窗当前天气按钮带柔和呼吸高亮（首次点击后立即停止）；下方「因果观测台」与右侧「云端手账 / 愿望信箱」默认收起为极简胶囊，支持按需展开及弹出独立系统 `WindowContainer` 浮窗。
   - **左窗「气象与氛围控制台」**：五种天气切换、四段色温联动、默认开启 `40%` 音量的环境音总开关与四轨滑块（天气切换时对应音轨约 `1s` 平滑淡入淡出）、专注倒计时 presets。
   - **中窗「因果观测台」**：实时播报心愿进度（`0/5`–`5/5`）、居民情绪氛围与 4 步因果时间流卡片，并提供左/右窗显隐开关。
   - **右窗「云端手账 / 愿望信箱」**：显示五枚天气印章、五项实景装饰解锁状态、专注完成计数、感谢明信片卡片与「重新开始 / 清空存档」按钮。
   - 三窗与 3D 主舞台实体通过同一份 `CloudTownUiState` 双向同步：点击主舞台实体（立体云朵、天际日月、大树、小屋、风车、路灯）或任一窗口控件，其余窗口与场景状态实时联动更新；左右窗外移后退、中窗下移，确保三窗同框全展开时与 3D 主体、云朵、三层树冠、风车、日月球及加厚多层地形底座零重叠且无文字裁切。

3. **3D 空间声场与四轨环境音**
   - 采用原生 ECS `ObjectAudioComponent`（`DistanceAttenuationMode.INVERSE_SQUARED` 局部发声：云雨声紧贴立体云朵、风声紧贴风车）与 `AmbientAudioComponent`（`POSITION_AND_ORIENTATION` 夜晚虫鸣与轻音）。
   - 左窗提供环境音总开关及 **雨声 / 风声 / 虫鸣 / 轻音** 4 个独立 `Slider` 滑块，实时混音与静音控制。

4. **三条可见因果链与天象/居民演出**
   - **下雨因果**（点击左窗「下雨」或点击立体云朵触发）：雨云变灰下压并落下斜向雨丝 → 干枯花圃绽放鲜艳花朵、地面现反光水洼与涟漪 → 广场小人前倾抬臂躲入屋檐 → 面包屋暖灯提前亮起并冒出炊烟。
   - **放晴因果**（从雨天点击切回「晴天」或点击天际日月切回白天）：云朵微笑抬升、天际升起全岛跨度宽幅雨后彩虹 → 水洼散开 → 居民高跳挥手回到广场长椅旁 → 风车恢复惬意转动。
   - **入夜因果**（点击左窗「夜晚」或点击天际太阳切换夜晚）：全岛地面与窗体色温切入深蓝夜色、右上天际升起弯月 → 街灯与小屋暖灯亮起、金绿萤火虫成群浮现 → 居民聚在灯光旁抬头静憩。
   - 同时包含 **下雪**（浓密雪花、屋顶/地面/树冠覆白、池塘结冰、路灯暖黄发光、小人围雪人跃动旋转）与 **刮风**（风叶横飞、三层树冠与花坛随风摇摆、风车叶片加速至约 `3×`），四段色温（晨曦/正午/黄昏/静夜）与 1.5 秒日月弧线同步过渡；三层加厚岛屿底座（草地/暖棕土层/深棕岩层）配双色草坪与石阶花丛；10 位居民中包含 **红帽绒球、黄宽檐草帽、蓝围巾** 三位标志性角色，头顶浮现单个 3D 心愿气泡图标，完成瞬间转为粉色爱心放大淡出。

5. **专注倒计时、凑近关注与破壁抬头挥手**
   - **15 / 25 / 45 分钟专注与 1 分钟验收演示档**：倒计时过程中太阳随进度缓沉并进入黄昏琥珀氛围；完成后播放钢琴提示音、暖灯亮起、居民放飞柔和小光灯并停下面向用户挥手，同时手账自动亮起弹出感谢明信片。
   - **凑近关注与 HMD 实时回望**：通过原生 `HMDTrackingProvider` 实时读取 6DoF 位姿，身体向小岛前移靠近时触发前排居民面向头显方向抬头举臂挥手，同时增强局部环境声细节。

6. **明信片本地持久化、五心愿庆典与一键重置**
   - **本地持久化与一键重置**：通过 `SharedPreferences` + JSON 保存天象、印章、装饰、专注记录、手账明信片与音轨权重，强制强杀冷重启后依然保留；点击「重新开始 / 清空存档」可清空全部内存与本地存档并恢复初始引导状态。
   - **五心愿与小镇庆典**：依次完成 5 个居民心愿（大树口渴→下雨、晒被子→晴天、风车转动→刮风、看雪→下雪、夜晚照明→夜晚），依次点亮五枚印章并解锁花坛、彩虹桥、风铃、雪人、星星灯，最终全员于开阔广场围圈共舞并生成庆典明信片；点击重新开始可回到 `0/5` 初始状态。

---

## 未来演进方向（规划蓝图，非当前已实现功能）

- **季节主题岛屿**：春夏秋冬多季节岛屿生态与植被外观主题切换。
- **真实城市时间天气同步**：按城市时间与实时气象数据驱动云岛天象。
- **双人共享浮空岛**：双人联机共建共享桌面云岛与手账投递。

---

## 操作说明

- **切换天气与完成心愿**：点击左窗「气象与氛围控制台」的五天气按钮，或点击主舞台上方的「立体云朵」轮换天象；点击右上空「天际太阳 / 月亮球」一键切换昼夜。
- **微叙事交互**：点击大树、小屋、风车、路灯触发居民留言与动画反馈；向前走近小岛可触发前排居民抬头关注与挥手。
- **三窗展开与独立浮窗**：点击底/右极简胶囊（或中窗开关）按需展开/收起「因果观测台」与「云端手账」；点击各窗右上角「独立」可打开系统独立 `WindowContainer`。
- **专注与混音**：在左窗调节 4 轨音轨滑块或开关总静音（默认开启 `40%`）；选择 `1分 / 15分 / 25分 / 45分` 后点击「开始专注」体验太阳缓沉、小光灯、明信片弹出；在右窗翻看已保存明信片，或点击「重新开始 / 清空存档」复位。

---

## 构建与运行方式

### 1. 构建 APK 与单元测试
```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.pico\primer-cli\jdk\jdk-21.0.13.1+2"
.\gradlew.bat assembleDebug compileDebugUnitTestKotlin --no-daemon
```
- 输出 APK 路径：`app/build/outputs/apk/debug/app-debug.apk`
- 单元测试：`app/src/test/java/com/example/cloudtown/p62c0a1b/CloudTownStateHolderTest.kt`（JDK 21 `JUnitCore` 运行 7/7 通过）

### 2. 干净安装、授权与启动
```powershell
adb -s <device-id> install -r app/build/outputs/apk/debug/app-debug.apk
adb -s <device-id> shell pm grant com.example.cloudtown.p62c0a1b com.picovr.permission.SPATIAL_DATA
pico-cli app launch com.example.cloudtown.p62c0a1b -d <device-id>
```

---

## 素材与许可声明

- 本工程 **未使用任何来源不明第三方素材**。
- `app/src/main/assets/` 下的全部 **57 个 `.usdz` 3D 模型** 与 `app/src/main/assets/audio/` 下的 **10 个 `.wav` 音频文件** 均由仓库内 [tools/generate_cloud_town_assets.py](tools/generate_cloud_town_assets.py) 纯程序化生成；全 UI 与空间交互完全基于 PICO Spatial SDK 6.2.8 原生构建（零 Material / Material3 依赖）。

---

## 下载与许可证

- **APK 下载**：见 GitHub Releases 最新版 `cloud-town-v1.0`：[https://github.com/leep-UI/cloud-town/releases/tag/v1.0](https://github.com/leep-UI/cloud-town/releases/tag/v1.0)（附件 `app-debug.apk`，`versionName = 1.0`，`47,373,393` bytes）。
- **开源许可证**：本项目采用 **MIT License** 开源，详见根目录 [LICENSE](LICENSE) 文件。
