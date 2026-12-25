# Changelog

## 0.5.0 (in development) — remaster

- Updated to Minecraft 26.2 (Fabric Loader 0.20.1, Fabric API 0.161.2, Loom 1.20.2, Gradle 9.9.4).
- Fixed: counters were wiped every time Hypixel moved the player to another server, so Sacks had to be reopened before counting resumed. A world change on the same connection now keeps all observed storage.
- Sack and Ender Chest observations are saved per account and restored after a restart.
- Profile changes are detected from Hypixel's own profile line only; ordinary chat containing the word "profile" can no longer clear counts.
- Performance: goal progress is recomputed only when stock changed instead of four times per second.
- One-time chat hint explaining how to enable Sack Notifications when none have been seen.
- Removed the Material Display / Gemstone Display pickers and **Reset branches**. Every row now carries an automatic grind line in the unit worth collecting (`Grind: 4x Ench. Diamond Block`), with stack counts and a remainder in the next smaller unit.
- HUD and recipe page show plain `18 / 20` instead of `Known 18.00 / 20`; finished rows say `Done`.
- Recipe page shows four materials per page; **Recipe tree** is now **Show all parts** / **Simple list**.
- New grind HUD: one focused material with a gliding counter and animated bar, pace and time left, other materials as single lines, finished ones collapsed. Drawing uses ready-made text and cached icons; the old HUD rebuilt item icons every frame.
- Overall goal progress is the average of its materials instead of staying at 0% until everything has arrived.
- Grind extras: streaks, milestone banners, 14 local achievements (`/rh achievements`), a soft client-side mining sound, and a written hint for where the focused material is collected. Each can be switched off.
- `/rh` book-opening animation with a turning cover.
- Click an item icon to pin a large recipe preview; right-click opens SkyBlock's recipe.
- Armor: `… Armor (Full Set)` entries track a whole set as one goal; pieces can still be tracked separately.
- Material totals now include what is needed inside multi-ingredient parts: a DR-X555 lists 30 Refined Diamond (20 direct + 1 per Golden Plate inside each of the 10 Mithril Plates), not 20. Parts already made or owned remove their share.
- Forge wording: `In Forge: 2x Refined Diamond` instead of `Need 0 | 2 in Forge`; a material that is only waiting on the Forge is no longer shown as "now grinding".
- Each milestone, completion, streak mark and achievement is announced once.
- Location hints send vanilla ores to the Royal Mines, where Pure Ore gives five per block.
- Choose what the HUD tracks: in the inventory, click a listed material or right-click the panel for the next one; `/rh focus [name]` does the same from chat. Without a choice the HUD prefers the material collected most recently, then one that can be mined or compacted, so an uncraftable item such as Plasma is no longer the default.

## 0.4.1

See [release notes](RELEASE_NOTES.md) for the consolidated release. Superseded 0.4.1 patch descriptions have been replaced by this single entry.

- Centered recipe book, accurate search/input bounds and direct navigation.
- Per-goal HUD controls, seven material rows and manual page selection.
- Observed live material identity, Sack notifications, raw/compacted equivalence and independent goal counters.
- Additional-craft goals exclude previous finished copies; checklist marks cannot invent ownership.
- Craft Diary editing, drafts, done states, reservations and stable countdowns.
- Removed AI and provider integrations.

## 0.3.1

- Persistent ingredient checklists.

## 0.3.0

- Recipe book, material planning, movable HUD and ownership observations.
