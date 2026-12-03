# Companions 1.1.0

You no longer explore alone. A **Trail Hound** joins you in every world: a loyal grey hound that trots along behind you on your left. It runs to keep up when you sprint, sits down when you stop and lies down when you stay a while, looks up at you and wags its tail when you are close. If it falls far behind or cannot find a way through, it comes round to you. It waits while you drive and jumps out with you.

Its name floats above it in a crisp, outlined label that fades with distance. Give it your own name, and it keeps it.

## New in 1.1.0
- The name above your hound now shows reliably, with a new sharp HUD font.
- Companions now focuses on the hound: the Scout Drone has been retired.
- The Companion House got a water bowl by the door.

## Orders
- **Follow**: it comes with you (the default).
- **Stay**: it waits where it is, sitting and watching you. It is still there when you come back, even after you quit and reload.
- **Come**: it hurries to you and then follows. Press the whistle key (**K**) to call it.
- **Home**: it walks to its Companion House and lies down in the doorway.

## Companion House
A new piece in the build menu, under **Companions** (costs 2x a Platform): a kennel with a water bowl. **Use** it to send your hound home, and use it again to call it back. You can build more than one. `/pet home` sends it to the nearest one.

## Requirements
- EdenMods with **Eden Mod Loader 0.9.6** or newer (the mod needs loader API 3 / 0.8.0+; 0.9.6 is the current loader).
- Singleplayer.

## Install
This repository is the source. Built release zips can be added on GitHub later.

1. Close the game.
2. After building (see below), copy the built mod folder into `C:\EdenMods\mods\` for the regular 1.11 game, so you have `C:\EdenMods\mods\companions\mod.json`. Replace an older folder of the same name.
3. There is no separate 1.11d beta build of this mod.
4. Start the game with EdenModLoader **0.9.6 or newer** and press F8 to confirm the mod is listed and on.

## Build
You need JDK 17+, a local copy of the game jar (not included, do not add it to this repository) and `EdenModLoader.jar` 0.9.6+. See `build.sh`.

## Chat commands
- `/pet` shows where your hound is and what it is doing.
- `/pet follow`, `/pet stay`, `/pet come`, `/pet home` give it an order.
- `/pet name Rex` renames it (letters, digits and spaces, up to 20 characters).
- `/pet dismiss` sends it away, `/pet summon` brings it back.
- `/companions reload` reads `companions.properties` again.

## Settings
Edit `companions.properties` in the mod folder, then type `/companions reload`. You can change:
- the starting name, and whether the hound joins you in new worlds
- the name above it and how far away it shows
- the whistle key, and an optional stay/follow key
- sounds and their volume

## Notes
- Your hound is part of the scenery: you walk through it and it cannot be hurt, picked up or deconstructed. The Companion House is a normal piece.
- Its name and orders are kept per world in `companions-worlds.properties` in the mod folder. Nothing extra is written into your world. Settings of the old Scout Drone in that file are simply ignored.
- Switch the mod off in the F8 menu at any time: your hound disappears until you switch it on again. Uninstall by deleting the `companions` folder. Placed Companion Houses then stay in your world as pieces without a model, so deconstruct them first.

Unofficial community project for Eden Crafters. Not affiliated with, endorsed by or supported by Osaris Games.
