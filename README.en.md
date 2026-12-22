<div align="center">

# Bedwars Info HUD

**A client-side Bedwars information HUD**<br>
Protection, Sharpness, Mining and Forge in one glance — no more memorizing enchantment levels.<br>
Per-hit damage logging added in 2.0.0 for easy review.

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9%20%2F%201.12.2-3C8527?style=flat-square)](https://www.minecraft.net/)
[![Release](https://img.shields.io/github/v/release/Xi-mizuiro/BedwarsInfoHud?style=flat-square&label=release)](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases)
[![License](https://img.shields.io/badge/License-MIT-3DA639?style=flat-square)](LICENSE)

[**Download v2.3.4**](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases/tag/v2.3.4) &nbsp;·&nbsp;
[Install](#install) &nbsp;·&nbsp;
[Keys](#keys) &nbsp;·&nbsp;
[Combat review](#combat) &nbsp;·&nbsp;
[Tracking](#tracking) &nbsp;·&nbsp;
[Config](#config) &nbsp;·&nbsp;
[Build](#build)

[中文](README.md) &nbsp;·&nbsp; **English**

</div>

> **Three-step setup**: download the jar → put it in `mods` → launch the game and press `H` to open settings and drag the layout. Nothing needs to be installed on the server.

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
| **Mining / Forge when detected** | These are normally checked at the base. Once the team tier is detected, the HUD appends it automatically; when it is not detected, it takes no space. Each can be disabled separately in the config file. |
| **Chat + sidebar tracking** | When item enchantments are hidden, team upgrade messages fill the gap. Supports Chinese, English, Roman numerals, Chinese numerals and full-width digits. |
| **Custom upgrade aliases** | For server wording that is not built in, add aliases for Protection / Sharpness / Mining / Forge right in the settings screen; supports auto-detected levels or fixed levels 1–20 and applies immediately. |
| **Item cross-check** | Real enchantments on your armor and sword write back into the tracked tier, so a missed chat message does not leave the HUD stuck on an old value. |
| **Combat review** | Logs every hit you take with damage, source and health change; includes detailed / compact death summaries, match-end damage summaries, CSV logs, public-chat sending and simulated debug tools. |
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

**Horizontal (one row)**

```text
Protection 2   Sharpness 1   Haste 1   Forge 3
```

**Vertical (default, one entry per line)**

```text
Protection 2
Sharpness 1
Haste 1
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

Introduced in 2.0.0 and expanded in 2.2.0. It only records **damage you take**: each health drop becomes one entry, a summary is printed when you die, a match total is printed when the round ends, and records can be exported to CSV. It does not track damage you deal — the client cannot read enemy health, so the result would be unreliable. Enable **Global damage** in settings to use it on other PvP servers/modes, measuring each respawn-to-death life.

**Death summary**

The default style is Detailed (switch to Compact from the settings screen):

```text
[Combat] Last 10 s: 4 hits for 17.0 damage
Life: alive 8.50s · 4 hits · 17.0 dmg · max 5.0 · avg 2.0/s
Hits:
-8.4s Steve -3.5 (20.0→16.5)
-7.9s Steve -4.0 (16.5→12.5)
-5.1s Alex -4.5 (12.5→8.0)
-2.0s arrow -5.0 (8.0→3.0)
Match damage:
Steve 63.0(58%)
Alex 21.0(19%)
Environment 12.0(11%)
Damage types: Melee 50.0(46%) · Arrow 18.0(17%) · Fall 12.0(11%)
Type /bwih log for the hit-by-hit timeline
```

- The `Life overview` line shows the alive duration from the first hit to death (two decimal places), hit count, total damage, highest single hit and average damage per second within the selected scope.
- **Detailed (default)**: the hit section matches the `/bwih log` timeline — one line per hit with relative time, attacker, damage and health before → after; up to the latest 12 hits, with a hint to check the CSV for earlier records.
- **Compact**: groups damage by attacker/source into arrow sequences; consecutive hits from the same target stay on one line, and long lines wrap between hits.
- Both styles underline every hit in the **longest uninterrupted melee combo** (at least 2 hits) inside the summary window.
- The match damage list shows at most **5 rows**: the top 4 specific sources plus an `Other` row when there are more.
- The `Damage types` line shows the top 3 damage types in the window (melee, arrow, explosion, fire, fall, void, poison, etc.) with the rest grouped as `Other`.
- The server already names the killer, so the summary omits killer and weapon and keeps only the damage data.
- The four death-summary modules (Life overview, Hit details, Damage sources, Damage types) can each be toggled in the **Summary modules...** subpage from the settings screen.
- **Hit hint** is off by default; when enabled, each incoming hit briefly shows the source, combo count and damage (no underline, no extra record) and also enables Combat review; drag its preview in the settings screen to move it.

**Match-end summary**

When a recognizable round-end message arrives, chat prints the accumulated match damage once:

```text
[Combat] Match damage summary
10 hits taken, 26.0 damage total
Steve 16.0 (61%)
Alex 10.0 (39%)
```

- Recognizes common endings such as `游戏结束 / 本局结束 / 获胜 / 落败 / 你赢了 / 你输了 / Game Over / Victory / Defeat`, plus a line containing only `胜利 / 失败`; game start, failed purchases and player chat are ignored.
- Printed 5 ticks after the end message so last-moment hits are included. If a death summary is still pending, the death summary is printed first and the match summary follows immediately.
- Printed only once per match; totals are cleared afterwards so they do not leak into the next round, while the last death snapshot stays available to `/bwih log`.
- If the server shows the result as a title or sends the end message after teleporting, returning to the lobby / changing worlds or servers also triggers the match summary automatically.

**Global damage mode**

Enable **Global damage** in the settings screen to use combat review without Bedwars round boundaries, on other PvP servers and modes:

- Every respawn-to-death segment is one life. The death summary covers the whole life (ignoring the 3–30 s window), with headers “This life” and “Life damage”.
- Healing does not offset the total: damage taken during golden apples / regeneration still accumulates, so the total can exceed 20.
- Environmental damage is included and still labelled separately from player sources.
- Bedwars start/end chat is ignored and no match-end summary is emitted. Death, respawn, world/server change, or a lobby/arena teleport ends the current life and starts fresh.
- CSV uses one file per server connection in global mode; `death` rows start their note with `mode=global`.

**Hit timeline**

`/bwih log` prints the latest death record, up to 12 rows per page with time relative to death. The bottom line shows `Page 1/n`; with multiple pages, `[Prev]` / `[Next]` are clickable, and `/bwih log <page>` also works (no buttons on a single page):

```text
In the 10 s before death: 4 hits for 17.0 damage
-8.4s Steve -3.5 (20.0→16.5)
-7.9s Steve -4.0 (16.5→12.5)
-5.1s Alex -4.5 (12.5→8.0)
-2.0s arrow -5.0 (8.0→3.0)
Match damage:
Steve 63.0(58%)
Alex 21.0(19%)
Environment 12.0(11%)
Damage types:
Melee 3 hits 12.0 (71%)
Arrow 1 hit 5.0 (29%)
Page 1/1
```

`/bwih copy` copies the complete latest death record as plain text (no color codes, no pagination), including the life overview, hits, damage totals and damage types. Simulated records keep the `[Combat (sim)]` marker, so the result can be pasted straight into chat or notes.

`/bwih send` compresses the latest death summary into one public-chat message (life overview + top damage sources/types, stripped of color codes and kept within 100 characters); repeat sends within 3 seconds are blocked. `/bwih send full` sends the complete summary line by line (header, life overview, hits, damage totals, damage types) with 2 seconds between lines by default (adjustable from 0.5–5.0 s via the “Send interval” slider in settings or `combat.sendFullInterval` in the config), and `/bwih send cancel` stops an active broadcast. Both send commands prepend the optional fixed prefix (“Send prefix...” in settings or `combat.sendPrefix` in the config; enter `!` on servers that require it to post publicly; blank = off, up to 16 characters, and the final message is still capped at 100 characters). You can also pass a one-time prefix directly in the command: `/bwih send !` or `/bwih send full !`; it applies to that send only and overrides the configured prefix, while omitting it uses the configured prefix. Sending always includes all modules regardless of the summary-module toggles; rapid sending may trigger a server's anti-spam limits.

**CSV**

One file per match (one per server connection in global mode): `config/bwinfohud/combat/combat-YYYYMMDD-HHmmss-SSS.csv`, UTF-8 with BOM, opens directly in Excel. Columns: time, event, attacker, damage, health before, health after, distance, source, weapon, notes; global-mode `death` rows use `mode=global;hits=...;total=...` in notes.

**How attribution works**

- **Damage**: the health difference sent by the server — the real value after armor, Protection and Resistance; the client records exactly what the server sends.
- **Attacker**: scored from swing animation + distance + facing + line of sight + knockback direction. If the top score is too low or its lead over the runner-up is too small, the hit is recorded as `Unknown` rather than guessing a name.
- **Arrow / fireball / snowball**: identified from projectile position and velocity; the shooter cannot be reliably read on the client, so most projectile hits only record the source.
- **Fall / fire / lava / poison / wither / void**: classified from player state and tracked separately from player rankings.
- **Teammates**: players on your scoreboard team are excluded (Bedwars disables friendly fire), avoiding false attribution when a teammate swings nearby.

**Commands**

| Command | Purpose |
|---|---|
| `/bwih log` | Hit timeline of the latest death + match damage + damage-type breakdown, up to 12 rows per page; shows session totals when there is no death snapshot |
| `/bwih log <page>` | Show a specific timeline page (or click Prev / Next at the bottom) |
| `/bwih log clear` | Clear current combat records, match totals and the death snapshot |
| `/bwih copy` | Copy the complete latest death record as plain text (life overview, hits, damage totals and damage types) |
| `/bwih send [prefix]` | Send the latest death summary as one public-chat line (plain text, within 100 characters, 3 s cooldown); optional one-time prefix, e.g. `/bwih send !` |
| `/bwih send full [prefix]` | Send the complete death summary line by line (configurable interval, default 2 s); optional one-time prefix, e.g. `/bwih send full !` |
| `/bwih send cancel` | Cancel an active full-summary broadcast |
| `/bwih combat on\|off` | Toggle combat review (no argument means `on`); when off, listeners are unregistered and no combat-related overhead remains |
| `/bwih debug hit <damage> [attacker] [source]` | Simulate one hit (attacker is required before specifying a source) |
| `/bwih debug combo [attacker] [hits]` | Simulate a combo from one attacker (2–10 hits, default 3) |
| `/bwih debug mixed` | Simulate a two-player fight |
| `/bwih debug match` | Generate a full sample match and print a simulated death summary |
| `/bwih debug death` | Trigger a death summary from the current simulated records |
| `/bwih debug clear` | Clear simulated records and combat data |

**Debug tools**

In the settings screen, hold `Shift` and right-click **Done** to open the hidden debug page, then click **Combat debug**: simulate melee / arrow / fall hits, same-attacker combos, a two-player fight, a full match sample, a simulated death and clearing records. Simulated data runs through the real pipeline; summaries triggered this way are labelled `[Combat (sim)]` so they cannot be confused with real reviews.

**Known limitations**

- Attacker attribution is inferred on the client: 1v1 melee is mostly accurate; with several players stacked on you it may show `Unknown` or misattribute to another nearby player.
- Only records damage you take, not damage you deal.
- In global mode each death settles the current life and resets it; a server that respawns instantly with no observable change in health, world or position may skip that death summary.
- The match-end summary recognizes server end / victory messages; if the result is shown as a title or the end message arrives after teleporting, it is also emitted when returning to the lobby, changing worlds or switching servers.
- Match totals are cleared after a summary or when a new round starts; death and respawn do not reset them. If damage is still unsummarised when switching servers, the summary is emitted once the new server is ready.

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
| **1.8.9** | [BedwarsInfoHud-1.8.9-2.3.4.jar](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases/download/v2.3.4/BedwarsInfoHud-1.8.9-2.3.4.jar) | Lunar Client 1.8.9: `%USERPROFILE%\.lunarclient\profiles\1.8\mods\forge-1.8.9\`<br>Regular Forge 1.8.9: `%APPDATA%\.minecraft\mods\` |
| **1.12.2** | [BedwarsInfoHud-1.12.2-2.3.4.jar](https://github.com/Xi-mizuiro/BedwarsInfoHud/releases/download/v2.3.4/BedwarsInfoHud-1.12.2-2.3.4.jar) | Lunar Client 1.12.2: `%USERPROFILE%\.lunarclient\profiles\1.12\mods\forge-1.12.2\`<br>Regular Forge 1.12.2: `%APPDATA%\.minecraft\mods\` |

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

- Drag the preview to move the HUD. While dragging, the HUD snaps to the nearest screen corner (right-aligned on the right, bottom-aligned at the bottom), so longer labels or extra rows always expand inward and never leave the screen. After dragging, the anchor button shows **Custom**; click it again to cycle through six presets: Top Left → Top Right → Bottom Left → Bottom Right → Default [Vertical] → Default [Horizontal].
- The HUD is always clamped inside the visible screen area; near the right or bottom edge it shifts inward when its content grows wider or taller instead of being clipped.
- **Default [Vertical]** switches back to the vertical layout and restores the built-in 625, 295 position.
- **Default [Horizontal]** switches to the horizontal layout and restores the built-in 332, 352 position.
- Scale slider (vanilla button textures, 0.3–3.0, draggable).
- The main panel is grouped: the HUD group holds Enable/Background, Anchor/Labels, Layout/Team upgrade tracking, the scale slider and the **Custom aliases...** subpage entry; the Combat review group holds Combat review/Global damage (auto-enables Combat review and measures each whole life), Hit hint (off by default; turning it on enables Combat review), summary window slider (3–30 s; shows “Scope: full life” and is disabled in global mode), CSV log toggle (requires Combat review), Open Damage Logs Folder and the **Summary & sending...** subpage entry; **Reset** and **Done** sit at the bottom.
- **Summary & sending...** collects summary style (Detailed / Compact), summary modules (toggle Life overview / Hit details / Damage sources / Damage types), public send interval (0.5–5.0 s, default 2 s, used by `/bwih send full`) and send prefix (fixed public-chat prefix, e.g. `!`; blank turns it off).
- Hovering over **CSV log**, **Global damage**, **Hit hint**, **Summary window**, **Summary & sending**, **Team upgrade tracking** or **Custom aliases** on the main panel, or **Summary style**, **Summary modules**, **Send interval** or **Send prefix** in the subpage, shows a short tooltip (the Summary style tooltip uses plain white text).
- Toggle the HUD background and team upgrade tracking.
- Switch between horizontal and vertical layouts (defaults to vertical).
- Switch labels between Chinese, Short and English.
- The settings screen follows Minecraft's language; English displays the English menu.
- Reset all settings (next to **Done**, with a second-click confirmation within 3 seconds).
- The control panel is centered, with subtle divider lines and spacing between groups; on short screens or high GUI scales it tightens row spacing and hides the bottom hint. While dragging the HUD, the panel eases out and eases back in when you release, so it does not cover the preview.
- Changes are written to the config file immediately.
- Debug entry: hold `Shift` and right-click **Done** to open the hidden debug page (see [Combat review](#combat)).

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

### Custom upgrade aliases

For server upgrade wording that is not built in, press `H` and open **Custom aliases...** to add, review or remove aliases in-game; click a list row to load it into the form (the button becomes **Save changes**; rename, retype or re-level it, or press `Esc` to cancel editing), or use **Copy all** / **Paste import** to back up, share or batch import aliases in `aliases.txt` format (same type and name updates; `#` comments and blank lines are ignored); or edit `config/bwinfohud/aliases.txt` directly (UTF-8, read once at startup; changes made in the settings screen or via commands apply immediately; Reset Settings does not clear aliases).

- **Four types**: Protection / Sharpness / Mining / Forge (`protection` / `sharpness` / `mining` / `forge` in the file).
- **Auto level** (default): reads the level after the alias (Arabic / Roman / Chinese numerals); when the line is an upgrade message without a number, it adds +1. Example: `protection=圣盾` recognizes `队伍升级：圣盾 III` as Protection 3.
- **Fixed level**: binds an alias to level 1–20; the message does not need a number. Example: `protection=精致护甲|1` or `/bwih alias add protection 精致护甲 1`.
- **Matching rules**: aliases are 2–32 characters, scoped by type, case-insensitive for English and ignore color codes; when several aliases match, the longest wins; failure messages (such as "购买失败" / "insufficient") and the Mining Fatigue trap never raise a tier; custom Mining aliases count as explicit evidence in both chat and the sidebar.
- Up to 64 aliases; alias text cannot contain `=`, `|` or control characters.

| Command | Purpose |
|---|---|
| `/bwih alias list` | Show all configured aliases (`/bwih alias` works too) |
| `/bwih alias add <prot\|sharp\|mining\|forge> <alias> [level]` | Add or update an alias; omit the level for auto detection or pass 1–20 for a fixed level |
| `/bwih alias remove <prot\|sharp\|mining\|forge> <alias>` | Remove an alias |
| `/bwih alias clear` | Clear all custom aliases |

### Round reset

- Resets on "game start / game end / game over / round end / round won / round lost / victory / defeat / you win / you lose / Game Over".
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

`/bwih dump` is for adding server support: play a round, buy an upgrade, then send me that log so I can add exact rules for that server's wording (no more guessing). Combat commands (`log`, `copy`, `send`, `combat`, `debug`) are listed under [Combat review](#combat).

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
| `combat.enabled` | true | Master switch for combat logging and summaries |
| `combat.writeCsv` | true | Write hit records to `config/bwinfohud/combat` |
| `combat.windowSeconds` | 10 | Death summary window, 3–30 seconds |
| `combat.sendFullInterval` | 2 | Interval between lines for `/bwih send full`, 0.5–5.0 seconds |
| `combat.sendPrefix` | "" | Fixed prefix prepended to each public-chat send (e.g. `!`); blank = none, up to 16 characters |
| `combat.summaryStyle` | 0 | Death summary hit style: 0 = detailed (one line per hit), 1 = compact (grouped by attacker) |
| `combat.summaryShowOverview` | true | Show the life overview in the death summary |
| `combat.summaryShowHits` | true | Show hit details in the death summary |
| `combat.summaryShowTotals` | true | Show damage source shares in the death summary |
| `combat.summaryShowTypes` | true | Show damage type shares in the death summary |
| combat.globalDamageMode | false | Global PvP mode: measure each respawn-to-death life, ignoring Bedwars round boundaries |
| combat.showHitHint | false | Hit hint: briefly show source, combo and damage on each hit; drag its preview in settings to move it (requires Combat review) |
| `combat.hitHintX` | -1 | Hit hint horizontal centre (0–1 screen ratio); -1 = default centre |
| `combat.hitHintY` | -1 | Hit hint vertical centre (0–1 screen ratio); -1 = default above hotbar |

> Legacy internal-test keys `compact / showArmor / showSword / showDamage / showTotal` have been removed; leftover keys are ignored.

<a id="build"></a>
## Build from source

Requires **JDK 8**. 1.8.9 uses Gradle 2.14; 1.12.2 uses Gradle 4.10.3.

**1.8.9 (repository root)**

```powershell
$env:JAVA_HOME = "<your JDK 8 directory>"
gradle build          # output: build/libs/BedwarsInfoHud-1.8.9-2.3.4.jar
gradle smokeTest      # headless logic tests
```

**1.12.2 (`forge-1.12.2` directory)**

```powershell
$env:JAVA_HOME = "<your JDK 8 directory>"
gradle -p forge-1.12.2 clean build   # output: forge-1.12.2/build/libs/BedwarsInfoHud-1.12.2-2.3.4.jar
gradle -p forge-1.12.2 smokeTest
```

The build is pinned to:

- 1.8.9: Forge `1.8.9-11.15.1.2318-1.8.9`, MCP mappings `stable_22`
- 1.12.2: Forge `1.12.2-14.23.5.2847`, MCP mappings `stable_39`
- `reobfJar` outputs srg names, ready for FML / Lunar's Forge loader; the 1.12.2 `build` triggers reobf automatically

`smokeTest` covers NBT enchantments, lore fallback, diamond sword 7.0 / Sharp I 8.25, Chinese and English upgrade messages, Roman / Chinese / Unicode numerals, casual chat exclusion, match-end message detection, combat statistics, and language-file key / placeholder consistency.

<a id="limits"></a>
## Known limitations

- The HUD hook uses `RenderGameOverlayEvent.Post` + `ElementType.TEXT` (the same hook used by Lunar Armor Hud, verified under Lunar). Pressing `F1` hides the HUD.
- Upgrade tracking is **text recognition**, not a server data feed. If a server only writes upgrades inside a GUI menu and never in chat or the sidebar, the mod cannot detect them automatically; use `/bwih set` to calibrate manually.
- Tiers only reset on a **real round change**: death and respawn do not reset (1.8.9 respawn recreates `WorldClient`, so the mod checks dimension / re-entry rather than comparing the `world` object).
- Mining does not read Haste buffs (on this server Haste has another source); it only accepts the "Maniac Miner / Frenzied Miner" chat messages. Forge only accepts "Iron / Gold / Diamond / Supreme Forge". `showMining` / `showForge` can hide them in the config file. If either never appears, run `/bwih` and check whether `Chat seen` increases. If it does not, the chat event is not reaching the mod; send me the `/bwih dump` log.
- The base forge / mining upgrade tiers are physically at the base. The mod relies on chat / sidebar tracking; if the server does not announce these two, the HUD cannot know them and you still need to check at the base.
- Item cross-check only writes back when the item enchantment is **higher** than the tracked value; it does not automatically lower a tier (when the server hides NBT, "not upgraded" and "cannot read" look the same). If a value is too high, use `/bwih reset` or change worlds.
- The Luohua Xingyu messages are built in from the actual wording (Fine / Advanced / Super / Supreme armor, Whetstone, Maniac / Frenzied Miner, Iron / Gold / Diamond / Supreme Forge). This server does not broadcast enemy purchases. If another server broadcasts **enemy** purchases globally, the tracked numbers can be raised by the enemy; send me the `/bwih dump` log and I will add team filtering.
- The HUD shows **your own** gear and **your team's** upgrades only. It does not read other players' information.
- Combat attacker attribution is inferred on the client and may show `Unknown` in messy fights; only damage you take is counted; the match-end summary relies on a recognizable server end message. See [Combat review](#combat).

<a id="license"></a>
## License

[MIT License](LICENSE) © 2026 Xi_mizuiro

Author: Xi_mizuiro · Repository: [Xi-mizuiro/BedwarsInfoHud](https://github.com/Xi-mizuiro/BedwarsInfoHud)

---

<p align="center">
  <sub>If this mod helps you, consider leaving a Star on GitHub.</sub>
</p>
