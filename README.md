# Blood Magic — Engine Core

This repository currently contains only two version-independent Java engine cores:

- **Animation Engine** — scalar animation channels, keyframes, easing curves, looping playback and timed events.
- **Particle Engine** — particle lifetime, velocity, acceleration, drag, size/color interpolation and particle-count limits.

## Scope

No Minecraft version, mod loader, mappings, rendering API, build system or gameplay content is selected here. The engine code deliberately has no Minecraft imports. A later integration layer can connect these APIs to the chosen environment without coupling core simulation to a specific version.

## Animation

Build an AnimationClip with a duration in ticks, add keyframes to named channels, and optionally add timed events. Supply an AnimationPlayer.Target to receive channel values and events. Register the player with AnimationEngine and call tick(deltaTicks) from the integration layer.

## Particles

Create a ParticleEngine with a maximum particle count. Emit Particle instances, then call tick(deltaTicks). A renderer can read the list from getParticles() and use each particle's position, size, alpha and color.

## Packages

- dev.bloodmagic.engine.math — shared vector math
- dev.bloodmagic.engine.animation — animation clips, playback and manager
- dev.bloodmagic.engine.particle — particle state and simulation manager

These are engine foundations only; no spells, items, entities, abilities or visual style have been added.
