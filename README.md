# Blood Magic

A Minecraft mod project targeting **Minecraft 1.21.1 + Fabric** and Java 21.

## Build setup

- Minecraft: `1.21.1`
- Loader: Fabric
- Fabric API: `0.116.18+1.21.1`
- Fabric Loom: `1.10.5`
- Yarn mappings: `1.21.1+build.3`
- Java: `21`

Open the repository as a Gradle project in IntelliJ IDEA or another Gradle-capable IDE. Run `gradle build` with Gradle 8.12.1+ and JDK 21. The one distributable mod file is `build/libs/blood-magic.jar`. It contains all Blood Magic Java classes, models, language files, sound definitions and other mod resources in one jar. The separate `-dev` and `-sources` jars are development artifacts and are not needed to install the mod. GitHub Actions also uploads `blood-magic.jar` as the `blood-magic-mod` build artifact.

## Installation

Put `blood-magic.jar` into the Minecraft `mods` folder. The target game still needs Fabric Loader and the matching Fabric API installed; those are platform dependencies, not extra Blood Magic mod jars. The mod itself is distributed as one jar.

## Engine systems

| System | Current foundation |
|---|---|
| Animation | Timeline clips, keyframes, easing, playback, looping and timed events |
| Particles | Position, velocity, acceleration, drag, lifetime, size/color interpolation and particle budgets |
| Events | Typed event dispatch between independent systems |
| Resources | Typed resource identifiers, capacity limits, atomic spending and transfers |
| Magic | Registration and execution of pluggable magic operations |
| Abilities | Ability registration, activation checks and per-owner cooldown tracking |
| Rituals | Ritual definitions, validation, progress, cancellation and completion |
| Entities | Behavior contracts and behavior registry |
| Sound | Logical sound registration and backend playback routing |
| Rendering | Renderer-independent visual command queue |
| Networking | Typed message dispatch; Fabric transport/serialization adapter still needs implementation |
| Persistence | Storage adapter contract; Minecraft world/player storage adapter still needs implementation |
| Registry | Bridge for registering actual game objects |
| Configuration | Runtime limits and visual-effects toggles |

## Fabric integration currently present

- Fabric main and client entrypoints.
- Server tick hook for animation, ability cooldown and ritual updates.
- Client tick hook for particle simulation.
- Shared runtime composition root.
- English and Russian localization bases.
- JUnit 5 test setup and GitHub Actions build workflow.

## Important scope note

The project now has a Minecraft 1.21.1 Fabric build shell and connects the version-independent engine core to Fabric lifecycle hooks. It is **not yet a feature-complete or content-complete Blood Magic mod**.

There are not yet registered gameplay items, blocks, custom entities, actual particle renderers, models, textures, sounds, ritual structures, spell implementations, network packets or persistent player/world data. These are subsequent implementation tasks, not silently assumed to exist.
