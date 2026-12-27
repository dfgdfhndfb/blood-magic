"""Validate the Blockbench project and the bundled runtime mesh without external tools."""
import base64
import json
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources/assets/bloodmagic"
model = json.loads((ROOT / "assets/blockbench/blood_tendril_forearm.bbmodel").read_text(encoding="utf-8"))
mesh = json.loads((RES / "models/entity/blood_tendril_mesh.json").read_text(encoding="utf-8"))
texture = (RES / "textures/entity/blood_tendril.png").read_bytes()
assert model["meta"]["model_format"] == "free"
assert model["resolution"] == {"width": 128, "height": 128}
assert texture[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", texture[16:24]) == (128, 128)
assert base64.b64decode(model["textures"][0]["source"].split(",", 1)[1]) == texture
elements = {e["uuid"]: e for e in model["elements"]}
assert len(elements) == len(model["elements"]) == 166
seen, groups = set(), set()


def visit(node):
    if isinstance(node, str):
        assert node in elements and node not in seen, node
        seen.add(node)
        return
    assert node["uuid"] not in groups
    groups.add(node["uuid"])
    assert len(node["origin"]) == 3 and len(node["rotation"]) == 3
    for child in node["children"]:
        visit(child)


for root in model["outliner"]:
    visit(root)
assert seen == elements.keys()
for e in elements.values():
    assert all(a < b for a, b in zip(e["from"], e["to"])), e["name"]
    assert len(e["origin"]) == len(e["rotation"]) == 3
    assert len(e["faces"]) == 6
    for face in e["faces"].values():
        assert face["texture"] == 0 and all(0 <= n <= 128 for n in face["uv"])
assert len(mesh["pivots"]) == len(mesh["faces"]) == 15
assert sum(map(len, mesh["faces"])) == 6 * len(elements)
assert sum(e["name"].startswith("Tendril segment") for e in elements.values()) == 13
print(f"Validated {len(elements)} cuboids, {len(groups)} groups, 13 articulated segments and 128x128 atlas.")
