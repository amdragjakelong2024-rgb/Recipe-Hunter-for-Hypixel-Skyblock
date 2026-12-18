# Recipe Hunter remaster — design

Date: 2026-12-18. Approved by the owner in conversation ("you can start working").

## Why

The owner grinds materials for a saved recipe and wants to see, at a glance and
without leaving the game, how far along they are. The old build lost its counts
and made them reopen Sacks, showed confusing units (2,503 Enchanted Diamonds),
dumped every sub-part of a big recipe at once, and looked static. The owner has
ADHD and wants the grind to stay fun.

## Goals

1. The counter works by itself while mining; no Sack reopening.
2. Amounts are shown in the unit the player actually crafts toward
   (Enchanted Blocks + remainder; gemstone tiers step by step).
3. Big recipes (e.g. Titanium Drill DR-X555) show the next step, not everything.
4. Armor sets can be tracked as one goal or piece by piece.
5. Clicking a recipe opens a clear preview of how it is crafted.
6. Animated and good-looking: book opening on `/rh`, numbers that count up.
7. Fun: streaks, milestones, grind achievements, a nicer mining sound,
   a pointer to a recommended location.
8. Runs on Minecraft 26.2 and costs no noticeable FPS.

## Non-goals

- No AI assistant, no API keys, no authenticated Hypixel API.
- No support for other loaders or older Minecraft versions.

## Anti-goals (failure even if it "works")

- Anything that plays for the player: no automatic clicks, movement, mining,
  menu navigation or commands the player did not trigger.
- Anything that reveals information the vanilla client is not shown
  (no ESP/x-ray style block highlighting).
- A HUD that lowers frame rate or shows guessed numbers as exact.

The mod only reads what the client already receives (inventory, chat, open
menus, tab list, scoreboard) and draws on top. Hypixel treats all mods as
use-at-your-own-risk; this design keeps to the passive-overlay kind.

## Approaches considered

1. **Patch the existing code in place.** Fast, but the code is dense one-liners
   and the bugs live in that density.
2. **Rewrite from scratch.** Clean, but throws away ~30,000 passing
   catalogue/progress checks and the recipe engine that already works.
3. **Keep the engine, rebuild around it in steps (chosen).** The planner,
   catalogue and progress maths are well tested and stay. Session handling,
   display units, HUD and screens are replaced one step at a time, each step
   leaving a working, releasable mod.

## Steps

All four steps are implemented in 0.5.0 (in development); live behaviour on Hypixel is still to be confirmed by the owner.

1. **Foundation:** port to 26.2; one network link = one
   session so world changes keep counts; save/restore Sack and Ender Chest
   observations; strict profile detection; recompute only on change; one-time
   Sack Notifications hint.
2. **Smart display:** automatic best unit per material (mixed units such as
   "15 Enchanted Blocks + 103 Enchanted"); gemstone ladder
   Rough → Flawed → Fine → Flawless → Perfect showing the tier being worked on;
   "next step" view for deep recipes; armor set as one goal or separate pieces.
3. **Look and motion:** new HUD with eased count-up numbers and progress bars;
   real book-opening animation; click-to-open recipe preview. All animation is
   time-based drawing of already-computed values, never extra computation.
4. **Fun:** session streaks, milestone pops, persistent grind achievements,
   optional replacement mining sound (client-side only), recommended-location
   hint for common materials.

## Constraints

- Java 25, Fabric, Minecraft 26.2. Public repository; mod text stays English.
- Cannot be tested on Hypixel from the build environment: logic is covered by
  the executable test harness (`gradle build plannerTest`), the native UI smoke
  test runs in CI, and live behaviour is confirmed by the owner in game.
- Existing saved goals (`config/recipehunter/<uuid>.json`) must keep loading.

## Left to the builder

Exact visuals, easing curves, sound choice and achievement list, within the
anti-goals above.
