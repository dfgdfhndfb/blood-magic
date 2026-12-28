# Lightweight creature meshes

Blood Thrall and Blood Double use bone-local, textured polygon meshes rendered
with Minecraft's ordinary entity layer. The models do not require custom
shaders or CPU skinning. Animation uses rigid bone transforms.

Generate the shipped meshes with `python tools/build_lite_creatures.py`.
Generate the articulated Blood Tendril with
`python tools/build_lite_tendril.py`. Both scripts use the Python standard
library. The tendril generator also exports an OBJ and MTL to `assets/models`.
The tendril mesh is used by the existing vascular tether renderer.

For per-bone OBJ exports of the creatures, run
`python tools/export_polygon_obj.py blood_thrall work/obj`. Positions in these
files are relative to each bone pivot. Blockbench files remain available as
older skeleton guides and do not contain the lightweight polygon surfaces.

Validate assets with `python tools/validate_polygon_rigs.py` and
`python tools/validate_minion_models.py`.
