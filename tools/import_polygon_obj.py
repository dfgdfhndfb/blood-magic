"""Convert an OBJ into a single-bone PolygonRig mesh JSON.

Usage: python tools/import_polygon_obj.py model.obj mesh.json --bone body
OBJ positions use Minecraft model units and the bone's local coordinates.
UVs are normalized; V is flipped from OBJ's bottom-left convention.
"""
import argparse
import json
import math
from pathlib import Path

def normal(a, b, c):
    u = [b[i]-a[i] for i in range(3)]
    v = [c[i]-a[i] for i in range(3)]
    n = [u[1]*v[2]-u[2]*v[1], u[2]*v[0]-u[0]*v[2], u[0]*v[1]-u[1]*v[0]]
    length = math.sqrt(sum(x*x for x in n))
    if length < 1e-10:
        raise ValueError("Degenerate face")
    return [x/length for x in n]

def convert(path, bone):
    positions, texcoords, normals, vertices, faces = [], [], [], [], []
    for line in path.read_text(encoding="utf-8").splitlines():
        fields = line.partition("#")[0].split()
        if not fields: continue
        tag, values = fields[0], fields[1:]
        if tag == "v": positions.append(list(map(float, values[:3])))
        elif tag == "vt": texcoords.append(list(map(float, values[:2])))
        elif tag == "vn": normals.append(list(map(float, values[:3])))
        elif tag == "f":
            def index(token, seq):
                n = int(token)
                if n == 0 or not -len(seq) <= n <= len(seq): raise ValueError("Invalid OBJ index")
                return seq[n-1 if n > 0 else n]
            corners = [v.split("/") for v in values]
            if len(corners) < 3: raise ValueError("Face needs at least three corners")
            pts = [index(c[0], positions) for c in corners]
            face_normal = normal(*pts[:3])
            start = len(vertices)
            for p,c in zip(pts,corners):
                uv = index(c[1],texcoords) if len(c)>1 and c[1] else [0,0]
                n = index(c[2],normals) if len(c)>2 and c[2] else face_normal
                vertices.append([*p,*n,uv[0],1-uv[1]])
            if len(corners) in (3,4):
                faces.append(list(range(start,start+len(corners))))
            else:
                for i in range(1,len(corners)-1):
                    faces.append([start,start+i,start+i+1])
    return {bone: {"vertices": vertices, "quads": faces}}

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--bone", default="body")
    args = parser.parse_args()
    args.output.write_text(json.dumps(convert(args.source,args.bone),separators=(",",":")),encoding="utf-8")
