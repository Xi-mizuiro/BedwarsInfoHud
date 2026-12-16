<div align="center">

# Bedwars Info HUD

**起床战争纯客户端信息 HUD**<br>
保护 · 锋利 · 挖掘 · 熔炉，一屏看完；妈妈再也不用担心我记不得附魔等级了。<br>
2.0.0新增受击逐刀记录，方便复盘

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9%20%2F%201.12.2-3C8527?style=flat-square)](https://www.minecraft.net/)
[![Release](https://img.shields.io/github/v/release/Xi-mizuiro/BedwarsInfoHud?style=flat-square&label=release)](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases)
[![License](https://img.shields.io/badge/License-MIT-3DA639?style=flat-square)](LICENSE)

**中文** &nbsp;·&nbsp; [English](README.en.md)

[**下载 v2.2.2**](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases/tag/v2.2.2) &nbsp;·&nbsp;
[安装](#install) &nbsp;·&nbsp;
[按键](#keys) &nbsp;·&nbsp;
[战斗复盘](#combat) &nbsp;·&nbsp;
[追踪](#tracking) &nbsp;·&nbsp;
[配置](#config) &nbsp;·&nbsp;
[构建](#build)

</div>

> **三步上手**：下载 jar → 放进 `mods` → 启动游戏，按 `H` 打开设置并拖动布局。不需要动服务器。

---

<details>
<summary><strong>目录</strong></summary>

- [特性](#features)
- [显示内容](#display)
- [战斗复盘](#combat)
- [等级从哪里来](#sources)
- [安装](#install)
- [按键与设置](#keys)
- [队伍升级追踪](#tracking)
- [配置文件](#config)
- [从源码构建](#build)
- [已知限制](#limits)
- [许可](#license)

</details>

<a id="features"></a>
## 特性

| 能力 | 说明 |
|---|---|
| **队伍保护，只显示一个数** | 起床战争的护甲保护是全队统一升级，HUD 只显示总等级，不再拆成头盔 / 胸甲 / 护腿 / 靴子四份。 |
| **手持剑锋利** | 实时读取当前手持武器的 Sharpness 等级，换剑自动更新。 |
| **挖掘 / 熔炉按需出现** | 这两项平时要回基地确认；检测到队伍等级后直接追加显示，未检测到时不占位置，可在配置文件里单独关闭。 |
| **聊天 + 计分板追踪** | 没读到装备附魔时，用队伍升级提示补上；支持中文、英文、罗马数字、中文数字和全角数字。 |
| **装备反向校验** | 护甲 / 剑上的真实附魔会回写追踪等级，聊天漏消息也不会一直停在旧值。 |
| **战斗复盘** | 每次受击记录伤害、来源与血量变化；支持死亡摘要（详细 / 紧凑样式）、对局结束伤害总结、CSV 日志与调试模拟。 |
| **轻量、纯客户端** | 不改包、不改协议、不需要服务端安装；Lunar Client 1.8.9 / 1.12.2 的 Forge 模组目录可直接加载。 |

<p align="center">
  <img src="docs/images/hud.png" width="75" alt="HUD 竖排简称效果">
</p>

<p align="center">
  <sub>竖排 / 简称</sub>
</p>

<blockquote align="center">
  <sub>截图使用自定义字体包，实际字体随客户端设置变化</sub>
</blockquote>

<a id="display"></a>
## 显示内容

两种布局，按 `H` 打开设置界面切换：

**横排（单行）**

```text
保护 2   锋利 1   挖掘 1   熔炉 3
```

**竖排（默认，每项一行）**

```text
保护 2
锋利 1
挖掘 1
熔炉 3
```

**简称模式**（设置界面「显示」按钮切换，`P` = 保护 / `S` = 锋利 / `H` = 挖掘 / `R` = 熔炉）

```text
P 2   S 1   H 1   R 1
```

**English 模式**（「显示」按钮继续切到 English，标签固定为英文）

```text
Protection 2   Sharpness 1   Haste 1   Forge 1
```

- **保护**：起床战争的护甲保护是队伍统一升级的，所以只显示 **一个等级**（I–IV → 1–4），不拆分到每件护甲。
- **锋利**：手持武器的锋利等级。
- **挖掘 / 熔炉**：检测到队伍等级后自动追加显示；这两项平时要回基地确认，现在直接在 HUD 里看。未检测到时不占地方（可在配置里关闭）。
- **数字切换动画**：旧数字淡出并向左移出，新数字由透明淡入、从右向左归位；单步 250ms，跳级（如 0 → 2）逐级播放；升级、降级、换局重置都会触发。
- **等级配色**：0 深灰 / 1 白 / 2 金 / 3 青 / 4 红 / 5+ 紫。

<a id="combat"></a>
## 战斗复盘

2.0.0 引入，2.2.0 完善。只记录 **“我被打”**：每次掉血一条记录，死亡后输出摘要，对局结束时输出本局伤害总结，并可写入 CSV。不统计“我打对面”——客户端拿不到对手血量，结果不可靠。

**死亡摘要**

默认使用「详细」样式（可在设置界面切换为「紧凑」）：

```text
[战斗复盘] 最后 10 秒: 4 次受击，共 17.0 伤害
逐刀:
-8.4s Steve -3.5 (20.0→16.5)
-7.9s Steve -4.0 (16.5→12.5)
-5.1s Alex -4.5 (12.5→8.0)
-2.0s 弓箭 -5.0 (8.0→3.0)
本局总伤害:
Steve 63.0(58%)
Alex 21.0(19%)
环境 12.0(11%)
输入 /bwih log 查看逐刀明细
```

- **详细模式（默认）**：逐刀部分与 `/bwih log` 时间线一致，每刀一行，显示相对时间、攻击者、伤害与受击前后的总血量；最多显示最近 12 刀，更早的记录会提示见 CSV。
- **紧凑模式**：按攻击者/来源合并伤害序列，同一目标连续命中写在一行并用箭头连接；换目标换行，过长时在刀与刀之间自动折行。
- 两种样式都会给统计窗口内 **最长的一次连续近战连击**（至少 2 刀）中的每一刀伤害加下划线。
- `本局总伤害` 列表最多显示 **5 项**：前 4 项为具体来源，第 5 项为「其他」汇总。
- 服务器本身会显示谁击杀了谁，所以摘要不重复击杀者和武器，只保留受击数据。

**对局结束总结**

检测到服务器对局结束消息后，聊天栏输出一次本局累计伤害：

```text
[战斗复盘] 本局伤害总结
共 10 次受击，共 26.0 伤害
Steve 16.0 (61%)
Alex 10.0 (39%)
```

- 支持“游戏结束 / 本局结束 / 获胜 / 落败 / 你赢了 / 你输了 / Game Over / Victory / Defeat”等常见结束文案，以及整行只有“胜利 / 失败”的简短提示；不会把游戏开始、购买失败或玩家聊天当成结束。
- 收到结束消息后延迟 5 tick 输出，以包含最后几刀的伤害；如果这时死亡摘要还没打印，会先输出死亡摘要，再紧接着输出本局总结。
- 每局只输出一次；输出后清空本局累计，避免带入下一局，上一次死亡的快照仍保留给 `/bwih log` 查询。
- 如果服务器用标题显示结果，或结束消息在传送之后才发出，返回大厅 / 切换世界或服务器时也会自动补发本局总结。

**逐刀时间线**

`/bwih log` 打印最近一次死亡的记录（最多 12 条），时间相对死亡时刻：

```text
死亡前 10 秒内: 4 次受击，共 17.0 伤害
-8.4s Steve -3.5 (20.0→16.5)
-7.9s Steve -4.0 (16.5→12.5)
-5.1s Alex -4.5 (12.5→8.0)
-2.0s 弓箭 -5.0 (8.0→3.0)
```

**CSV**

每局一个文件：`config/bwinfohud/combat/combat-YYYYMMDD-HHmmss-SSS.csv`，UTF-8 带 BOM，Excel 直接打开。列为：时间、事件、攻击者、伤害、受前总血量、受后总血量、距离、来源、武器、备注。

**怎么判定**

- **伤害**：服务端下发的血量差，护甲 / 保护 / 抗性结算后的真实值；客户端按服务端实际下发的数值记录。
- **攻击者**：挥手动画 + 距离 + 朝向 + 视线 + 击退方向打分；最高分不够高，或领先第二名不够多，就记“未知”，不硬编名字。
- **箭 / 火球 / 雪球**：按弹射物位置和速度识别来源；射手在客户端不可靠，多数情况只记来源。
- **摔落 / 火焰 / 岩浆 / 中毒 / 凋零 / 虚空**：按玩家状态归类，单独统计，不混进玩家排行。
- **队友**：同队玩家直接排除（起床战争关闭友伤），避免队友在旁边挥刀时误判。

**命令**

| 命令 | 作用 |
|---|---|
| `/bwih log` | 最近一次死亡的逐刀时间线 + 本局伤害；没有死亡快照时显示本局汇总 |
| `/bwih log clear` | 清空当前战斗记录、本局累计与死亡快照 |
| `/bwih combat on\|off` | 开关战斗复盘（不写参数等同 `on`）；关闭后停止事件监听，不产生战斗相关开销 |
| `/bwih debug hit <伤害> [攻击者] [来源]` | 模拟一次受击（填写来源前需先填攻击者） |
| `/bwih debug combo [攻击者] [刀数]` | 模拟同一攻击者连击（2–10 刀，默认 3 刀） |
| `/bwih debug mixed` | 模拟两人混战 |
| `/bwih debug match` | 一键生成整局样例并输出模拟死亡摘要 |
| `/bwih debug death` | 用当前模拟记录触发一次死亡摘要 |
| `/bwih debug clear` | 清空模拟记录与战斗数据 |

**调试工具**

设置界面中按住 `Shift` 右键「完成」进入调试页，再点「战斗调试」：可模拟近战 / 弓箭 / 摔落受击、同人连击、两人混战、一键整局样例、模拟死亡和清空记录。模拟数据走真实记录流程；调试触发的摘要标题会标记为 `[战斗复盘(模拟)]`，避免与真实复盘混淆。

**已知限制**

- 攻击者是客户端推断：1v1 近战基本准确；两人以上同时贴脸时可能显示“未知”或误判为附近其他玩家。
- 只记录“我被打”，不做“我打对面”。
- 对局结束总结会识别服务器发送的结束 / 获胜消息；若服务器用标题提示或结束消息晚于传送，返回大厅 / 切换世界或服务器时会补发本局总结。
- 输出总结或开始新一局后会清空本局累计；死亡重生不会清零。切换服务器后会补发此前尚未汇总的本局总结。

<a id="sources"></a>
## 等级从哪里来

数值取三个来源里的 **最大值**；某个来源没读到，不会把已有的等级覆盖成 0：

| 来源 | 说明 |
|---|---|
| **装备真实附魔（NBT）** | 直接读护甲和手持武器的附魔等级。Hypixel 这类服务器会把附魔真实下发，读物品就够。 |
| **名称 / Lore 文本** | 识别 `Protection IV`、`Sharpness II` 这类文本，适配隐藏 NBT 但保留 Lore 的服务器。 |
| **队伍升级追踪** | 聊天栏 + 侧边计分板里的队伍升级提示，见[队伍升级追踪](#tracking)。 |

> 为什么取最大值：部分国服隐藏 NBT，只播报“队伍已升级锋利”，这时靠追踪补上；两者一致时不会重复计算。

**双向校验**：除了取最大值，装备上的真实附魔还会 **反向回写** 追踪状态。护甲读到 Protection 2、剑读到 Sharpness 1 时，即使聊天消息漏了、被过滤了，追踪等级也会同步到 2 / 1，`/bwih status` 和 HUD 不会停在旧值。

该行为由 `tracking.syncFromItems` 控制（默认开）。

<a id="install"></a>
## 安装

下载对应版本的 jar，放进对应目录，重启客户端：

| 版本 | 下载 | 安装目录 |
|---|---|---|
| **1.8.9** | [BedwarsInfoHud-1.8.9-2.2.2.jar](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases/download/v2.2.2/BedwarsInfoHud-1.8.9-2.2.2.jar) | Lunar Client 1.8.9：`%USERPROFILE%\.lunarclient\profiles\1.8\mods\forge-1.8.9\`<br>普通 Forge 1.8.9：`%APPDATA%\.minecraft\mods\` |
| **1.12.2** | [BedwarsInfoHud-1.12.2-2.2.2.jar](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases/download/v2.2.2/BedwarsInfoHud-1.12.2-2.2.2.jar) | Lunar Client 1.12.2：`%USERPROFILE%\.lunarclient\profiles\1.12\mods\forge-1.12.2\`<br>普通 Forge 1.12.2：`%APPDATA%\.minecraft\mods\` |

1.8.9 与 1.12.2 均已包含战斗复盘。

Lunar Client 只需把对应 jar 放进对应 Forge 模组目录即可，不需要单独安装 Forge。

这是纯客户端模组，服务器不需要安装任何东西。

<a id="keys"></a>
## 按键与设置

| 默认键 | 作用 | 备注 |
|---|---|---|
| 默认未绑定 | 开关 HUD | 可在「设置 → 控制」的 **起床战争信息 HUD** 分类里自行绑定 |
| `H` | 打开 HUD 设置界面 | 同上 |

改键：Minecraft「选项 → 控制 → 起床战争信息 HUD」。

也可以从 Forge 的「Mods」列表选中 **Bedwars Info HUD**，点 **Config** 进入同一个设置界面；「完成」或 `Esc` 会返回模组列表。

设置界面支持：

- 拖拽预览移动位置；拖过之后锚点按钮显示「自定义」，再点一下进入六档循环：左上 → 右上 → 左下 → 右下 → 默认[竖排] → 默认[横版]
- 「默认[竖排]」会切回竖排布局，并回到内置的 625, 295 位置
- 「默认[横版]」会切到横排布局，并回到内置的 332, 352 位置
- 缩放滑条（原版按钮材质，0.3–3.0，可拖动）
- 战斗复盘开关、CSV 日志开关（需开启战斗复盘才记录）、统计窗口滑条（3–30 秒）、摘要样式按钮（详细 / 紧凑）
- 鼠标悬停在「CSV 日志」「摘要样式」「队伍升级追踪」按钮上会显示简短说明（摘要样式的提示统一使用白色文字）
- 开关背景、开关队伍升级追踪
- 切换横排 / 竖排布局（默认竖排）
- 切换中文 / 简称 / English 标签
- 设置界面文字跟随 Minecraft 语言，英文语言下自动显示英文菜单
- 重置全部设置（与「完成」并排，3 秒内再点一次确认）
- 控制面板居中显示；按住 HUD 拖动时面板会以缓动曲线淡出，松手淡入，避免遮挡预览
- 改动即时写入配置文件
- 调试入口：按住 `Shift` 右键「完成」打开隐藏调试页（详见[战斗复盘](#combat)）

<p align="center">
  <img src="docs/images/settings.png" width="420" alt="中文设置界面">
  &nbsp;&nbsp;
  <img src="docs/images/settings-en.png" width="420" alt="English settings screen">
</p>

<p align="center">
  <sub>Lunar Client 1.8.9 游戏内设置界面 · 中文 / English</sub>
</p>

<a id="tracking"></a>
## 队伍升级追踪

监听两个地方，任意一个出现可识别的升级文案就能吃到：

- **系统聊天**：`ClientChatReceivedEvent`（玩家聊天 `<名字>` 开头的行会跳过）
- **侧边计分板**：每秒扫一次 sidebar，抓 `保护: III` / `锋利 II` 这类行

解析规则（`UpgradeParser`，与服务器无关）：

| 项目 | 中文关键词 | 英文关键词 |
|---|---|---|
| 保护 | 保护、护甲保护 | protection、reinforced armor |
| 锋利 | 锋利 | sharpness、sharpened swords |
| 挖掘 | 挖掘、急迫、挖掘加速 | haste、maniac miner |
| 熔炉 | 熔炉、冶炼 | forge |

- 等级支持 **阿拉伯数字 / 罗马数字 / 中文数字**，以及 `Ⅰ Ⅱ Ⅲ` 这种 Unicode 罗马数字、全角数字。
- 只有出现“升级 / 购买 / 解锁 / 提升 / upgrade / purchased / unlocked”这类动词才认，避免把闲聊误判。
- 消息里 **没有数字**（如“你的队伍已解锁锋利”）时按 **+1** 递增。
- 数值只增不减，防止计分板刷新瞬间把等级刷低。

### 洛花星雨（wdsj.net）专项映射

该服的升级提示 **不带数字**，用固定装备名表示等级，已内置：

| 聊天提示 | 识别为 |
|---|---|
| `xxx购买精致护甲` | 保护 1 |
| `xxx购买高级护甲` | 保护 2 |
| `xxx购买特级护甲` | 保护 3 |
| `xxx购买无敌护甲` | 保护 4 |
| `xxx购买磨刀石` | 锋利 1 |
| `xxx购买疯狂矿工` | 挖掘 1 |
| `xxx购买癫狂矿工` | 挖掘 2 |
| `xxx购买铁熔炉` | 熔炉 1 |
| `xxx购买黄金熔炉` | 熔炉 2 |
| `xxx购买钻石熔炉` | 熔炉 3 |
| `xxx购买至尊熔炉` | 熔炉 4 |

`xxx` 是购买者名字，不影响识别；提示里带不带“了”（`购买了`）都能匹配。

> 挖掘等级 **不读药水 buff，也不读镐子自带的效率附魔**：该服的急迫还有别的来源，镐子开局自带效率 I，这两者都不能代表队伍挖掘升级；只认上表的购买提示（疯狂矿工 = 1、癫狂矿工 = 2）。计分板也只认这两个别名，不认单独的“急迫 I / 效率 I”。队友购买「挖掘疲劳陷阱」属于陷阱，不会误触发挖掘等级。

### 换局清零

- 检测到“游戏开始 / 游戏结束 / 本局结束 / 本局胜利 / 本局失败 / 获胜 / 落败 / 你赢了 / 你输了 / Game Over / Victory / Defeat”时清零。
- 切维度、重新进入世界时清零。
- **死亡重生不会清零**。

### 手动校准 / 抓取真实文案

追踪只认它认识的写法。遇到没适配的服务器（包括洛花星雨的某些自定义提示），可以：

| 命令 | 作用 |
|---|---|
| `/bwih` 或 `/bwih status` | 查看四项等级 + 已收到的系统聊天条数（判断聊天钩子是否正常） |
| `/bwih set prot 2` | 强制本次会话保护 = 2（`sharp` / `mining` / `forge` 同理） |
| `/bwih reset` | 清零 |
| `/bwih track off` | 临时关掉自动追踪 |
| `/bwih dump` | 把最近 100 条系统聊天写到 `config/bwinfohud-chat.log` |

`/bwih dump` 是给适配用的：进一局游戏、买一次升级，然后把那份日志发我，就能按该服的真实文案补精确规则（不用再靠猜）。战斗相关命令（`log`、`combat`、`debug`）见[战斗复盘](#combat)。

<a id="config"></a>
## 配置文件

位置：客户端实例目录下 `config/bwinfohud.cfg`

| 键 | 默认 | 说明 |
|---|---|---|
| `enabled` | true | HUD 总开关 |
| `background` | true | 文字背后的深色面板 |
| `labelStyle` | 0 | 标签样式：0 = 中文，1 = P / S / H / R，2 = English |
| `showMining` | true | 检测到挖掘等级时显示 |
| `showForge` | true | 检测到熔炉等级时显示 |
| `anchor` | 4 | 0 左上 / 1 右上 / 2 左下 / 3 右下 / 4 默认[竖排]（625, 295） / 5 默认[横版]（332, 352） |
| `customPosition` | false | 手动拖动过 HUD 后为 true，锚点按钮显示「自定义」 |
| `layout` | 1 | 0 横排单行 / 1 竖排每项一行 |
| `offsetX` / `offsetY` | 625 / 295 | 相对锚点的偏移（GUI 像素） |
| `scale` | 1.0 | 缩放 |
| `tracking.enabled` | true | 聊天 / 计分板队伍升级追踪 |
| `tracking.syncFromItems` | true | 用护甲 / 剑的实际附魔反向校正追踪等级 |
| `tracking.protectionOverride` | -1 | ≥0 时强制保护等级，-1 = 自动 |
| `tracking.sharpnessOverride` | -1 | 同上（锋利） |
| `tracking.miningOverride` | -1 | 同上（挖掘） |
| `tracking.forgeOverride` | -1 | 同上（熔炉） |
| `combat.enabled` | true | 战斗记录与死亡摘要总开关 |
| `combat.writeCsv` | true | 把受击记录写入 `config/bwinfohud/combat` |
| `combat.windowSeconds` | 10 | 死亡摘要的统计窗口，3–30 秒 |
| `combat.summaryStyle` | 0 | 死亡摘要逐刀样式：0 = 详细（每刀一行），1 = 紧凑（按攻击者合并） |

> 早期内部测试版遗留的 `compact / showArmor / showSword / showDamage / showTotal` 已移除，残留键不会影响使用。

<a id="build"></a>
## 从源码构建

需要 **JDK 8**。1.8.9 使用 Gradle 2.14；1.12.2 使用 Gradle 4.10.3。

**1.8.9（仓库根目录）**

```powershell
$env:JAVA_HOME = "<你的 JDK8 目录>"
gradle build          # 产物：build/libs/BedwarsInfoHud-1.8.9-2.2.2.jar
gradle smokeTest      # 无头逻辑测试
```

**1.12.2（`forge-1.12.2` 目录）**

```powershell
$env:JAVA_HOME = "<你的 JDK8 目录>"
gradle -p forge-1.12.2 clean build   # 产物：forge-1.12.2/build/libs/BedwarsInfoHud-1.12.2-2.2.2.jar
gradle -p forge-1.12.2 smokeTest
```

构建脚本已固定：

- 1.8.9：Forge `1.8.9-11.15.1.2318-1.8.9`，MCP mappings `stable_22`
- 1.12.2：Forge `1.12.2-14.23.5.2847`，MCP mappings `stable_39`
- `reobfJar` 输出 srg 名，可直接被 FML / Lunar 的 Forge 加载器加载；1.12.2 的 `build` 会自动触发 reobf

`smokeTest` 覆盖：NBT 附魔、Lore 回退、钻石剑 7.0 / Sharp I 8.25、中英文升级文案、罗马 / 中文 / Unicode 数字、闲聊与玩家聊天排除、对局结束文案识别与战斗统计。

<a id="limits"></a>
## 已知限制

- HUD 钩子用的是 `RenderGameOverlayEvent.Post` + `ElementType.TEXT`（与在 Lunar 下已验证可用的 Lunar Armor Hud 同一套钩子），按 `F1` 隐藏 HUD 时不会绘制。
- 升级追踪是 **文本识别**，不是读服务端数据：服务器把升级信息只写在 GUI 菜单里、聊天和计分板都不出现时无法自动识别，只能用 `/bwih set` 手动校准。
- 等级只在 **真正换局** 时清零：死亡重生不会清（1.8.9 重生会重建 `WorldClient`，因此按维度 / 重新进入世界判断，而不是比较 `world` 对象）。
- 挖掘不读急迫 buff（该服急迫另有来源），只认聊天里的「疯狂矿工 / 癫狂矿工」；熔炉只认「铁 / 黄金 / 钻石 / 至尊熔炉」。`showMining` / `showForge` 可在配置文件中关闭显示；如果 HUD 里这两项一直不出现，先用 `/bwih` 看 `Chat seen` 有没有增长：不增长说明聊天事件没进来，把 `/bwih dump` 的日志发我。
- 熔炉 / 挖掘的原始等级在基地升级处；本模组靠聊天 / 计分板追踪，服务器不播报这两项时 HUD 不会凭空知道，仍需回家确认。
- 实物校验只在“装备附魔比追踪更高”时回写，不自动降级（服务器隐藏 NBT 时无法区分“没升级”和“读不到”）。如果数字比实际高，`/bwih reset` 或换世界会清零。
- 「洛花星雨」的提示已按实际文案内置（精致 / 高级 / 特级 / 无敌护甲、磨刀石、疯狂 / 癫狂矿工、铁 / 黄金 / 钻石 / 至尊熔炉），该服不会播报敌方购买。如果某些服务器把 **敌方** 购买也全服播报，排行榜数字会被敌方买高；遇到这种情况把 `/bwih dump` 的日志发我，我再加队伍过滤。
- 显示的是 **你自己** 的装备与 **本队** 升级，不涉及其他玩家信息。
- 战斗复盘的攻击者由客户端推断，混战可能显示「未知」；只统计「我被打」，不统计「我打对面」；对局结束总结依赖可识别的服务器结束消息。详见[战斗复盘](#combat)。

<a id="license"></a>
## 许可

[MIT License](LICENSE) © 2026 Xi_mizuiro

作者：Xi_mizuiro · 仓库：[Xi-mizuiro/BedwarsInfoHud](https://github.com/Xi-mizuiro/BedwarsInfoHud)

---

<p align="center">
  <sub>如果这个模组帮到了你，欢迎在 GitHub 点一个 Star。</sub>
</p>
