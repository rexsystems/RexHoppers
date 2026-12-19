<p align="center">
  <img src=".github/icon.png" alt="RexHoppers" width="160">
</p>

# RexHoppers

Upgradeable hoppers for Paper, Purpur and Folia. Chunk hoppers that catch every item before it touches the ground, mob hoppers that keep the drops and the XP, farm hoppers that only take crops, and fast hoppers with their own storage, filters, wireless links and auto-sell.

<p>
  <img src="https://img.shields.io/badge/Minecraft-1.21%20to%2026.4-62B47A?style=for-the-badge" alt="Minecraft 1.21 to 26.4">
  <img src="https://img.shields.io/badge/Java-21-blue?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Folia-supported-orange?style=for-the-badge" alt="Folia supported">
</p>

## Why it cuts lag instead of adding it

- **Items never spawn.** A collecting hopper takes drops at the moment they appear (mob deaths, block breaks, farms, dispensers), so a big farm does not fill the chunk with item entities.
- **Hoppers in unloaded chunks cost nothing.** The engine only visits loaded chunks that hold a hopper, and a hopper never loads a chunk, not even for a link.
- **One lookup per event.** Every listener first checks a per-chunk index; where no collecting hopper stands, the cost is one map read.
- **Big storage instead of five slots.** Thousands of items sit in one hopper instead of a wall of chests and hopper chains.
- **Folia-ready.** Each chunk's hoppers run on the region that owns them.
- **Writes off the main thread.** SQLite or MySQL on one background thread, batched.

## Hopper types

All four ship in `hoppers.yml` with five levels each, and you can add your own.

| Type | What it does |
|---|---|
| Upgraded Hopper | A fast hopper with storage, filters, links, pull from above, auto-smelt and auto-sell at higher levels |
| Chunk Hopper | Catches every item in its chunk before it touches the ground |
| Mob Hopper | Catches mob drops and their experience in its chunk |
| Farm Hopper | Catches crops in its chunk, starts with a crop whitelist |

Each level sets speed, storage size, number of links and their range, filter slots, pickup radius, a sell bonus, which features it unlocks (auto-sell, auto-smelt, XP, pull from above) and what the upgrade costs (money, XP levels and/or items).

## Features

- **Storage:** every hopper holds up to tens of thousands of items besides its five normal slots. Take items out by the stack or all that fits, or sell them from the menu.
- **Filters:** whitelist or blacklist, plus a destroyed-items list that deletes trash like cobblestone or rotten flesh as it comes in. Add items by clicking them in your own inventory; your items never leave it.
- **Wireless links:** send items to chests, barrels, furnaces, shulker boxes or other RexHoppers within range. Links take turns, so every chest fills evenly.
- **Auto-sell:** sells storage on a timer through RexShop, ShopGUI+, EssentialsX worth or `prices.yml`, whichever has a price first. Owners get a short summary of what their hoppers earned. Money goes to the owner even while they are offline.
- **Auto-smelt:** ores, sand and food come out cooked, using the server's own furnace recipes.
- **XP:** mob hoppers keep the experience of mobs that die in their chunk; take it any time.
- **Pull from above:** takes items out of the container on top, like a vanilla hopper, at the hopper's own speed.
- **Redstone:** a powered hopper stops moving items, just like vanilla. It keeps collecting.
- **Trusted players:** let friends use a hopper with `/rh trust <name>`.
- **Limits:** per player in total, per type, and per chunk, with permissions to raise them.
- **Protection:** only owners, trusted players and admins can open or break a hopper. Hoppers with items in storage cannot be broken by accident, explosions cannot destroy them, and the item keeps its level when picked up. Protection plugins are respected for placing, opening and linking.
- **Safe menus:** every click in a menu is cancelled before anything happens, so drag and shift-click dupes are not possible. Withdrawals and sales are saved at once, so a crash cannot hand items back.
- **Player drops are left alone:** items a player throws, death drops and items another plugin reserved for one player are never grabbed.
- **PlaceholderAPI**, **Vault**, an **API** with events, and **bStats** support.

## Requirements

- Java 21
- Paper, Purpur or Folia 1.21 to 26.4
- Vault and an economy plugin, optional, for selling and money upgrades
- PlaceholderAPI, optional
- RexShop, ShopGUI+ or EssentialsX, optional, for sell prices

## Install

1. Put the jar in `plugins/`
2. Restart
3. Change types and levels in `plugins/RexHoppers/hoppers.yml`, prices in `prices.yml`, everything else in `config.yml`
4. Run `/rh reload`
5. Give hoppers with `/rh give <player> <type> [level] [amount]`, from a shop, a crate or a rank kit

## Using a hopper

- Place it like a normal hopper. Right-click it to open its menu.
- Sneak and right-click with a block in hand to place a block against it.
- In the menu: upgrade, open storage, edit the filter, manage links, switch features on and off, take stored XP, sell everything, or open the five normal slots.
- To link a container, open **Links**, choose **Add link**, then click the container. `/rh cancel` stops linking.

## Commands

| Command | Permission | What it does |
|---|---|---|
| `/rh list` | `rexhoppers.use` | Your hoppers and where they are |
| `/rh limits` | `rexhoppers.use` | How many you can place |
| `/rh trust <player>` | `rexhoppers.use` | Let a player use the hopper you look at |
| `/rh untrust <player>` | `rexhoppers.use` | Take that back |
| `/rh cancel` | `rexhoppers.use` | Stop linking |
| `/rh give <player> <type> [level] [amount]` | `rexhoppers.admin` | Give hopper items |
| `/rh list <player>` | `rexhoppers.admin` | Any player's hoppers |
| `/rh info` | `rexhoppers.admin` | About the hopper you look at |
| `/rh open` | `rexhoppers.admin` | Open any hopper you look at |
| `/rh setlevel <level>` | `rexhoppers.admin` | Change the level of the hopper you look at |
| `/rh remove` | `rexhoppers.admin` | Turn it back into a normal hopper |
| `/rh stats` | `rexhoppers.admin` | Hoppers loaded, working chunks, engine time, price sources |
| `/rh reload` | `rexhoppers.admin` | Reload all files |

Aliases: `/rexhoppers`, `/hoppers`.

## Permissions

| Permission | Default | What it allows |
|---|---|---|
| `rexhoppers.use` | everyone | Use your own hoppers and the player commands |
| `rexhoppers.place` | everyone | Place RexHoppers |
| `rexhoppers.limit.<number>` | | Own this many hoppers in total |
| `rexhoppers.limit.<type>.<number>` | | Own this many of one type |
| `rexhoppers.limit.unlimited` | op | No limits |
| `rexhoppers.bypass` | op | Open, change and break hoppers you do not own, ignore chunk limits |
| `rexhoppers.admin` | op | Admin commands, includes bypass and unlimited |

## Placeholders

| Placeholder | Value |
|---|---|
| `%rexhoppers_count%` | Hoppers the player owns |
| `%rexhoppers_count_<type>%` | Of one type |
| `%rexhoppers_limit%` | How many they may own |
| `%rexhoppers_limit_<type>%` | Of one type |
| `%rexhoppers_stored%` | Items in all their hoppers |
| `%rexhoppers_earned%` | Money their hoppers made, formatted |
| `%rexhoppers_earned_raw%` | The same as a plain number |
| `%rexhoppers_sold%` | Items their hoppers sold |

## For developers

```java
RexHopper hopper = RexHoppersAPI.getHopper(location);
ItemStack item = RexHoppersAPI.createItem("chunk", 3, 1);
int taken = RexHoppersAPI.insert(hopper, new ItemStack(Material.WHEAT, 32));
```

Events: `HopperSellEvent` (change the money for boosters, or cancel) and `HopperUpgradeEvent` (cancel to block an upgrade).

## Storage

`storage.type: sqlite` keeps everything in `plugins/RexHoppers/hoppers.db`. Use `mysql` for large servers. Paper ships both drivers, so nothing extra is needed.

## Building

```bash
mvn clean package
```

The jar is in `target/`.

## License

AGPL-3.0
