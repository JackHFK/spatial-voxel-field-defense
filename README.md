# Voxel Field Defense

[简体中文](README.zh-CN.md) | English

![Voxel Field Defense poster](output/artwork/voxel-field-defense-poster.jpg)

**Voxel Field Defense** is a mixed-reality tabletop idle tower defense game built for PICO. A procedural 200 × 50 × 100 voxel diorama rises on your physical desk, unfolding smoothly from an upright map into a live 3D battlefield where a modular three-tier voxel tower intercepts waves of tactical enemies through roguelike builds, hardware disassembly, collectible relics, and long-term prestige cycles.

## Gameplay

1. Start from the upright spatial map: switch arenas and world tiers, inspect the enemy bestiary, grow the skill constellation, or browse your global relic vault.
2. Unfold the tabletop diorama into live 3D combat. Upgrade your tower on the front-rim command rail, expand the 18-item tactical deck, and pin 0–3 favorite upgrades for rapid access.
3. Between waves, draft from a 50-card roguelike pool (ballistics, elemental mastery, barrier defense, Nova Pulse ultimates, economy, high-risk pacts, and 6 golden cross-segment evolutions). Tap the compact bottom-left buff strip at any time to inspect your full build.
4. Tap the central tower or enter the Workshop to vertically disassemble the tower into Top (Fire / Ice / Arc floating voxel cores), Mid (turret core), Base (barrier & stasis field), and Corner (3D glass parts hopper) segments for 24 permanent hardware upgrades and 12 visible 3D add-ons.
5. Counter 12 tactical enemy types and 4 biome bosses with elemental swaps, stasis traps, and manual or auto-cast Nova Pulse interrupts.
6. Shrink the diorama to Desk Ambient mode or go offline to accumulate parts in the 3D glass hopper, push Daily Endless trials for incremental relic shards, and ascend through dual-layer prestige (Epoch Ascend and Singularity) for higher battle speeds and warp wave skips. Progress is saved locally on the device.

## Screenshots

| Live 3D Combat & Neon VFX | 50-Card Spatial Roguelike Draft |
| --- | --- |
| ![Live 3D Combat](output/artwork/screenshots/01-battle-vfx.jpg) | ![Spatial Roguelike Draft](output/artwork/screenshots/02-roguelike-draft.jpg) |

| Full Roguelike Build Overview | 3D Exploded Tower Workshop |
| --- | --- |
| ![Build Overview](output/artwork/screenshots/03-draft-summary.jpg) | ![3D Exploded Workshop](output/artwork/screenshots/04-exploded-workshop.jpg) |

| Spatial Skill Constellation | Global Relic Vault |
| --- | --- |
| ![Skill Constellation](output/artwork/screenshots/05-skill-tree.jpg) | ![Global Relic Vault](output/artwork/screenshots/06-relic-vault.jpg) |

## Development and Technology

The project was developed through Vibe Coding using Antigravity with PICO Spatial SDK and `pico-cli`.

Development used `pico-cli` to manage connected headsets and emulators, install and launch APKs, exercise semantic UI actions, capture native 2560 × 1440 Spatial screenshots, and inspect runtime logs. Development references include the [PICO developer resources](https://developer-cn.picoxr.com/resources/).

| Area | Technology |
| --- | --- |
| Application | Android, Kotlin 2.1.20 |
| Spatial runtime | PICO Spatial SDK 6.3.4 (`com.pico.spatial:bom:6.3.4`) |
| UI | PICO SpatialUI, Jetpack Compose (zero Material3) |
| 3D scenes | Procedural 200 × 50 × 100 chunked voxel engine (`RawMesh`), PBR emissive 3D VFX pools |
| Input | Eye-tracking hover highlight (`spatialHoverEffect`), direct 3D entity tap, spatial panels |
| Testing | JUnit (19 unit tests covering combat, 50-card draft, offline earnings & persistence) |
| Development tools | pico-cli |
| Build | Gradle 8.13, Android Gradle Plugin 8.13.2 |

The main game runs inside a transparent 1400 × 760 dp Planar `WindowContainer` with explicit 1200 dp spatial depth and a secondary standalone volumetric Desk Ambient container.

## Models and Artwork

All battlefield terrain, the 3-tier modular tower, floating elemental cores, twin barrels, orbiting drones, 12 tactical enemies, bosses, and flying debris are generated procedurally in Kotlin (`Field.kt` and `ChunkMeshes.kt`) across 364 dynamic 16³ voxel chunks at 90 Hz.

Diegetic 3D diorama props (slate-and-brass plinth frame, directional threat LEDs, corner 3D glass parts hopper with stackable golden cubes, smooth-draining 3D overhead enemy HP bars, and pooled neon beams, muzzle flashes, shockwave rings, and Nova Pulse energy pillars) are rendered natively via `SpatialProps.kt`.

The launcher icon, 16:9 poster, and store screenshots are in [`output/artwork`](output/artwork/).

## Build and Run

Install JDK 17 (or JDK 21) and Android SDK Platform 35, and set `ANDROID_HOME` to the SDK directory. Build Release from the repository root:

```bash
./gradlew assembleRelease
```

The output is `app/build/outputs/apk/release/app-release-unsigned.apk`. Submit the GitHub repository URL and the full 40-character commit ID from `git rev-parse HEAD` to PICO Vibe Lab; the platform signs the APK.

Run local tests and build Debug:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Install and set up `pico-cli`, then install and launch the Debug APK:

```bash
npm install -g @picoxr/pico-cli && pico-cli setup
pico-cli app install app/build/outputs/apk/debug/app-debug.apk
pico-cli app launch com.voxelfield.defense --activity .platform.LaunchActivity
```

## Layout

```text
app/src/main/java/com/voxelfield/defense/
  Main.kt        SpatialAppScope containers (Home & AmbientDesk)
  platform/      Application lifecycle persistence, warm-resume offline accrual & LaunchActivity
  game/          Chunked voxel engine, battle simulation, 50-card draft, meta saves, 3D VFX & motion
  content/       Pure PICO SpatialUI panels (Home, Battle, Workshop, Draft, Tree, Relics, Bestiary)
app/src/main/res/            Android resources, custom voxel tower icon & 3D spatial icon layer
app/src/test/                JVM unit tests
output/artwork/              Public game icon, 2560x1440 poster & 2560x1440 screenshots
```

## License

This project is licensed under the [MIT License](LICENSE).
