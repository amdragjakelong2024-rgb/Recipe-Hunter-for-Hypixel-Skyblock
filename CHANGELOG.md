# Changelog

## 0.5.0 (in development) — remaster, step 1

- Updated to Minecraft 26.2 (Fabric Loader 0.20.1, Fabric API 0.161.2, Loom 1.20.2, Gradle 9.9.4).
- Fixed: counters were wiped every time Hypixel moved the player to another server, so Sacks had to be reopened before counting resumed. A world change on the same connection now keeps all observed storage.
- Sack and Ender Chest observations are saved per account and restored after a restart.
- Profile changes are detected from Hypixel's own profile line only; ordinary chat containing the word "profile" can no longer clear counts.
- Performance: goal progress is recomputed only when stock changed instead of four times per second.
- One-time chat hint explaining how to enable Sack Notifications when none have been seen.
- Removed the Material Display / Gemstone Display pickers and **Reset branches**. Every row now carries an automatic grind line in the unit worth collecting (`Grind: 4x Ench. Diamond Block`), with stack counts and a remainder in the next smaller unit.
- HUD and recipe page show plain `18 / 20` instead of `Known 18.00 / 20`; finished rows say `Done`.
- Recipe page shows four materials per page; **Recipe tree** is now **Show all parts** / **Simple list**.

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
