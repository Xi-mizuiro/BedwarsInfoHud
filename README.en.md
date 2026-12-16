<div align="center">

# Bedwars Info HUD

**A client-side Bedwars information HUD**<br>
Protection, Sharpness, Mining and Forge in one glance — no more memorizing enchantment levels.

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9%20%2F%201.12.2-3C8527?style=flat-square)](https://www.minecraft.net/)
[![Release](https://img.shields.io/github/v/release/Xi-mizuiro/BedwarsInfoHud?style=flat-square&label=release)](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases)
[![License](https://img.shields.io/badge/License-MIT-3DA639?style=flat-square)](LICENSE)

[**Download v2.2.0**](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases/tag/v2.2.0) &nbsp;·&nbsp;
[Install](#install) &nbsp;·&nbsp;
[Keys](#keys) &nbsp;·&nbsp;
[Tracking](#tracking) &nbsp;·&nbsp;
[Config](#config) &nbsp;·&nbsp;
[Build](#build)

[中文](README.md) &nbsp;·&nbsp; **English**

</div>

> **Three-step setup**: download the jar → put it in `mods` → launch the game and press `H` to adjust the layout. Nothing needs to be installed on the server.

---

<details>
<summary><strong>Contents</strong></summary>

- [Features](#features)
- [What it shows](#display)
- [Combat review](#combat)
- [Where the levels come from](#sources)
- [Install](#install)
- [Keys and settings](#keys)
- [Team upgrade tracking](#tracking)
- [Config file](#config)
- [Build from source](#build)
- [Known limitations](#limits)
- [License](#license)

</details>

<a id="features"></a>
## Features

| Feature | Description |
|---|---|
| **One team Protection level** | Bedwars protection is a team-wide upgrade, so the HUD shows one total level instead of splitting it across helmet, chestplate, leggings and boots. |
| **Held sword Sharpness** | Reads the Sharpness level of the sword in your hand and updates when you switch weapons. |
| **Mining / Forge when detected** | These are normally checked at the base. Once the team tier is detected, the HUD appends it automatically; when it is not detected, it takes no space. Each can be disabled separately in the settings. |
| **Chat + sidebar tracking** | When item enchantments are hidden, team upgrade messages fill the gap. Supports Chinese, English, Roman numerals, Chinese numerals and full-width digits. |
| **Item cross-check** | Real enchantments on your armor and sword write back into the tracked tier, so a missed chat message does not leave the HUD stuck on an old value. |
| **Combat review (2.0.0)** | Records every hit you take with its source, prints a death summary (combo, window damage, session totals) and writes a CSV for after-action review. |
| **Lightweight and client-side** | No packet changes, no protocol changes and no server installation. It loads directly from Lunar Client 1.8.9 / 1.12.2's Forge mod folder. |

<p align="center">
  <img src="docs/images/hud.png" width="75" alt="Vertical HUD with short labels">
</p>

<p align="center">
  <sub>Vertical layout / short labels</sub>
</p>

<blockquote align="center">
  <sub>The screenshot uses a custom font pack; the actual font follows your client settings.</sub>
</blockquote>

<a id="display"></a>
## What it shows

Two layouts, switched from the settings screen opened with `H`:

**Horizontal (default, one row)**

```text
Protection 2   Sharpness 1   Forge 3
```

**Vertical (one entry per line)**

```text
Protection 2
Sharpness 1
Forge 3
```

**Short mode** (cycle the "Labels" button to `Short`; `P` = Protection, `S` = Sharpness, `H` = Mining, `R` = Forge)

```text
P 2   S 1   H 1   R 1
```

**English mode** (cycle the "Labels" button to `English`; labels are always English)

```text
Protection 2   Sharpness 1   Haste 1   Forge 1
```

- **Protection**: Bedwars armor protection is a team-wide upgrade, so the HUD shows **one level** (I–IV → 1–4), not one value per armor piece.
- **Sharpness**: the Sharpness level of the sword in your hand.
- **Mining / Forge**: appended automatically once the team tier is detected. These are normally checked at the base; the HUD lets you see them without going back. When not detected, they take no space (and can be disabled in the config).
- **Number transition animation**: the old number fades out and slides left, while the new number fades in from the right and settles into place. Each step takes 250 ms; multi-level jumps (such as 0 → 2) play every intermediate step. It runs on upgrades, downgrades and new-round resets.
- **Level colors**: 0 dark gray / 1 white / 2 gold / 3 cyan / 4 red / 5+ purple.

<a id="combat"></a>
## Combat review

2.0.0 adds a client-side damage log for after-action review. It reads the health the server sends to your client, so damage numbers are post-armor and match your hearts bar.

- **Attribution**: melee hits are matched to the nearest player in front of you using swing animation, distance, facing, line of sight and knockback direction. A candidate must clear a score threshold and lead the runner-up; otherwise the hit is logged as `Unknown` instead of guessing. Teammates (scoreboard team) are excluded; projectiles and environmental damage get their own labels.
- **Death summary**: about one second after you die, chat shows the last 10 seconds as a per-hit damage list in chronological order, starting a new line whenever the attacker or source changes. Long lines wrap between hits so they stay inside the chat box; the longest uninterrupted combo is underlined. Per-player match totals follow, also one row per player/source. The server kill feed already names the killer, so the summary does not repeat it.
- **Commands**: `/bwih log` prints the last death as a hit-by-hit timeline (up to 12 hits); `/bwih log clear` resets it; `/bwih combat on|off` toggles recording.
- **CSV**: each session writes `config/bwinfohud/combat/combat-<timestamp>.csv` (UTF-8 with BOM, Chinese headers), one row per hit, so you can analyze it in a spreadsheet.
- **Cost**: one health comparison per client tick, scanning at most 16 nearby players only when damage is detected. No packets are added or modified.
- **Config**: `combat.enabled` (default true), `combat.writeCsv` (default true), `combat.windowSeconds` (3–30, default 10).

> The attacker is inferred from client-visible signals only; a hit from behind or from outside view range can be labelled `Unknown` or, rarely, attributed to the wrong nearby player.

<a id="sources"></a>
## Where the levels come from

The HUD takes the **maximum** of three sources. If one source cannot be read, it does not overwrite an existing level with 0:

| Source | Description |
|---|---|
| **Real item enchantments (NBT)** | Reads enchantment levels directly from your armor and held weapon. Servers such as Hypixel send real enchantment data, so reading the item is enough. |
| **Name / lore text** | Recognizes text such as `Protection IV` and `Sharpness II`, for servers that hide NBT but keep lore. |
| **Team upgrade tracking** | Team upgrade messages from chat and the sidebar scoreboard; see [Team upgrade tracking](#tracking). |

> Why take the maximum: some Chinese servers hide NBT and only announce "your team upgraded Sharpness"; tracking fills the gap. When both sources agree, the level is not counted twice.

**Two-way check**: real enchantments on your gear also **write back** into the tracked state. If your armor reads Protection 2 and your sword reads Sharpness 1, the tracker is raised to 2 / 1 even if a chat message was missed or filtered. `/bwih status` and the HUD will not stay on an old value.

This behavior is controlled by `tracking.syncFromItems` (enabled by default).

<a id="install"></a>
## Install

Download the jar for your version, put it in the matching folder and restart the client:

| Version | Download | Folder |
|---|---|---|
| **1.8.9** | [BedwarsInfoHud-1.8.9-2.2.0.jar](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases/download/v2.2.0/BedwarsInfoHud-1.8.9-2.2.0.jar) | Lunar Client 1.8.9: `%USERPROFILE%\.lunarclient\profiles\1.8\mods\forge-1.8.9\`<br>Regular Forge 1.8.9: `%APPDATA%\.minecraft\mods\` |
| **1.12.2** | [BedwarsInfoHud-1.12.2-2.2.0.jar](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases/download/v2.2.0/BedwarsInfoHud-1.12.2-2.2.0.jar) | Lunar Client 1.12.2: `%USERPROFILE%\.lunarclient\profiles\1.12\mods\forge-1.12.2\`<br>Regular Forge 1.12.2: `%APPDATA%\.minecraft\mods\` |

Both 1.8.9 and 1.12.2 include combat review.

Lunar Client only needs the matching jar in its Forge mod folder; Forge does not need to be installed separately.

This is a client-side-only mod. The server does not need to install anything.

<a id="keys"></a>
## Keys and settings

| Default key | Action | Notes |
|---|---|---|
| Unbound | Toggle the HUD | Bind it under **Options → Controls → Bedwars Info HUD** |
| `H` | Open the HUD settings screen | Same key category |

Rebind: Minecraft **Options → Controls → Bedwars Info HUD**.

You can also select **Bedwars Info HUD** in Forge's **Mods** list and click **Config** to open the same screen. **Done** or `Esc` returns to the mod list.

The settings screen supports:

- Drag the preview to move the HUD. After dragging, the anchor button shows **Custom**; click it again to cycle through six presets: Top Left → Top Right → Bottom Left → Bottom Right → Default [Vertical] → Default [Horizontal].
- **Default [Vertical]** switches back to the vertical layout and restores the built-in 625, 295 position.
- **Default [Horizontal]** switches to the horizontal layout and restores the built-in 332, 352 position.
- Scale slider (vanilla button textures, 0.3–3.0, draggable).
- Combat review toggle, CSV log toggle (requires Combat review), and summary window slider (3–30 s).
- Hovering over **CSV log** or **Team upgrade tracking** shows a short tooltip.
- Toggle the HUD background and team upgrade tracking.
- Switch between horizontal and vertical layouts (defaults to vertical).
- Defaults to the **Default [Vertical]** anchor (625, 295).
- Switch labels between Chinese, Short and English.
- The settings screen follows Minecraft's language; English displays the English menu.
- Reset all settings (next to **Done**, with a second-click confirmation within 3 seconds).
- The control panel is centered. While dragging the HUD, it eases out; it eases back in when you release, so it does not cover the preview.
- Changes are written to the config file immediately.

<p align="center">
  <img src="docs/images/settings.png" width="420" alt="Chinese settings screen">
  &nbsp;&nbsp;
  <img src="docs/images/settings-en.png" width="420" alt="English settings screen">
</p>

<p align="center">
  <sub>Lunar Client 1.8.9 in-game settings · Chinese / English</sub>
</p>

<a id="tracking"></a>
## Team upgrade tracking

The mod listens in two places; a recognizable upgrade message in either one is enough:

- **System chat**: `ClientChatReceivedEvent` (lines starting with a player name such as `<name>` are skipped).
- **Sidebar scoreboard**: scans the sidebar once per second for lines such as `Protection: III` or `Sharpness II`.

Parsing rules (`UpgradeParser`, independent of the server):

| Stat | Chinese keywords | English keywords |
|---|---|---|
| Protection | 保护、护甲保护 | protection, reinforced armor |
| Sharpness | 锋利 | sharpness, sharpened swords |
| Mining | 挖掘、急迫、挖掘加速 | haste, maniac miner |
| Forge | 熔炉、冶炼 | forge |

- Levels support **Arabic numerals / Roman numerals / Chinese numerals**, plus Unicode Roman numerals such as `Ⅰ Ⅱ Ⅲ` and full-width digits.
- A line is only accepted when it contains an upgrade verb such as "升级 / 购买 / 解锁 / 提升 / upgrade / purchased / unlocked", which avoids treating casual chat as an upgrade.
- If the message has **no number** (for example "your team unlocked Sharpness"), the level is incremented by **+1**.
- Values never decrease, which prevents a sidebar refresh from briefly lowering the tier.

### Luohua Xingyu (wdsj.net) mappings

This server does not include numbers in its upgrade messages; fixed item names represent the tier. These mappings are built in:

| Chat message | Recognized as |
|---|---|
| `xxx购买精致护甲` | Protection 1 |
| `xxx购买高级护甲` | Protection 2 |
| `xxx购买特级护甲` | Protection 3 |
| `xxx购买无敌护甲` | Protection 4 |
| `xxx购买磨刀石` | Sharpness 1 |
| `xxx购买疯狂矿工` | Mining 1 |
| `xxx购买癫狂矿工` | Mining 2 |
| `xxx购买铁熔炉` | Forge 1 |
| `xxx购买黄金熔炉` | Forge 2 |
| `xxx购买钻石熔炉` | Forge 3 |
| `xxx购买至尊熔炉` | Forge 4 |

`xxx` is the buyer's name and does not affect recognition. Both `购买` and `购买了` are accepted.

> Mining **does not read potion buffs or the pickaxe's built-in Efficiency enchantment**: on this server, Haste can come from other sources and the pickaxe starts with Efficiency I, so neither proves a team mining upgrade. Only the purchase messages above count (Maniac Miner = 1, Frenzied Miner = 2). The sidebar also only accepts those two aliases, not a bare "Haste I" or "Efficiency I". Buying the Mining Fatigue trap never raises the mining tier.

### Round reset

- Resets on "game start / game end / victory / defeat / you win / you lose / Game Over".
- Resets when changing dimensions or re-entering a world.
- **Death and respawn do not reset the tiers.**

### Manual calibration / capturing real messages

Tracking only understands the messages it knows. For a server that is not covered yet (including some custom Luohua messages), use:

| Command | Purpose |
|---|---|
| `/bwih` or `/bwih status` | Show the four tiers and the number of system chat lines received (to verify the chat hook). |
| `/bwih set prot 2` | Force Protection = 2 for this session (`sharp` / `mining` / `forge` work the same way). |
| `/bwih reset` | Clear the tracked tiers. |
| `/bwih track off` | Temporarily disable automatic tracking. |
| `/bwih dump` | Write the last 100 system chat lines to `config/bwinfohud-chat.log`. |

`/bwih dump` is for adding server support: play a round, buy an upgrade, then send me that log so I can add exact rules for that server's wording (no more guessing).

<a id="config"></a>
## Config file

Location: `config/bwinfohud.cfg` in the client instance directory.

| Key | Default | Description |
|---|---|---|
| `enabled` | true | Master HUD switch |
| `background` | true | Dark panel behind the HUD text |
| `labelStyle` | 0 | Label style: 0 = Chinese, 1 = P / S / H / R, 2 = English |
| `showMining` | true | Show the mining tier once detected |
| `showForge` | true | Show the forge tier once detected |
| `anchor` | 4 | 0 top left / 1 top right / 2 bottom left / 3 bottom right / 4 Default [Vertical] (625, 295) / 5 Default [Horizontal] (332, 352) |
| `customPosition` | false | True after the HUD is dragged; the anchor button then shows "Custom" |
| `layout` | 1 | 0 one horizontal row / 1 one entry per line |
| `offsetX` / `offsetY` | 625 / 295 | Offset from the anchor, in GUI pixels |
| `scale` | 1.0 | HUD scale |
| `tracking.enabled` | true | Chat / sidebar team upgrade tracking |
| `tracking.syncFromItems` | true | Cross-check tracked tiers against real armor / sword enchantments |
| `tracking.protectionOverride` | -1 | Force protection when ≥ 0; -1 = automatic |
| `tracking.sharpnessOverride` | -1 | Same for Sharpness |
| `tracking.miningOverride` | -1 | Same for Mining |
| `tracking.forgeOverride` | -1 | Same for Forge |

> Legacy internal-test keys `compact / showArmor / showSword / showDamage / showTotal` have been removed; leftover keys are ignored.

<a id="build"></a>
## Build from source

Requires **JDK 8**. 1.8.9 uses Gradle 2.14; 1.12.2 uses Gradle 4.10.3.

**1.8.9 (repository root)**

```powershell
$env:JAVA_HOME = "<your JDK 8 directory>"
gradle build          # output: build/libs/BedwarsInfoHud-1.8.9-2.2.0.jar
gradle smokeTest      # headless logic tests (enchantments / lore / upgrade parsing)
```

**1.12.2 (`forge-1.12.2` directory)**

```powershell
$env:JAVA_HOME = "<your JDK 8 directory>"
gradle -p forge-1.12.2 clean build   # output: forge-1.12.2/build/libs/BedwarsInfoHud-1.12.2-2.2.0.jar
gradle -p forge-1.12.2 smokeTest
```

The build is pinned to:

- 1.8.9: Forge `1.8.9-11.15.1.2318-1.8.9`, MCP mappings `stable_22`
- 1.12.2: Forge `1.12.2-14.23.5.2847`, MCP mappings `stable_39`
- `reobfJar` outputs srg names, ready for FML / Lunar's Forge loader; the 1.12.2 `build` triggers reobf automatically

`smokeTest` covers NBT enchantments, lore fallback, diamond sword 7.0 / Sharp I 8.25, Chinese and English upgrade messages, Roman / Chinese / Unicode numerals, casual chat exclusion, and language-file key / placeholder consistency.

<a id="limits"></a>
## Known limitations

- The HUD hook uses `RenderGameOverlayEvent.Post` + `ElementType.TEXT` (the same hook used by Lunar Armor Hud, verified under Lunar). Pressing `F1` hides the HUD.
- Upgrade tracking is **text recognition**, not a server data feed. If a server only writes upgrades inside a GUI menu and never in chat or the sidebar, the mod cannot detect them automatically; use `/bwih set` to calibrate manually.
- Tiers only reset on a **real round change**: death and respawn do not reset (1.8.9 respawn recreates `WorldClient`, so the mod checks dimension / re-entry rather than comparing the `world` object).
- Mining does not read Haste buffs (on this server Haste has another source); it only accepts the "Maniac Miner / Frenzied Miner" chat messages. Forge only accepts "Iron / Gold / Diamond / Supreme Forge". If either never appears, run `/bwih` and check whether `Chat seen` increases. If it does not, the chat event is not reaching the mod; send me the `/bwih dump` log.
- The base forge / mining upgrade tiers are physically at the base. The mod relies on chat / sidebar tracking; if the server does not announce these two, the HUD cannot know them and you still need to check at the base.
- Item cross-check only writes back when the item enchantment is **higher** than the tracked value; it does not automatically lower a tier (when the server hides NBT, "not upgraded" and "cannot read" look the same). If a value is too high, use `/bwih reset` or change worlds.
- The Luohua Xingyu messages are built in from the actual wording (Fine / Advanced / Super / Supreme armor, Whetstone, Maniac / Frenzied Miner, Iron / Gold / Diamond / Supreme Forge). This server does not broadcast enemy purchases. If another server broadcasts **enemy** purchases globally, the tracked numbers can be raised by the enemy; send me the `/bwih dump` log and I will add team filtering.
- The HUD shows **your own** gear and **your team's** upgrades only. It does not read other players' information.

<a id="license"></a>
## License

[MIT License](LICENSE) © 2026 Xi_mizuiro

Author: Xi_mizuiro · Repository: [Xi-mizuiro/BedwarsInfoHud](https://github.com/Xi-mizuiro/BedwarsInfoHud)

---

<p align="center">
  <sub>If this mod helps you, consider leaving a Star on GitHub.</sub>
</p>
