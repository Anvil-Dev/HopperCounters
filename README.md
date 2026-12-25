# HopperCounters

Carpet & TIS **Hopper Counters** (`/counter`, `/xcounter`) and Hopper/Minecart server rules for **Minecraft 26.4.1 / NeoForge 26.4.1.5-beta**, built on **RollingGate 1.2.0** and **AnvilLib 2.0.1**.

面向 **Minecraft 26.4.1 / NeoForge 26.4.1.5-beta** 的 Carpet 与 TIS **漏斗计数器**（`/counter`、`/xcounter`）及漏斗/漏斗矿车服务端规则模组，基于 **RollingGate 1.2.0** 构建。

## Server Rules (`@RGServerRules("hopper_counters")`)

| Rule / 规则 | Default | Description / 说明 |
| --- | --- | --- |
| `hopperCounters` | `false` | Hoppers (and NeoForge item pipes via `Capabilities.Item.BLOCK`) pointing into colored wool count & void items by color. / 指向彩色羊毛的漏斗与管道按颜色统计并销毁物品。 |
| `hopperCountersUnlimitedSpeed` | `false` | Counter hoppers process full stacks per tick with zero cooldown. / 计分漏斗每刻无冷却处理整组物品。 |
| `hopperNoItemCost` | `false` | Hoppers do not consume source items when transferring. / 漏斗转移时不消耗源物品。 |
| `hopperSuctionDisabled` | `false` | Disables hopper & hopper minecart dropped-item entity suction. / 禁用漏斗及漏斗矿车吸取掉落物。 |
| `hopperMinecartItemTransfer` | `false` | Hopper minecarts directly push items into adjacent containers or wool counters. / 漏斗矿车直接向相邻容器或羊毛计数器输出物品。 |

## Commands / 命令

### `/counter`
- `/counter` — List all active color counters and items/hour rates.
- `/counter <color>` — Detailed per-item breakdown and game-time items/hour rate.
- `/counter <color> realtime` — Detailed breakdown using wall-clock time.
- `/counter <color> reset` / `/counter reset` — Reset a single color or all counters.

### `/xcounter`
- `/xcounter` — Show extended status, broadcast config, and active counters.
- `/xcounter compare <color1> <color2> [realtime]` — Compare rates, delta, and ratio between two colors.
- `/xcounter broadcast <on|off|realtime|gametime|interval <ticks>|color <color|all>>` — Configure periodic server-wide rate broadcasts.
- `/xcounter reset <color> [<item>]` — Reset an entire color counter or a single specific item entry.
