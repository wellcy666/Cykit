# CYKit

chuan_yi_awa 的客户端工具集（mod id `cykit`）。目前第一个功能是 **Finder 高亮**：`/finder` 查完物品后，把命中的容器方块 / 容器类实体在原位置画框，隔墙也能看到。后续功能都往这里加，分类会继续扩展。

- 作者：**chuan_yi_awa**
- 版本：**1.21.11**（Fabric，纯客户端，服务器不用装）
- 前置：Fabric API + **MaLiLib**（`>=0.27`）+ **MagicLib**（`>=0.8.784`）
- 成品：`dist/CYKit-1.21.11-1.0.0.jar`

## 配置界面（MagicLib，和 Oh-My-Minecraft-Client 同一套）

顶部一排分类按钮，点一下切分类，当前分类变灰（不可再点）：

| 分类 | 内容 |
| --- | --- |
| **全部** | 所有设置（MagicLib 自带） |
| **Finder高亮** | 高亮相关的全部设置 |
| **功能** | 各种客户端增强（见下表） |
| **通用** | 打开设置热键 |

界面还带：配置搜索栏、右侧「字母顺序」排序下拉、每项的重置按钮、底部「可用 / 已修改」统计。
实现就是 `MagicConfigGui` + `@Config(category = ...)` + `MagicConfigManager.parseConfigClass(...)`，没有自己造控件。

## Finder 高亮功能

| 功能 | 说明 |
| --- | --- |
| 世界坐标框 | 以方块为单位的世界线框，跟随视角天然同步，不抖、不滞后 |
| 穿透渲染 | mixin 自建 `NO_DEPTH_TEST` 线段管线，世界坐标绘制，隔墙可见（1.21.11 用顶点 `LineWidth`） |
| 实体描边 | 该格有容器类实体（矿车 / 展示框 / 掉落物）时**只画实体本身**，不再画方块格；玩家永不描边 |
| 颜色 | 默认固定 `#55FF55`；也可开「自动取色」按容器名散列 |
| 描边粗细 | 1~8 像素，界面拖动立即生效 |
| HUD 列表 | 左上角最近 6 条：名称 ×数量 · 距离 · 上下 |
| 持续时间 | 高亮挂 N 秒（默认 60）后自动消失 |
| 结果上限 | `maxTargets`（默认 96），超出只保留最近 N 条 |

## 功能分类（对应 OMC / TweakMyClient / Fuzz）

| 功能 | 来源 | 行为 |
| --- | --- | --- |
| 自动切换鞘翅 | Oh-My-Minecraft-Client `autoSwitchElytra`（逐行对齐） | 下落中且胸甲位不是鞘翅 → 换鞘翅；**滑翔结束后**换回胸甲。判定用 `checkFall`（离地/未滑翔/不在水/不在岩浆/无飘浮），点击用 `menu.containerId` + 快照找槽 + 同 tick 三连击 |
| 自动移动不死图腾 | TweakMyClient `autoTotem` | 副手不是图腾 → 从背包换一个到副手，副手原物品放回该格 |
| 禁用界面阴影层 | TweakMyClient `disableGuiShadowLayer` | mixin 掉 `Screen#renderBackground`，界面不再有背景模糊+黑底 |
| 自动重连 / 重连间隔 | TweakMyClient `autoReconnect` + `autoReconnectInterval` | 断线界面出现后等 N 秒自动重连上次服务器（mixin 记录 `ConnectScreen.startConnecting` 的参数） |
| 跳跃延迟移除 | Fuzz `jumpDelayDisabled` | `LivingEntity#aiStep` 每 tick 把 `noJumpDelay` 清零，连跳无冷却 |
| 禁用蜜块减速 | Fuzz `honeyBlockSlowDownDisabled` | `Block#getFriction/getSpeedFactor/getJumpFactor` 对蜜块返回 0.6 / 1.0 / 1.0 |
| 禁用冰块打滑 | Fuzz `iceSlipperinessDisabled` | 冰/浮冰/蓝冰/霜冰 摩擦改回 0.6 |
| 禁用粘液块减速 | Fuzz `slimeBlockSlowDownDisabled` | 摩擦 0.6 + 速度/跳跃系数 1.0，并跳过 `stepOn`/`fallOn`/`updateEntityMovementAfterFallOn`（粘液块的「黏」其实是这三个方法） |
| 禁用灵魂沙减速 | Fuzz `soulSandBlockSlowDownDisabled` | 灵魂沙 `getSpeedFactor` 改回 1.0 |
| 禁用使用物品减速 | Fuzz `usingItemSlowDownDisabled` | `modifyInput` 里 redirect `isUsingItem()` → false（真正的 0.2 倍缩放就在这儿，1.21.11 走 `itemUseSpeedMultiplier`） |
| 禁用潜行减速 | Fuzz `sneakingSlowDownDisabled` | `LocalPlayer#isMovingSlowly` 返回 false |
| 禁用蛛网减速 | Fuzz `cobwebSlowDownDisabled` | `WebBlock#entityInside` 里跳过 `makeStuckInBlock` |
| 假潜行 | 自研（`PlayerFakeSneakMixin`） | 始终让服务端认为玩家在潜行（`isShiftKeyDown` 返回 true），可用于躲开一些基于潜行的检测 |
| 强制潜行 | 自研（`alwaysSneak` / `alwaysSneakInGui`） | 保持潜行状态，界面内也可选是否继续潜行 |
| 定位栏头像 | 自研（`CfhLocatorHeads` + `LocatorBarRendererMixin`） | 定位栏（Locator Bar）显示目标实体头像，尺寸可调 |
| 定位栏名称/边框 | 自研（`locatorNames` / `locatorBorder`） | 定位栏显示实体名称、给定位栏加彩色边框 |
| 自动进食 | 自研（`CfhAutoEat`） | 饥饿值低于阈值（`autoEatHunger`，默认 14）自动吃食物；可选不减速、跳过有害食物 |
| 服务器列表拖动 | draggable_lists | 多人游戏列表按住一行上下拖，`ServerList#swap` + 松手 `save()` |
| 资源包列表拖动 | draggable_lists | 资源包「已启用」列表拖动，调整 `PackSelectionModel.selected` 顺序后 `commit()` |

换位都用 `handleInventoryMouseClick`（等价于手动点背包），不会触发反作弊。

> `/cfh` 指令已按要求移除，全部设置走配置界面与热键。

## 配置

`config/cykit.json`（由 MagicLib 的 `MagicConfigHandlerImpl` 读写，含 `global` / `config_gui` / 各选项三段）。

## 解析的聊天格式

实测 Carpet Org Addition：

```
在周围1个容器中找到3个鞘翅
在位于[-36, 64, 19] [H]的箱子中找到3个
```

兼容语言文件的「…中找到了…」、英文 `Found %s in container %s at [x, y, z]`、颜色码、`[H]` 尾巴。

## 构建

```bash
JAVA_HOME="/d/Program Files/Java/jdk25-full" <gradle-9.7.1>/bin/gradle --no-daemon build
```

- 工程目录：`versions/1.21.11/` → 成品 `dist/CYKit-1.21.11-1.0.0.jar`
- `libs/` 里的 MagicLib 子 jar 只用于编译；dev 运行时把整包放 `run/mods/`（bundle 里的子 jar 才会展开）

## 结构

```
src/main/java/com/cfh/
├── CfhMod.java            入口：MagicLib 初始化 + 聊天监听 + 热键回调
├── CfhOptions.java        @Config 注解的配置项（分类：finder_highlight / features / generic）
├── CfhValues.java         实时取值层（直接读 MagicLib 配置对象）
├── CfhMaliConfigs.java    MagicConfigGui 子类（顶部分类按钮 + 搜索 + 排序）
├── CfhModMenu.java        Mod Menu 联动
├── CfhRenderer.java       世界坐标线框 + 容器类实体
├── CfhHud.java            左上角结果列表
├── CfhXrayType.java       自建 NO_DEPTH_TEST 线段 RenderType
├── CfhFeatures.java       功能集合（鞘翅/图腾/各种减速禁用等 tick 逻辑）
├── CfhAutoEat.java        自动进食
├── CfhAutoReconnect.java  自动重连
├── CfhDragLists.java      服务器/资源包列表拖动
├── CfhLocatorHeads.java   定位栏头像
├── FinderParse.java       聊天解析（纯 Java，可单测）
├── HighlightTarget.java / HighlightStore.java
└── mixin/                 RenderPipelinesAccessor / RenderTypeInvoker / BlockMixin / SlimeBlockMixin /
                           WebBlockMixin / LivingEntityMixin / LocalPlayerMixin / KeyboardInputMixin /
                           PlayerFakeSneakMixin / ScreenMixin / ConnectScreenMixin / DisconnectedScreenMixin /
                           LocatorBarRendererMixin / FontDrawFixMixin / NameTagFontFixMixin 等
src/main/resources/assets/cykit/lang/   zh_cn / en_us（分类名、选项名、注释）
```
