# Blood Magic — Engine Foundation

This repository contains a version-independent Java foundation for a Blood Magic-style Minecraft mod. The core intentionally has **no Minecraft, Fabric, Forge, NeoForge, mappings, or rendering API dependencies**. No game version or loader has been selected.

## Implemented engine foundations

| System | Responsibility |
|---|---|
| Animation | Timeline clips, keyframes, easing, playback, looping and timed events |
| Particles | Position, velocity, acceleration, drag, lifetime, size/color interpolation and particle budgets |
| Events | Typed event dispatch between independent systems |
| Resources | Typed resource identifiers, capacity limits, atomic spending and transfers |
| Magic | Registration and execution of pluggable magic operations |
| Abilities | Ability registration, activation checks and per-owner cooldown tracking |
| Rituals | Ritual definitions, validation, progress, cancellation and completion |
| Entities | Behavior contracts and behavior registry for future game entities |
| Sound | Logical sound registration and backend playback routing |
| Rendering | Renderer-independent visual command queue |
| Networking | Typed message dispatch; transport/serialization are adapter responsibilities |
| Persistence | Storage adapter contract with defensive byte-array copies |
| Registry | Bridge for registering actual game objects in a loader-specific module |
| Configuration | Runtime limits and visual-effects toggles |

## Architecture boundary

The core uses plain Java types. Objects such as world, entity, target, connection and render payloads are opaque handles passed to integration adapters. The core does not inspect or mutate Minecraft objects.

A future platform module must provide:
- actual item, block, entity, particle and sound registrations;
- client rendering and model integration;
- packet transport and serialization;
- persistent world/player data storage;
- lifecycle hooks that call engine tick methods;
- configuration file loading and user-facing screens.

Those pieces cannot be implemented correctly until the Minecraft version and mod loader are chosen.

## Package layout

- `dev.bloodmagic.engine.math`
- `dev.bloodmagic.engine.core`
- `dev.bloodmagic.engine.animation`
- `dev.bloodmagic.engine.particle`
- `dev.bloodmagic.engine.resource`
- `dev.bloodmagic.engine.magic`
- `dev.bloodmagic.engine.ability`
- `dev.bloodmagic.engine.ritual`
- `dev.bloodmagic.engine.entity`
- `dev.bloodmagic.engine.sound`
- `dev.bloodmagic.engine.render`
- `dev.bloodmagic.engine.network`
- `dev.bloodmagic.engine.persistence`
- `dev.bloodmagic.engine.registry`
- `dev.bloodmagic.engine.config`

## Current status

These are engine APIs and reusable logic foundations, not a playable mod yet. No specific spells, rituals, weapons, mobs, textures, sounds or gameplay balance have been invented or added.
