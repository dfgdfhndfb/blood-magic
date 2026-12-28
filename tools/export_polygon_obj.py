"""Export each animated bone as a local-space OBJ for editing in Blender."""
import argparse
import json
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("model")
parser.add_argument("output", type=Path)
args = parser.parse_args()
root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/bloodmagic"
meshes = json.loads((root/f"meshes/{args.model}.json").read_text(encoding="utf-8"))
args.output.mkdir(parents=True, exist_ok=True)
for bone, mesh in meshes.items():
    lines = [f"o {bone}"]
    for v in mesh["vertices"]:
        lines.append("v " + " ".join(map(str,v[:3])))
    for v in mesh["vertices"]:
        lines.append(f"vt {v[6]} {1-v[7]}")
    for v in mesh["vertices"]:
        lines.append("vn " + " ".join(map(str,v[3:6])))
    for face in mesh["quads"]:
        lines.append("f " + " ".join(f"{i+1}/{i+1}/{i+1}" for i in face))
    (args.output/f"{bone}.obj").write_text("\n".join(lines)+"\n",encoding="utf-8")
