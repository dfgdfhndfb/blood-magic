"""Check polygon assets before packaging them into the mod."""
import json
import math
from pathlib import Path

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/bloodmagic"
for name in ("blood_thrall", "blood_double"):
    bone_list = json.loads((root/f"rigs/{name}.json").read_text())
    bones = {b["id"] for b in bone_list} | {"__skin","__lod"}
    meshes = json.loads((root/f"meshes/{name}.json").read_text())
    assert set(meshes) <= bones
    total = 0
    for bone, mesh in meshes.items():
        vertices = mesh["vertices"]
        if bone in ("__skin","__lod"):
            assert len(mesh["joints"]) == len(mesh["weights"]) == len(vertices)
            for joints, weights in zip(mesh["joints"], mesh["weights"]):
                assert len(joints) == len(weights) == 4
                assert all(0 <= j < len(bone_list) for j in joints)
                assert abs(sum(weights)-1) < .0001 and min(weights) >= 0
            assert len(mesh["colors"]) == len(mesh["wetness"]) == len(vertices)
            assert all(0 <= x <= 1 for c in mesh["colors"] for x in c)
        for v in vertices:
            assert len(v) == 8 and all(math.isfinite(x) for x in v), bone
            assert abs(sum(x*x for x in v[3:6])-1) < .002, bone
            assert all(0 <= x <= 1 for x in v[6:8]), bone
        for face in mesh["quads"] + mesh.get("glow", []):
            assert len(face) in (3,4) and all(0 <= i < len(vertices) for i in face), bone
        total += len(mesh["quads"])
    assert total > 0
    print(f"{name}: {total} polygon faces")
