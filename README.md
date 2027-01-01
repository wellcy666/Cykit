# CYKit

**chuan_yi_awa** 的 Masa工具集：把 Carpet Org Addition 的 `/finder` 结果批量渲染到世界里，另带一批体验优化与界面增强。纯客户端 mod，服务器不用装。

> 支持 Minecraft **1.21.8 ~ 1.21.11** 与 **26.1.2 / 26.2 / 26.3**，见下方[下载](#下载)。

## 下载

到 [Releases](https://github.com/wellcy666/Cykit/releases) 下载对应游戏版本的 jar：

| 游戏版本 | 文件 | 前置 |
|---|---|---|
| 1.21.8 | `CYKit-1.21.8-1.0.4.jar` | Fabric API + MaLiLib + MagicLib |
| 1.21.9 | `CYKit-1.21.9-1.0.4.jar` | 同上 |
| 1.21.10 | `CYKit-1.21.10-1.0.4.jar` | 同上 |
| 1.21.11 | `CYKit-1.21.11-1.0.4.jar` | 同上（MaLiLib `>=0.27.21`） |
| 26.1.2 | `CYKit-26.1.2-1.0.4.jar` | Fabric API + MaLiLib + MagicLib（26.x 版本） |
| 26.2 | `CYKit-26.2-1.0.4.jar` | 同上（MaLiLib `>=0.29.7`） |
| 26.3 | `CYKit-26.3-1.0.4.jar` | 同上 |

依赖一览：

| 名称 | 类型 | 说明 |
|---|---|---|
| Fabric API | 必须 | |
| MaLiLib | 必须 | 配置界面与热键 |
| MagicLib | 必须 | 配置项 / GUI |
| Carpet Org Addition | 可选 | `/finder` 结果的来源 |

## 功能

### Finder 高亮

> 依赖：`/finder` 是**服务端命令**，服务器需要安装 Carpet Org Addition（或输出同款坐标格式的分支）。

`/finder` 查完物品后，把命中的**容器方块**与**容器类实体**（掉落物 / 展示框 / 储物矿车）在原位置画框：

- **穿透渲染**：自建 `NO_DEPTH_TEST` 线段管线，隔墙可见
- 实体描边、自定义颜色 / 按容器名自动取色、线宽可调
- HUD 列表（左上角：名称 ×数量 · 距离 · 上下方向）
- 配置界面里所有项带热键

### 功能列表

| 功能 | 来源 | 行为 |
|---|---|---|
| 自动切换鞘翅 | Oh-My-Minecraft-Client | 下落自动穿鞘翅，滑翔结束换回胸甲 |
| 自动移动不死图腾 | Tweakermore | 副手没图腾自动从背包补一个 |
| 自动进食 | DDS | 饱食度低于阈值自动吃，可跳过负面食物、禁用进食减速 |
| 自动重连 | Tweakermore | 断线后等 N 秒自动回服务器，间隔可调 |
| 假人 | 自研 | 封装 Carpet `/player`：一键召唤（编号从「尾数起始点」起），准星双击召唤键或专用热键下线（距离可配）；聊天命令 `/bp <范围|all> <player 动作...>` 对范围内假人批量发 `/player` 动作，Tab 补全 Carpet 动作（attack/use/jump/drop/dropStack/swapHands + once|continuous|interval <gt>，sneak/sprint/hotbar/mount/look/turn/move/stop/kill）及 TIS 的 after/perTick/randomly（如 `/bp 10 attack continuous`、`/bp 10 use interval 5`、`/bp 10 dropStack all` 丢空背包、`/bp 10 sneak`、`/bp all stop`）；生存背包上方「假人全物品」按钮（配置「背包内显示假人全物品按钮」开关）打开纯客户端创造物品栏面板（带搜索栏，支持物品名/注册名/拼音整拼与首字母）：左键点物品把物品放到鼠标上并计数（同物品继续左键 +1、面板内右键 -1、点空白清空），拖出面板外松开 = 按全局序号依次召唤 N 个假人（ai序号、ai序号_1…）；拖出面板外右键 = 清空所选不召唤；右上角「存入假人」打开纯客户端箱子暂存界面，把背包物品整组放入暂存箱（54 格；Shift 点击/按住滑动或右上角「全部放入」可一键批量）后确定，单个假人最多存 47 组（超出自动顺延 aiN_1、aiN_2…），潜影盒内为单一物品时按该物品归类一并存入（库存/扣减按内容物数量计），按物品全局序号召唤假人（自动识别服务端 GCA 加的前缀）并自动右键打开 GCA 假人背包（同名在线则拒绝），用 Shift-点击依次把物品存入假人背包，存完让假人下线；存入记录持久化到 config/cykit-storage-history.json（历史界面可一键再次召唤假人，配置「GUI 显示存放物品库存」开启后缓存并显示每次存入的物品库存） |
| 定位栏头像 | DDS | 定位栏方位点换成玩家皮肤头像，大小可调，可附名称/边框 |
| 伪潜行 / 始终潜行 | 自研 | 始终潜行 |
| 列表可拖动 | draggable_lists | 服务器列表 / 资源包列表按住拖动排序 |
| 禁用界面阴影层 | TweakMyClient | 界面不再有背景模糊 + 黑底 |
| 跳过进服加载屏 | 自研 | 进入服务器 / 维度传送时不显示「加载地形中」界面直接进入世界，区块在后台继续加载 |
| CustomSkinLoader 限流 | 自研 | 装了 CustomSkinLoader 15.x 时把它的虚拟线程池换成固定 2 线程：皮肤照常加载，不再因几百个假人并发查皮肤吃满 CPU |
| 完全跳过假人皮肤查询 | 自研 | 配合 CustomSkinLoader：假人（bot 前缀 / ai 编号 / 0ms 延迟）直接返回空档案用默认皮肤，不查缓存、不建线程、不发皮肤站请求 |
| 手感系列 | Fuzz | 跳跃延迟、蜜块/粘液块/冰块/灵魂沙/蛛网减速、潜行减速、使用物品减速 |

## 配置界面

打开设置默认热键 **F + C**。

配置文件在 `config/cykit.json`。

## 构建

每个版本是独立的 Gradle 工程，按需进对应目录构建：

```bash
# 1.21.x 系列（Loom + Mojang mappings，Gradle 9.7+，JDK 25 跑构建、Java 21 编译）
cd versions/1.21.11
JAVA_HOME="<jdk25>" <gradle>/bin/gradle --no-daemon build

# 26.x 系列（Minecraft 26.x 起不再混淆，用 Loom 非 remap 插件，Gradle 9.8+，JDK 25）
cd versions/26.3
JAVA_HOME="<jdk25>" <gradle-9.8>/bin/gradle --no-daemon build
```

产物统一收集在仓库根 `releases/<mod版本>/`（如 `releases/1.0.4/`），按 mod 版本号分目录。

## 目录结构

```
versions/
├── 1.21.8/     1.21.8 工程（Loom + Mojang mappings）
├── 1.21.9/     1.21.9 工程
├── 1.21.10/    1.21.10 工程
├── 1.21.11/    1.21.11 工程
├── 26.1.2/     26.1.2 工程（Loom 非 remap，无 mappings）
├── 26.2/       26.2 工程
└── 26.3/       26.3 工程
releases/<mod版本>/   构建产物（不入库）
```

每个版本工程内：`src/`（源码）、`libs/`（本地前置 jar，不入库）、`build.gradle` / `gradle.properties`。

## 版本适配说明

- **1.21.9+**：Fabric API 移除 `WorldRenderEvents`，世界渲染改用 mixin 挂钩 `LevelRenderer.renderBlockOutline`；皮肤 API 相应调整。
- **26.x**：Minecraft 26 起不再混淆、Mojang 停发官方映射，工程切换到 Loom 非 remap 插件（`implementation` 依赖 + `jar` 打包）。
- **26.2**：起用 gizmos 渲染架构与 `mc.gui` 访问重构；输入层仍为 GLFW（SDL3 从 26.3 开始）。
- **26.3**：输入层 GLFW→SDL3，渲染管线包名调整（blaze3d→renderpearl）。
- 26.4 暂缓（前置尚未跟进）。

## 许可证

本项目采用 **LGPL-3.0**，见 [LICENSE](LICENSE)。

部分功能参考/移植自 Tweakeroo、Oh My Minecraft Client、DDS Tweak、Tweakermore、draggable_lists、Fuzz（均为 LGPL-3.0），对应归属见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
