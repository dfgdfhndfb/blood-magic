# Blood Tendril forearm

`blood_tendril_forearm.bbmodel` is the editable Blockbench project. It contains
the 128×128 embedded atlas, a forearm-to-tendril transition and a chain of
thirteen joint groups. Muscle fibers and vessels are attached to the joint
they follow, so the runtime rotations move them together.

From the repository root, run:

```text
python tools/build_blood_tendril.py
python tools/validate_blood_tendril.py
```

The generator uses the original prototype in `tools/blood_tendril_source.json`
and writes the Blockbench project, PNG atlas and the Fabric mesh resource.
Changes made directly in Blockbench are not imported by the generator. Preserve
those changes before regenerating and update the generator if they need to be
reproducible.

The client renderer uses the mesh during the existing tentacle form. It applies
joint rotations and radial scaling for bending, twisting, a traveling wave and
pulsation. The existing attack targeting and server behavior remain unchanged.
The previous volumetric renderer remains a fallback if the mesh cannot load.
The form is currently synchronized for the local player, as in the original
implementation. In-game visual checks in both camera perspectives are still
recommended.
