# Blood Tendril — Blockbench source

Open `blood_tendril_forearm.bbmodel` directly in Blockbench.

This is the first editable geometry prototype for the arm-to-tendril mutation. It is intentionally authored as a free-format Blockbench model so the geometry and pivot hierarchy can be inspected and reshaped before runtime integration.

## Structure

- **01 Forearm — living base**: forearm core, flexor/extensor masses and palm heel.
- **02 Wrist — fusion transition**: overlapping muscle masses intended to hide a hard seam.
- **03 Tendril — articulated chain**: 13 individually editable segment cubes with per-segment rotation origins.
- **04 Twisted muscle bundles**: four offset strands of smaller muscle-fiber cubes following the tendril curve.
- **05 Arteries and veins**: three surface-following vessel paths plus forearm vessel runs.

The model contains 101 editable cube elements across five groups. The centerline is asymmetrical and bends down and forward rather than forming a straight upright rod.

## Current prototype limitations

- Geometry prototype only: no finished UV atlas or painted flesh texture yet.
- Blockbench group pivots are authored for inspection and manual posing; runtime skeletal deformation is not wired to this asset yet.
- The model is not yet connected to the in-game player-arm renderer. Do not treat this asset commit as a completed gameplay integration.
- The mesh uses overlapping cubes by design to preserve the requested Minecraft/Blockbench cube construction and editable segment pivots.

## Next implementation pass

1. Open and visually inspect the file in Blockbench.
2. Refine silhouette and cube overlap where needed.
3. Create a 128×128 UV texture with dark burgundy tissue, subtle muscle fibers, and red vascular detail.
4. Export/convert into the model format used by the Fabric client renderer.
5. Integrate the arm attachment and test first- and third-person poses in Minecraft 1.21.1.
