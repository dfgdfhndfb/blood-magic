# Blood Magic

A Minecraft mod targeting **Minecraft 1.21.1 + Fabric** and Java 21.

## Build setup

- Minecraft: `1.21.1`
- Loader: Fabric
- Fabric API: `0.116.18+1.21.1`
- Fabric Loom: `1.10.5`
- Yarn mappings: `1.21.1+build.3`
- Java: `21`

Run `gradle build` with JDK 21. The distributable is `build/libs/blood-magic.jar`. GitHub Actions uploads the same single mod jar as the `blood-magic-mod` artifact.

## Installation

Put `blood-magic.jar` into the Minecraft `mods` folder. Fabric Loader and the matching Fabric API remain required platform dependencies.

## Controls

- **G** — hold to open the three-sector ability wheel; release to select.
- **R** — hold to charge the selected blood spell; release to cast from empty hands.
- **K** — open/close the grimoire.

Available hand-cast abilities:
- Blood Glob Barrage — a fan of pulsing blood projectiles.
- Blood Wave — a forward blood shockwave that damages and slows targets.
- Blood Thrall — summons up to three player-owned blood guardians. Hold R longer to summon more at once. Thralls follow their owner and attack hostile mobs.

## Engine systems

| System | Current implementation |
|---|---|
| Animation | Timeline clips, keyframes, easing, playback, looping and timed events |
| Particles | Runtime simulation, budgets, custom blood mote renderer and blood aura effects |
| Events | Typed event dispatch between independent systems |
| Resources | Typed resource identifiers, capacity limits, atomic spending and transfers |
| Magic | Registration and execution of pluggable magic operations |
| Abilities | Ability registration, activation checks and per-owner cooldown tracking |
| Rituals | Ritual definitions, validation, progress, cancellation and completion |
| Entities | Behavior contracts, registry bridge and server-authoritative Blood Thrall creature |
| 3D models | Skeletal bone hierarchy, cuboid mesh definitions, pivots, rotations, UV coordinates and model baking into Minecraft ModelParts |
| Textures/materials | Material registry, albedo atlases, emissive atlases, tinting and multi-pass entity rendering |
| Rendering | Renderer-independent visual command queue plus Fabric entity/model render adapters |
| Sound | Logical sound registration and backend playback routing |
| Networking | Typed payloads for ability selection and server-authoritative casting |
| Persistence | Player-owned ability selection stored with entity command tags; general storage adapter contract |
| Configuration | Runtime limits and visual-effects toggles |

## Blood Thrall asset pipeline

The first custom minion is a blood-forged guardian with a segmented torso, rib plates, chest core, skull-like head, horns, layered shoulders, articulated arms and claws, legs and dorsal spikes.

Its model is described as renderer-independent geometry and baked by the client model adapter. The texture engine supplies:
- a 128×128 dark-crimson albedo atlas;
- a transparent emissive atlas for the eyes, chest core and blood fissures;
- a full-bright feature pass for the emissive details.

The creature's movement is handled by Minecraft's server-side mob AI, while its client model animates the head, torso, arms, claws, legs and chest core.

## Current scope

This is an actively developing mod, not a finished content-complete Blood Magic remake. The new model and texture engines provide a reusable base for adding further creatures, model geometries, materials and animation profiles. The current custom minion is the first implementation on that pipeline; additional minion species, commands, abilities, rituals and progression systems remain future content.
