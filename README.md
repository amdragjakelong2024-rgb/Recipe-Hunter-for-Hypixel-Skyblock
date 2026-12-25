# Recipe Hunter

A client-side recipe book and live material tracker for **Hypixel SkyBlock**.

**Minecraft 26.2 · Fabric · Java 25 · Version 0.5.0**

## Install

Install Fabric Loader 0.19+ and Fabric API for Minecraft 26.2. Put the release JAR in your instance's `mods` folder, replacing the previous Recipe Hunter JAR. Keep only one copy. Back up `config/recipehunter/` before upgrading.

## Recipe book

- `/rh` opens **All Recipes**. Search, choose a recipe, set its quantity and select **Save as Goal**.
- `/rh book` shows saved goals with Hide/Show, Remove and ordering controls. Internal navigation is immediate; ESC closes the book.
- Each material row says what is still to grind in the unit directly below it, e.g. `Grind: 4x Ench. Diamond Block` for two missing Refined Diamonds, with a stack count from 64 up and any remainder in the next smaller unit. Gemstones are worded in the tier being worked toward (a Perfect gem as Flawless, a Flawless as Fine). Rows are the things you actually collect: parts made from several ingredients (Mithril Plate, Golden Plate, armor pieces) are opened up and their materials added to the same rows, so a DR-X555 shows 30 Refined Diamond rather than the 20 its own recipe names. Parts you already own remove their share. Material waiting in the Forge reads `In Forge: 2x Refined Diamond`. There are no unit pickers; saved goals from older versions are switched to this automatically. **Show all parts** lists every sub-recipe; **Simple list** returns to the short view.
- Use `-`, `+`, an exact quantity or **Reset x1**. Expanding a material shows its ingredient chain.
- Hide completed filters observed finished items and recorded craft history. Owned only uses finished items, never ingredient readiness.
- Saving a recipe starts an additional craft: an older copy of its final item does not fill the new goal. Existing usable ingredients still count.
- Hover an item icon for a recipe preview; **click** it to pin a large preview showing how the item is made, and click again to close. **Right-click** asks SkyBlock for its own recipe view; server unlocks and recipe availability still apply.
- **Armor**: every craftable armor set also has a `… Armor (Full Set)` entry whose materials are the four pieces combined. Save that to track the set as one goal, or save individual pieces to track them separately; a piece's page has a **Full set >** button.
- `/rh` opens with a book animation (cover turns, pages are revealed); any click skips it and **Animation: Off** disables it.

## Live counters

Inventory is sampled every five client ticks (normally four times per second). Goal progress is recomputed only when the observed stock actually changed, and at least every two seconds for timed data such as Forge jobs. The mod reads SkyBlock item metadata, exact catalogue names for server-named items, and matching vanilla material IDs for untagged resources.

**Sack Notifications must be enabled** for collection going straight into Sacks. The mod reads per-item additions/removals from notification hover text. Hypixel batches those messages, so Sack counts update when the message arrives, not on every individual block break. The aggregate headline alone cannot identify materials.

Counts no longer reset when Hypixel moves you between servers (hub, island, mines), and observed Sack and Ender Chest balances are saved per account, so they are still there after a restart. A new SkyBlock profile, announced by Hypixel's `You are playing on profile:` line, starts clean. If no itemized Sack message has ever been seen, the mod explains once in chat how to enable Sack Notifications.

Open a Sack once for its historical total. Before a baseline scan, only observed session changes are known. An ambiguous notification overlapping a menu snapshot makes the absolute balance unknown. After the overlap window, further itemized messages resume a conservative observed count; a new scan restores the absolute total. Ender Chest, island chest and Forge data refresh when their respective menus are observed; the client cannot see unopened remote storage.

Raw and compacted variants contribute equivalent progress using recorded recipes. Moving items between observed sources does not add another copy after both source updates arrive. Server updates can arrive at different times. Each saved goal compares against the same observed stock independently; it does not reserve resources away from other goals. Crafting consumes that stock and all affected counters recalculate.

Owned intermediate items cover their recipe branch; their historical ingredients are removed from remaining acquisition rows, never presented as loose stock. For example, an observed X455 removes its embedded 60 Jewels from an X555 goal: with no loose Jewels, the remaining upgrade shows 0/50, not 60/110. This rule applies to every recipe. `Known` means observed allocated items; `Eq.` includes recipe-equivalent material progress.

The mod does not query authenticated Hypixel profile APIs. Inventory is live; unopened remote storage is unknown, and observed closed storage remains a snapshot. `/rh resync` clears session evidence when a rescan is needed. Exact server messages saying you have no item in Sacks replace that Sack balance with zero. Approximate menu amounts are not treated as exact quantities.

Checklist marks and old manual quantity overrides do not create inventory. Forge jobs and explicit diary reservations remain separate from owned materials. A full material-equivalence bar is not proof that intermediate crafts, Forge waiting or unlock requirements are complete.

### Grind HUD

Each visible goal has one panel. The material being collected right now is in focus: a counter that glides to its new value, an animated bar, what is still to grind in a sensible unit, the measured pace and the time left at that pace. Other open materials are one line each, finished ones collapse into a count, and long lists end in `+N more in /rh`. The overall percentage is the average of the material rows, so one missing material no longer shows the whole goal as 0%.

Pace is measured from the last five minutes of observed gains and is an estimate, not a promise. A count that jumps while a storage menu is open is treated as newly learned, not collected: it moves the counter without firing milestones.

In the inventory, drag a panel's title to move it and scroll over it to resize; `/rh gui` does the same without the inventory.

The focused material is the one you picked, else the one collected most recently, else the first that can be mined or compacted. To pick: open the inventory and **click a listed material**, or **right-click the panel** for the next one; `/rh focus` cycles and `/rh focus gold` picks by name. A pick lasts until that material is finished.

### Grind extras

All of these only react to numbers the mod already tracks. They can be turned off in `/rh settings` or with the commands below.

- **Streak**: consecutive collection batches less than 45 seconds apart.
- **Milestones**: a banner and a chime at 25%, 50%, 75% and on completing a material.
- **Achievements**: 14 local badges for items collected, streaks, active time, materials and goals finished (`/rh achievements`). They are stored in your config file and never sent anywhere.
- **Soft mining sound**: while a goal is tracked on SkyBlock and you hold a mining tool, nearby block hit/break sounds are played as a quiet amethyst chime. It changes only what you hear, like a resource pack.
- **Location hint**: a line naming where the focused material is commonly collected, and whether you are already there. Text only; nothing is drawn in the world.

The mod reads what the client is already shown (inventory, chat, open menus, tab list, scoreboard) and draws on top. It never clicks, moves, mines or sends commands for you; the only command it sends is `/viewrecipe`, when you right-click an item to ask SkyBlock for its recipe. Hypixel treats every mod as use-at-your-own-risk.

## Craft Diary

`/rh diary` provides multiline notes, Edit, done checkboxes, Include/Exclude and Delete. Draft text and the edit target survive navigation and restart. Empty entries are not saved. Paging stops at either end.

An explicit note such as `forge 2 Refined Mithril 4h` records a local reservation and countdown. Ambiguous time ranges remain ordinary notes. Editing the same duration does not restart the countdown. Marking a note Done removes its reservation; it does not invent a collected item. Duplicate diary/Forge observations use the larger pending total, not their sum.

The mod has no AI assistant, provider chat or API-key configuration. Obsolete provider credential files owned by this mod are removed locally on startup without reading or sending their contents.

## Commands

| Command | Action |
| --- | --- |
| `/rh` | All Recipes |
| `/rh book` | Saved recipes |
| `/rh <name>` | Search recipes |
| `/rh current` | Active goal and a clickable recipe link |
| `/rh diary` | Craft Diary |
| `/rh calc` | Arithmetic and optional mining estimate |
| `/rh gui` | HUD position and size |
| `/rh achievements` | Grind achievements and lifetime stats |
| `/rh effects`, `/rh miningsound`, `/rh locations` | Toggle grind extras |
| `/rh settings` | Appearance and observation settings |
| `/rh save`, `/rh hide`, `/rh show` | Last-selected goal controls |
| `/rh bigger`, `/rh smaller` | Book size |
| `/rh resync` | Clear observations and scan live inventory again; reopen storage pages for their balances |
| `/rh sackstatus` | Sack notification diagnostics |
| `/rh status <ITEM_ID>` | Counts and freshness by observed source |
| `/rh help` | Command list |

The optional calculator's mining estimate uses supplied speed, fortune, block strength, base drops and uptime. It excludes Pristine, RNG and unobserved conditions. It is not an exact completion-time prediction.

## Data and verification

The bundled catalogue is a SkyBlock-only NEU snapshot. Custom heads need texture downloads; server-specific item models require the relevant resource pack. No third-party pack is bundled. Storage observations are kept across world changes and restarts and reset on a detected profile change or `/rh resync`. A restored balance is the last one observed: changes made while the mod was not running are unknown until that storage is seen again. Saved goals and diary entries are scoped to the Minecraft account; this is not a complete per-SkyBlock-profile archive.

Build with **JDK 25 / Gradle 9.9.4**:

```sh
gradle build plannerTest
```

CI checks the catalogue, recipe calculations, inventory/Sack event sequences, compaction, repeat goals, diary persistence, and native Minecraft screen input. Synthetic events and offline client tests do not constitute a Hypixel server session. `/rh sackstatus` and `/rh status` help identify server-format or synchronisation problems.

Code: MIT (`LICENSE`). Catalogue: NEU (`NEU-DATA-LICENSE.txt`). Existing source history is retained. Routine CI creates test artifacts and does not publish releases automatically.

### Restarting a recipe
Use **Finish** to mark the saved goal done, then **Reset recipe** to start another craft with the same quantity and display settings. The initial owned output is excluded; newly collected or compacted output counts. Existing ingredient stock is kept. The search field uses larger text and the book has an animated RECIPE HUNTER title.

### Forge progress hotfix (0.4.2, 2026-10-28)
Observed running/ready Forge jobs now cover their recipe inputs in the acquisition list. Five Refined Mithril jobs reduce the X555 Enchanted Mithril demand from 8,000 to 7,200, without calling those inputs loose stock. Claiming the output preserves remaining needs. Each HUD row shows `Need` and an approximate number of 64-item stacks; the footer shows allocated Forge output count.

Open The Forge to synchronise its slots. A visible Forge tab-list widget can also update exact slot observations without reopening the menu. Unreadable/absent slots preserve their last observation; only an explicit empty/locked slot clears a job. Ready jobs remain pending until collection is observed. Closed menus and absent tab widgets cannot provide live server evidence.
