"""Check polygon assets before packaging them into the mod."""
import json
import math
from pathlib import Path

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/bloodmagic"
for name in ("blood_thrall", "blood_double"):
    bones = {b["id"] for b in json.loads((root/f"rigs/{name}.json").read_text())}
    meshes = json.loads((root/f"meshes/{name}.json").read_text())
    assert set(meshes) <= bones
    total = 0
    for bone, mesh in meshes.items():
        vertices = mesh["vertices"]
        for v in vertices:
            assert len(v) == 8 and all(math.isfinite(x) for x in v), bone
            assert abs(sum(x*x for x in v[3:6])-1) < .002, bone
            assert all(0 <= x <= 1 for x in v[6:8]), bone
        for face in mesh["quads"] + mesh.get("glow", []):
            assert len(face) in (3,4) and all(0 <= i < len(vertices) for i in face), bone
        total += len(mesh["quads"])
    assert total > 0
    print(f"{name}: {total} polygon faces")
