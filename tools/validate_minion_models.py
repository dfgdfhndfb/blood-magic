"""Validate editable rigs, atlas bounds, animation references and game model hierarchy."""
import base64
import json
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources/assets/bloodmagic"
for name in ("blood_thrall", "blood_double"):
    model = json.loads((ROOT / f"assets/blockbench/{name}.bbmodel").read_text(encoding="utf-8"))
    rig = json.loads((RES / f"rigs/{name}.json").read_text(encoding="utf-8"))
    png = (RES / f"textures/entity/{name}.png").read_bytes()
    assert png[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", png[16:24]) == (1024,1024)
    assert model["resolution"] == {"width": 1024, "height": 1024}
    assert base64.b64decode(model["textures"][0]["source"].split(",",1)[1]) == png
    elements = {e["uuid"]: e for e in model["elements"]}
    for element in elements.values():
        for face in element["faces"].values():
            assert all(0 <= coordinate <= 1024 for coordinate in face["uv"])
    seen, groups = set(), set()
    def visit(node):
        if isinstance(node, str):
            assert node in elements and node not in seen
            seen.add(node)
            return
        assert node["uuid"] not in groups
        groups.add(node["uuid"])
        for child in node["children"]:
            visit(child)
    for root in model["outliner"]:
        visit(root)
    assert len(seen) == len(elements)
    parents = {"root"}
    for bone in rig:
        assert bone["parent"] in parents and bone["id"] not in parents
        parents.add(bone["id"])
        for cube in bone["cubes"]:
            w,h,d = cube["size"]
            u,v = cube["uv"]
            assert min(w,h,d) > 0 and u >= 0 and v >= 0
            assert u+2*(w+d) <= 256 and v+h+d <= 256
    assert sum(len(b["cubes"]) for b in rig) == len(elements)
    for clip in model["animations"]:
        assert set(clip["animators"]) <= groups
        for animator in clip["animators"].values():
            assert all(0 <= k["time"] <= clip["length"] for k in animator["keyframes"])
    print(f"{name}: {len(elements)} cubes, {len(rig)} bones, {len(model['animations'])} clips")
