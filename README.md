# Cursed Clover

A folk horror mod for Minecraft Java Edition 1.20.1 and Forge 47.

Find a four-leaf clover, collect gold and meet its jealous keeper. A forest cottage, a mysterious seer and a growing curse lead into a quest and boss encounters.

This project is a work in progress. The current build is **0.8 Beta**.

![The keeper and his gold](ArtStation/01-Unguarded.png)

## Install

Install Forge for Minecraft 1.20.1, then place [CursedClover-0.8-beta.jar](CursedClover-0.8-beta.jar) in the instance's mods folder.

Use one copy of the mod JAR. Restart Minecraft after replacing it.

## Forge builds for Minecraft Java Edition

Choose exactly one JAR for your Minecraft version. The original build targets 1.20.1. The other ten builds are experimental ports compiled for the Forge versions below. They have not been playtested. Use a separate instance and back up your world before testing.

| Minecraft | Forge build | 0.8 Beta |
| --- | --- | --- |
| 1.20.4 | 49.2.13 | [CursedClover-0.8-beta-forge-1.20.4.jar](ports/CursedClover-0.8-beta-forge-1.20.4.jar) |
| 1.20.3 | 49.0.2 | [CursedClover-0.8-beta-forge-1.20.3.jar](ports/CursedClover-0.8-beta-forge-1.20.3.jar) |
| 1.20.2 | 48.1.0 | [CursedClover-0.8-beta-forge-1.20.2.jar](ports/CursedClover-0.8-beta-forge-1.20.2.jar) |
| 1.20.1 | 47.4.20 | [CursedClover-0.8-beta.jar](CursedClover-0.8-beta.jar) |
| 1.20 | 46.0.14 | [CursedClover-0.8-beta-forge-1.20.jar](ports/CursedClover-0.8-beta-forge-1.20.jar) |
| 1.19.4 | 45.4.5 | [CursedClover-0.8-beta-forge-1.19.4.jar](ports/CursedClover-0.8-beta-forge-1.19.4.jar) |
| 1.19.3 | 44.1.23 | [CursedClover-0.8-beta-forge-1.19.3.jar](ports/CursedClover-0.8-beta-forge-1.19.3.jar) |
| 1.19.2 | 43.5.2 | [CursedClover-0.8-beta-forge-1.19.2.jar](ports/CursedClover-0.8-beta-forge-1.19.2.jar) |
| 1.19.1 | 42.0.9 | [CursedClover-0.8-beta-forge-1.19.1.jar](ports/CursedClover-0.8-beta-forge-1.19.1.jar) |
| 1.19 | 41.1.0 | [CursedClover-0.8-beta-forge-1.19.jar](ports/CursedClover-0.8-beta-forge-1.19.jar) |
| 1.18.2 | 40.3.12 | [CursedClover-0.8-beta-forge-1.18.2.jar](ports/CursedClover-0.8-beta-forge-1.18.2.jar) |

### Rebuilding a port

With Java 17 and Node.js 18+ installed, run `./tools/build-ports.ps1 -Minecraft 1.19.2` in PowerShell. Omit the version to build all ten ports. Each target uses a separate Gradle project under `build/ports/`. The script adapts the main source tree and resources for that target, then copies the remapped JAR into `ports/`.

## Build

Java 17 is required. The Gradle wrapper downloads the build dependencies on its first run.

On Windows, run the following command from the project directory.

```powershell
.\gradlew.bat build
```

The compiled mod is written to build/libs/.

## Models and animation

The root directory contains the editable Blockbench projects for the small keeper, monster, crawler, jester and Moira. Runtime animation files are stored in src/main/resources/assets/clover/rig/.

After editing and saving a Blockbench project, export the animation files, then rebuild the mod.

```powershell
node tools/export-rigs.cjs
.\gradlew.bat build
```

The optional tools/animate.cjs script regenerates the keeper animation pass from the source models in tools/animation-base/. Running it overwrites the four keeper Blockbench projects. Exporting with tools/export-rigs.cjs uses the projects as currently saved.

The older assets.cjs script also generates unrelated resources. Use tools/export-rigs.cjs when exporting models.

## In-game gallery

The images below were captured inside Minecraft with Oculus and Complementary Reimagined r5.10.1. Scenes were staged in a separate test world with a custom camera.

![The last lantern](ArtStation/02-The-Last-Lantern.png)

![Moira](ArtStation/03-Moira.png)

![Four-leaf clover](ArtStation/04-Four-Leaf-Clover.png)

![Cursed coin](ArtStation/05-Cursed-Coin.png)

![After dark](ArtStation/06-After-Dark.png)

![Not alone](ArtStation/07-Not-Alone.png)

![Outside the window](ArtStation/08-Outside-the-Window.png)

[Watch or download the 15-second in-game teaser](ArtStation/Cursed-Clover.mp4).

[English portfolio description](ArtStation/ArtStation-EN.txt).

## Rights

All rights reserved, as declared in the mod metadata.

Unofficial Minecraft mod. Not affiliated with Mojang or Microsoft.
