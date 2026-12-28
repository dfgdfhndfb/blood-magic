"""Rebuild the editable Blockbench project and its Fabric render data. Standard library only."""
import base64
import json
import math
import random
import struct
import uuid
import zlib
from functools import lru_cache
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MODEL = ROOT / "assets/blockbench/blood_tendril_forearm.bbmodel"
SOURCE = ROOT / "tools/blood_tendril_source.json"
RES = ROOT / "src/main/resources/assets/bloodmagic"
TEXTURE = RES / "textures/entity/blood_tendril.png"
MESH = RES / "models/entity/blood_tendril_mesh.json"
FACES = ("north", "south", "west", "east", "up", "down")


def png_rgba(width, height, pixels):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)
    raw = b"".join(b"\0" + bytes(pixels[y * width * 4:(y + 1) * width * 4]) for y in range(height))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def atlas():
    rng = random.Random(38107)
    @lru_cache(maxsize=None)
    def lattice(x, y, seed):
        return random.Random((x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)).uniform(-1, 1)

    def noise(x, y, seed):
        ix, iy = math.floor(x), math.floor(y)
        u, v = x-ix, y-iy
        u, v = u*u*(3-2*u), v*v*(3-2*v)
        a = lattice(ix, iy, seed)*(1-u) + lattice(ix+1, iy, seed)*u
        b = lattice(ix, iy+1, seed)*(1-u) + lattice(ix+1, iy+1, seed)*u
        return a*(1-v) + b*v

    pixels = []
    for y in range(128):
        for x in range(128):
            tile_x, tile_y = x // 32, y // 32
            kind = (tile_y * 4 + tile_x) % 4
            u, v = x % 32, y % 32
            seed = tile_y * 4 + tile_x + 1
            # Domain-warped, elongated fascicles with broken specular ridges.
            warp = v + 4.8*noise(u*.075, v*.10, seed) + 2.1*noise(u*.17, v*.23, seed+9)
            broad = noise(u*.065, warp*.27, seed+17)
            fiber = noise(u*.19, warp*1.15, seed+31)
            grain = rng.uniform(-1, 1)
            shine = max(0, noise(u*.12, warp*.65, seed+48) - .25) ** 1.7
            shine *= max(0, noise(u*.08, v*.13, seed+53) + .48)
            if kind == 0:
                base, spread = (64, 8, 23), (24, 5, 9)
            elif kind == 1:
                base, spread = (94, 15, 32), (30, 7, 11)
            elif kind == 2:
                base, spread = (47, 48, 91), (13, 12, 23)
            else:
                base, spread = (173, 29, 43), (28, 9, 9)
            for c in range(3):
                value = base[c] + spread[c] * (broad * .73 + fiber * .23 + grain * .04)
                value += (115, 85, 90)[c] * shine
                pixels.append(max(0, min(255, round(value))))
            pixels.append(255)
    return png_rgba(128, 128, pixels)


def rotation(element):
    rot = element.get("rotation", [0, 0, 0])
    if isinstance(rot, dict):
        values = [0., 0., 0.]
        values["xyz".index(rot["axis"])] = rot["angle"]
        return values
    return rot


def rotate(point, origin, angles):
    x, y, z = (point[i] - origin[i] for i in range(3))
    for axis, degrees in enumerate(angles):
        a = math.radians(degrees)
        c, s = math.cos(a), math.sin(a)
        if axis == 0:
            y, z = y*c-z*s, y*s+z*c
        elif axis == 1:
            x, z = x*c+z*s, -x*s+z*c
        else:
            x, y = x*c-y*s, x*s+y*c
    return [x+origin[0], y+origin[1], z+origin[2]]


def corners(lo, hi):
    x, y, z = lo
    X, Y, Z = hi
    return {
        "north": [(X,y,z),(x,y,z),(x,Y,z),(X,Y,z)],
        "south": [(x,y,Z),(X,y,Z),(X,Y,Z),(x,Y,Z)],
        "west": [(x,y,z),(x,y,Z),(x,Y,Z),(x,Y,z)],
        "east": [(X,y,Z),(X,y,z),(X,Y,z),(X,Y,Z)],
        "up": [(x,Y,Z),(X,Y,Z),(X,Y,z),(x,Y,z)],
        "down": [(x,y,z),(X,y,z),(X,y,Z),(x,y,Z)],
    }


def normal(points):
    a = [points[1][i]-points[0][i] for i in range(3)]
    b = [points[2][i]-points[0][i] for i in range(3)]
    n = [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]]
    length = math.sqrt(sum(v*v for v in n))
    return [v/length for v in n]


def group(name, origin, children):
    return {"uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, "bloodmagic/tendril/" + name)),
            "name": name, "origin": origin, "rotation": [0,0,0], "color": 0,
            "export": True, "visibility": True, "autouv": 0, "children": children}


def attach_vessels(elements, segments):
    """Fit overlapping vessel cuboids to the changing cross-section of the core."""
    samples = [(0., 0., 0., 2.2, 2.3)]
    for e in segments:
        lo, hi = e["from"], e["to"]
        samples.append(((lo[0]+hi[0])/2, (lo[1]+hi[1])/2, (lo[2]+hi[2])/2,
                        (hi[1]-lo[1])/2, (hi[2]-lo[2])/2))

    def surface(x, phase):
        j = next((i for i in range(len(samples)-1) if samples[i+1][0] >= x), len(samples)-2)
        a, b = samples[j], samples[j+1]
        t = max(0., min(1., (x-a[0])/(b[0]-a[0])))
        _, cy, cz, ry, rz = [a[k]+(b[k]-a[k])*t for k in range(5)]
        angle = phase + x * .43
        return (x, cy + ry*.87*math.cos(angle), cz + rz*.87*math.sin(angle))

    for label, phase, radius in (("Artery ", .2, .15), ("Vein ", 2.3, .105), ("Capillary ", 4.4, .075)):
        vessels = [e for e in elements if e["name"].startswith(label)]
        vessels.sort(key=lambda e: int(e["name"].split()[-1]))
        end = samples[-1][0]
        for i, e in enumerate(vessels):
            a = surface(end*i/len(vessels), phase)
            b = surface(end*(i+1)/len(vessels), phase)
            delta = [b[k]-a[k] for k in range(3)]
            length = math.sqrt(sum(v*v for v in delta))
            center = [(a[k]+b[k])/2 for k in range(3)]
            half = [length/2 + radius*.55, radius, radius]
            e["from"] = [center[k]-half[k] for k in range(3)]
            e["to"] = [center[k]+half[k] for k in range(3)]
            e["origin"] = center
            e["rotation"] = [0, -math.degrees(math.asin(delta[2]/length)),
                             math.degrees(math.atan2(delta[1], delta[0]))]

    # Smaller offshoots begin on the main vessels and taper across the muscle surface.
    for branch, (start, span, phase, bend, artery) in enumerate((
            (1.1, 3.8, .2, 1.05, True), (3.7, 4.1, 2.3, -1.1, False),
            (7.0, 3.8, .2, -1.15, True), (9.6, 3.9, 2.3, 1.15, False))):
        for i in range(6):
            t0, t1 = i/6, (i+1)/6
            a = surface(start + span*t0, phase + bend*t0)
            b = surface(start + span*t1, phase + bend*t1)
            delta = [b[k]-a[k] for k in range(3)]
            length = math.sqrt(sum(v*v for v in delta))
            center = [(a[k]+b[k])/2 for k in range(3)]
            radius = .072 * (1 - .70*t0)
            half = [length/2 + radius*.65, radius, radius]
            label = "Arterial branch" if artery else "Fine vein"
            elements.append({"name": f"{label} {branch+1}.{i+1}",
                             "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"bloodmagic/branch/{branch}/{i}")),
                             "from": [center[k]-half[k] for k in range(3)],
                             "to": [center[k]+half[k] for k in range(3)], "origin": center,
                             "rotation": [0, -math.degrees(math.asin(delta[2]/length)),
                                          math.degrees(math.atan2(delta[1], delta[0]))], "color": 2})


def sculpt_fibers(elements, segments):
    """Layer tapered muscle bundles over a narrower, continuous internal core."""
    samples = [(-7., 0., 0., 3., 3.), (-1., 0., 0., 3., 3.), (2., 0., 0., 2.2, 2.3)]
    for e in segments:
        lo, hi = e["from"], e["to"]
        samples.append(((lo[0]+hi[0])/2, (lo[1]+hi[1])/2, (lo[2]+hi[2])/2,
                        (hi[1]-lo[1])/2, (hi[2]-lo[2])/2))

    def section(x):
        j = next((i for i in range(len(samples)-1) if samples[i+1][0] >= x), len(samples)-2)
        a, b = samples[j], samples[j+1]
        t = max(0., min(1., (x-a[0])/(b[0]-a[0])))
        return [a[k]+(b[k]-a[k])*t for k in range(5)]

    def point(x, lane):
        _, cy, cz, ry, rz = section(x)
        angle = lane*math.tau/7 + x*.19 + .13*math.sin(x*.46 + lane)
        return [x, cy + .73*ry*math.cos(angle), cz + .73*rz*math.sin(angle)]

    # The core remains inside the surrounding bundles instead of presenting a flat box face.
    for e in elements:
        if e["name"].startswith(("Forearm core", "Brachioradialis", "Flexor mass", "Hand heel",
                                 "Palm bridge", "Fused tendon", "Radial muscle", "Ulnar muscle", "Tendril segment")):
            for axis in (1, 2):
                middle = (e["from"][axis]+e["to"][axis])/2
                factor = .55 if e["name"].startswith("Forearm core") else .68
                e["from"][axis] = middle + (e["from"][axis]-middle)*factor
                e["to"][axis] = middle + (e["to"][axis]-middle)*factor
    originals = [e for e in elements if e["name"].startswith("Myofiber")]
    elements[:] = [e for e in elements if not e["name"].startswith("Myofiber")]
    for lane in range(7):
        count = 15
        edges = [-6.95] + [-6.95 + (22.95*i/count) + .17*math.sin(i*1.7+lane*2.1)
                          for i in range(1, count)] + [16.0]
        for i in range(count):
            a, b = point(edges[i], lane), point(edges[i+1], lane)
            delta = [b[k]-a[k] for k in range(3)]
            length = math.sqrt(sum(v*v for v in delta))
            center = [(a[k]+b[k])/2 for k in range(3)]
            _, _, _, ry, rz = section(center[0])
            radius = max(.06, min(ry, rz)*(.225 + .018*math.sin(i*2.1+lane)))
            half = [length/2 + radius*.40, radius, radius]
            n = lane*count+i
            e = dict(originals[n]) if n < len(originals) else {
                "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"bloodmagic/muscle/{n}")), "color": 2}
            e.update({"name": f"Muscle fiber {lane+1}.{i+1}",
                      "from": [center[k]-half[k] for k in range(3)],
                      "to": [center[k]+half[k] for k in range(3)], "origin": center,
                      "rotation": [0, -math.degrees(math.asin(delta[2]/length)),
                                   math.degrees(math.atan2(delta[1], delta[0]))]})
            elements.append(e)


def main():
    model = json.loads(SOURCE.read_text(encoding="utf-8"))
    elements = model["elements"]
    segments = [e for e in elements if e["name"].startswith("Tendril segment")]
    if len(segments) != 13:
        raise ValueError("Expected 13 tendril segments")
    segments.sort(key=lambda e: e["from"][0])
    attach_vessels(elements, segments)
    sculpt_fibers(elements, segments)
    pivots = [[-7,0,0], [1,0,0]] + [e["origin"] for e in segments]
    buckets = [{} for _ in pivots]
    runtime = [[] for _ in pivots]
    texture = atlas()
    for index, e in enumerate(elements):
        e["rotation"] = rotation(e)
        e.setdefault("origin", [(a+b)/2 for a,b in zip(e["from"],e["to"])])
        center_x = (e["from"][0]+e["to"][0]) / 2
        if center_x < 1:
            bone = 0
        elif center_x < 3.2:
            bone = 1
        else:
            bone = 2 + min(range(13), key=lambda j: abs(center_x - (segments[j]["from"][0]+segments[j]["to"][0])/2))
        name = e["name"].lower()
        category = ("Arteries" if "arter" in name else "Veins" if "vein" in name or "vessel" in name or "capillary" in name
                    else "Muscle fibers" if "fiber" in name or "muscle" in name or "tendon" in name else "Core")
        buckets[bone].setdefault(category, []).append(e["uuid"])
        kind = 3 if category == "Arteries" else 2 if category == "Veins" else 1 if category == "Muscle fibers" else 0
        faces = {}
        mesh_faces = []
        for f, points in corners(e["from"], e["to"]).items():
            # Use varied atlas tiles with a two-pixel inset to avoid mip bleed.
            tx, ty = (index + FACES.index(f)*3) % 4, kind
            uv = [tx*32+2, ty*32+2, tx*32+30, ty*32+30]
            faces[f] = {"uv": uv, "texture": 0, "rotation": 0}
            pts = [rotate(p, e["origin"], e["rotation"]) for p in points]
            mesh_faces.append({"p": pts, "n": normal(pts), "uv": uv})
        e["faces"] = faces
        e["autouv"] = 0
        runtime[bone].extend(mesh_faces)
    def subgroups(i):
        return [group(f"{i:02d} {category}", pivots[i], ids) for category, ids in buckets[i].items()]

    child = None
    for i in range(len(pivots)-1, 1, -1):
        children = subgroups(i) + ([child] if child else [])
        child = group(f"Tendril {i-1:02d}", pivots[i], children)
    transition = group("Wrist transition", pivots[1], subgroups(1) + [child])
    model["outliner"] = [group("Forearm", pivots[0], subgroups(0) + [transition])]
    model["groups"] = []
    model["meta"] = {"format_version": "4.10", "model_format": "free", "box_uv": False}
    model["resolution"] = {"width": 128, "height": 128}
    model["textures"] = [{"id": "0", "name": "blood_tendril.png", "width": 128, "height": 128,
                          "uv_width": 128, "uv_height": 128, "particle": False,
                          "source": "data:image/png;base64," + base64.b64encode(texture).decode()}]
    TEXTURE.parent.mkdir(parents=True, exist_ok=True)
    MESH.parent.mkdir(parents=True, exist_ok=True)
    TEXTURE.write_bytes(texture)
    MODEL.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    MESH.write_text(json.dumps({"pivots": pivots, "faces": runtime}, separators=(",", ":")), encoding="utf-8")


if __name__ == "__main__":
    main()
