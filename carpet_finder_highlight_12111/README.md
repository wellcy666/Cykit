# Carpet Finder Highlight (CFH)

给 Carpet 系 finder 用的客户端辅助 mod：`/finder` 查完物品后，把命中的**容器方块**、以及**物品所在实体**（掉落物 / 展示框 / 村民 / 容器实体）在原位置用线框标出来，不用再对着坐标一个个找。

- 目标版本：Minecraft **1.21.8** + Fabric（客户端 mod，装在客户端 `mods/`，服务器不需要装）
- 依赖：Fabric API（`fabric-api 0.136.1+1.21.8`）
- 兼容的 finder：`Carpet Org Addition` 的 `/finder item|block|trade`（中英文都吃），也兼容任何输出 “坐标 + Found/找到了” 句式的分支
- 成品：`dist/carpet-finder-highlight-1.0.0.jar`

## 为什么这么实现

Carpet 的 finder 是**服务端命令**，结果以聊天消息的形式发下来，坐标就是原版 `chat.coordinates` 渲染出的 `[x, y, z]`。

因此 mod 不去 hook 服务端，只做两件事：

1. 监听客户端收到的系统聊天消息（命令反馈），用正则把 `[x, y, z]` 与前面的物品/容器描述抓出来；
2. 把这些坐标变成世界里的高亮，并挂 60 秒（可配）后自动消失。

好处：不管你用哪个 Carpet 分支（Org Addition / TIS / 原版 Carpet 扩展），只要它把坐标打在聊天里就能用；服务端不用改，纯客户端生效。

## 支持的聊天格式

实际抓的是 Carpet Org Addition `mc1.21.8` 语言文件里的三种句式（中英各一套）：

| 用途 | en_us | zh_cn |
| --- | --- | --- |
| 容器物品 | `Found 64 items in container Chest at [123, 64, -45]` | `在位于[123, 64, -45]的箱子中找到了64个` |
| 方块 | `Found 3 Stone at [10, 5, -3]` | `在[10, 5, -3]找到了3个石头` |
| 村民交易 | `Trade 1 of Villager at [5, 70, 9] sells it` | `位于[5, 70, 9]的村民的第3项交易出售该物品` |

另外会自动处理：

- 开了「可高亮坐标」规则后坐标尾部多出来的 ` [H]`；
- 带 `§` 颜色码的文本；
- 「新一轮查找」标志行（`Searching nearby containers…` / `在周围N个容器中找到了…`）→ 自动清掉上一批高亮，避免坐标越堆越多；
- `Could not find …` / `找不到` 同样清空。

## 高亮长什么样

| 元素 | 说明 |
| --- | --- |
| 方块线框 | 一条贴着方块表面的彩色线框，手感对齐 Fuzz 的 `blockOutline`：线宽可调（`outlineWidth`，默认 2.0，原版为 1.0），可切彩虹（`rainbow`） |
| 半透明填充 | 可选，`fillAlpha` 默认 **0**（Fuzz 风格只要描边）；`/cfh fill 60` 想要内层填充时再开 |
| 实体线框 | 只有「容器类实体」才描：展示框、掉落物、储物矿车、村民，且**永不描玩家**（旧版玩家靠近会被套框，已修） |
| HUD 列表 | 左上角 5 行：名称 ×数量 · 距离 · 上下方向。不再往屏幕中间盖方括号 |

> 描边是深度测试的（和原版方块描边一致），被墙挡住就看不见——这是 Fuzz 那种“干净”观感的代价；要隔着墙确认方位看左上角列表的距离/箭头。

## 指令

```
/cfh                     查看状态（结果数、持续时间、各开关）
/cfh list                列出当前结果（最多 12 条）
/cfh clear               清空高亮
/cfh tp <序号>            传送到第 n 条结果（序号按 /cfh list 顺序）
/cfh test                本地注入 4 条示例结果，不需要服务器就能验证渲染
/cfh duration <秒>        高亮持续时间，1~600
/cfh hud on|off           HUD 列表
/cfh width <1.0~8.0>      描边线宽（对齐 Fuzz 的 blockOutlineWidth）
/cfh fill <0~255>         填充透明度，0 = 只描边
/cfh rainbow on|off       彩虹描边（对齐 Fuzz 的 rainbow）
/cfh debug on|off         打印未识别的聊天行，便于适配别的 finder 分支
/cfh reload               重新读配置
```

## 配置文件

`config/carpet-finder-highlight.json`：

```json
{
  "enabled": true,
  "durationSeconds": 60,
  "maxTargets": 96,
  "fillAlpha": 0,
  "outlineWidth": 2.0,
  "rainbow": false,
  "announce": true,
  "hud": true,
  "debug": false,
  "highlightEntities": true,
  "autoTest": false
}
```

| 键 | 作用 |
| --- | --- |
| `fillAlpha` | 半透明填充透明度 0~255，默认 0（只描边） |
| `outlineWidth` | 描边线宽 1~8，默认 2.0，对齐 Fuzz 的 `blockOutlineWidth` |
| `rainbow` | 彩虹描边，参考 Fuzz 的 `rainbow` 规则；开启后颜色随时间循环 |
| `autoTest` | 仅自检用：进世界后自动注入 4 条示例高亮 |

## 解析器不认怎么办

1. `/cfh debug on`，再跑一次 `/finder`；
2. 游戏日志（`.minecraft/logs/latest.log`）里会出现 `[CFH] 未识别: <原文>`；
3. 把该行贴进 `src/main/java/com/cfh/FinderParse.java` 的句式表，或直接加一条正则分支；
4. 改完 `tools/ParserSelfTest.java` 里加一条用例，跑自测（见下）。

## 构建与自测

需要 JDK 21+ 编译、JDK 25 跑 Gradle（Loom 1.18.4 要求 JVM 25），Gradle 9.7.1：

```bash
# 构建
JAVA_HOME="/d/Program Files/Java/jdk25-full" tools/gradle-9.7.1/bin/gradle --no-daemon build
# 成品落在 dist/
```

解析器可以脱离游戏单测（不依赖任何 Minecraft 类）：

```bash
"/d/Program Files/Java/jdk21-full/bin/javac.exe" -encoding UTF-8 -d build/selftest \
  src/main/java/com/cfh/FinderParse.java \
  src/main/java/com/cfh/HighlightTarget.java \
  src/main/java/com/cfh/HighlightStore.java \
  tools/ParserSelfTest.java
"/d/Program Files/Java/jdk21-full/bin/java.exe" -Dstdout.encoding=UTF-8 -cp build/selftest ParserSelfTest
```

当前用例：28 条（中英文各句式、颜色码、`[H]` 尾巴、非结果行、新一轮标志、仓库去重/续期/过期/上限）。

## 结构

```
carpet_finder_highlight/
├── build.gradle / settings.gradle / gradle.properties
├── dist/                          成品 jar
├── src/main/java/com/cfh/
│   ├── CfhMod.java                入口：聊天监听 + 状态
│   ├── FinderParse.java           解析器（纯 Java，可单测）
│   ├── HighlightTarget.java       单条高亮数据
│   ├── HighlightStore.java        去重 / 计时 / 上限
│   ├── CfhRenderer.java           Fuzz 风格方块线框（可选填充）+ 容器类实体描边
│   ├── CfhHud.java                左上角结果列表
│   ├── CfhCommands.java           /cfh 指令
│   └── CfhConfig.java             JSON 配置
├── src/main/resources/fabric.mod.json
└── tools/ParserSelfTest.java      解析器自测
```

## 已知限制

- 只对**发到聊天里的** finder 结果生效；`/finder item from … offline_player` 这类没有坐标的输出不会高亮（服务端本来也没给坐标）。
- 高亮按「解析时刻的维度」记录，跨维度不会串。
- 结果多时（>24 条）只画最近的 24 个，HUD 列表只显示 6 条，避免掉帧。
