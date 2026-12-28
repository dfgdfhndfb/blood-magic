"""Generate editable Blockbench rigs, Minecraft model data and texture atlases."""
import base64
import json
import math
import random
import uuid
from pathlib import Path
from build_blood_tendril import png_rgba

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources/assets/bloodmagic"
OUT = ROOT / "assets/blockbench"
SIZE = 256


def C(x, y, z, w, h, d, material="flesh"):
    return [x, y, z, w, h, d, material]


def thrall():
    bones = []
    def B(name, parent, pivot, *cubes):
        bones.append((name, parent, pivot, cubes))
    # A low, asymmetrical siege organism. The underside stays close to the ground.
    B("body", "root", (0, 23, 0),
      C(-6,19,-6,12,4,12), C(-7,21,-4,14,2,9,"sinew"),
      C(-5,17,-5,10,4,10), C(-3,16,-4,7,3,8,"sinew"),
      C(-6,22,4,11,2,4), C(-8,22,-2,3,2,5), C(5,22,0,4,2,4))
    B("prow", "body", (0,20,-5), C(-4,18,-9,8,4,5),
      C(-3,17,-10,6,2,4,"sinew"), C(-2,20,-11,4,2,3),
      C(-4,19,-10,2,2,3,"shell"), C(2,19,-9,2,2,3,"shell"))
    B("maw", "prow", (0,21,-8), C(-3,21,-10,6,1,2,"dark"),
      C(-3,20,-11,1,2,2,"bone"), C(2,20,-11,1,2,2,"bone"),
      C(-1,21,-11,2,1,2,"heart"))
    B("heart", "body", (0,17,0), C(-2,15,-2,4,3,4,"heart"),
      C(-1,14,-1,2,2,2,"glow"), C(-3,16,-1,1,2,3,"shell"),
      C(2,16,-1,1,2,3,"shell"))
    for i in range(3):
        z = -5+i*4
        B(f"rib_{i}", "body", (0,17,z),
          C(-4,16,z,8,2,2,"shell"), C(-3,15,z,6,2,2,"sinew"),
          C(-1,14,z,2,2,2,"bone"))
    for side, sign in (("left",1),("right",-1)):
        x = 5 if sign > 0 else -8
        z = 0 if sign > 0 else 2
        B(f"arm_{side}", "body", (sign*5,20,z),
          C(x,19,z-3,3,3,6), C(x,18,z-2,3,2,4,"sinew"),
          C(x,20,z+2,3,3,3,"shell"))
        B(f"claw_{side}", f"arm_{side}", (sign*7,21,z-2),
          C(x,21,z-5,3,2,4), C(x,22,z-7,1,2,3,"bone"),
          C(x+2,22,z-6,1,2,2,"bone"))
        B(f"feeler_{side}", "prow", (sign*3,20,-8),
          C(3 if sign>0 else -5,20,-11,2,2,4,"sinew"))
        B(f"tip_{side}", f"feeler_{side}", (sign*4,21,-10),
          C(3 if sign>0 else -5,20,-13,1,2,3,"heart"))
        B(f"flank_{side}", "body", (sign*5,21,4),
          C(4 if sign>0 else -8,20,2,4,3,5),
          C(5 if sign>0 else -8,19,3,3,2,3,"shell"))
    B("tail", "body", (0,22,6), C(-3,21,6,6,2,3),
      C(-2,22,9,4,2,3,"sinew"), C(-1,23,12,2,1,2,"heart"))
    for i in range(4):
        B(f"vessel_{i}", "body", (-4+i*2,18,-2+i),
          C(-4+i*2,17,-3+i,1,1,4,"vein"))
    return bones


def double():
    bones = []
    def B(name, parent, pivot, *cubes):
        bones.append((name, parent, pivot, cubes))
    # A convincing villager silhouette conceals the relic in the lining.
    B("body", "root", (0,12,0), C(-4,10,-2,8,12,4,"robe"),
      C(-4.5,11,-2.5,9,3,5,"trim"), C(-4.5,18,-2.5,9,2,5,"trim"),
      C(-4,21,-2,8,5,4,"robe"), C(-3,25,-2,6,2,4,"trim"),
      C(-1,13,-2.8,2,6,1,"trim"), C(-1,16,-3.2,2,2,1,"heart"))
    B("head", "body", (0,10,0), C(-4,0,-4,8,10,8,"skin"),
      C(-3,-1,-3,6,2,6,"skin"), C(-1.5,5,-7,3,5,3,"skin"),
      C(-4.5,3,-4.5,9,2,2,"trim"), C(-3,4,-4.8,2,1,1,"dark"),
      C(1,4,-4.8,2,1,1,"dark"), C(-4.5,0,2,9,6,3,"trim"))
    for side, s in (("left",1),("right",-1)):
        x = 4 if s>0 else -8
        B(f"arm_{side}", "body", (s*4,12,0), C(x,11,-2,4,9,4,"robe"),
          C(x,18,-2,4,2,4,"trim"))
        B(f"hand_{side}", f"arm_{side}", (s*6,19,-1),
          C(x+0.5,19,-2.5,3,3,4,"skin"))
        B(f"leg_{side}", "root", (s*2,22,0),
          C(-4 if s<0 else 0,22,-1.8,4,9,3.6,"robe"),
          C(-4 if s<0 else 0,29,-2.5,4,3,5,"boot"))
    B("mantle", "body", (0,11,2), C(-5,10,1,10,4,3,"trim"),
      C(-4,13,2,8,7,2,"robe"), C(-2,15,3,4,4,1,"dark"),
      C(-1,16,3.8,2,2,1,"heart"))
    return bones


PALETTES = {
    "flesh": (82, 12, 29), "sinew": (128, 24, 40), "shell": (49, 17, 28),
    "bone": (153, 103, 82), "dark": (35, 10, 23), "heart": (190, 28, 49),
    "glow": (235, 69, 73), "vein": (54, 52, 105), "robe": (77, 30, 47),
    "trim": (125, 76, 56), "skin": (155, 103, 91), "boot": (56, 29, 35)
}

REST = {
    "blood_thrall": {
        "prow": (3, -3, 0), "maw": (-4, 0, 0),
        "rib_0": (0, 0, -4), "rib_1": (0, 3, 3), "rib_2": (0, -3, -2),
        "arm_left": (4, -7, 5), "arm_right": (-3, 9, -5),
        "claw_left": (0, -7, 7), "claw_right": (0, 8, -8),
        "feeler_left": (0, -9, 0), "feeler_right": (0, 12, 0),
        "tail": (0, 7, 0)
    }
}


def animation_clips(name, groups, uid):
    """Editable reference clips. The game uses the corresponding procedural poses."""
    thrall = name == "blood_thrall"
    poses = {
        "idle": (2.0, True, {"body": [(0,0,0), (2,0,0), (0,0,0)],
                           ("heart" if thrall else "head"): [(0,0,0), (0,5,0), (0,0,0)]}),
        "walk": (0.9, True, {}),
        "hurt": (0.35, False, {"body": [(0,0,0), (-13,0,5), (0,0,0)]}),
        "death": (1.0, False, {"body": [(0,0,0), (5,0,4), (14,0,9)]}),
    }
    if thrall:
        poses["walk"][2].update({"arm_left": [(20,0,0),(-20,0,0),(20,0,0)],
                                  "arm_right": [(-20,0,0),(20,0,0),(-20,0,0)],
                                  "tail": [(0,-9,0),(0,9,0),(0,-9,0)]})
        poses["attack"] = (0.65, False, {"prow": [(0,0,0),(-12,0,0),(24,0,0),(0,0,0)],
            "arm_left": [(0,0,0),(-18,0,8),(32,0,12),(0,0,0)],
            "arm_right": [(0,0,0),(-18,0,-8),(32,0,-12),(0,0,0)]})
    else:
        poses["walk"][2].update({"leg_left": [(24,0,0),(-24,0,0),(24,0,0)],
                                  "leg_right": [(-24,0,0),(24,0,0),(-24,0,0)]})
    result = []
    for clip, (length, loop, tracks) in poses.items():
        animators = {}
        for bone, angles in tracks.items():
            if bone not in groups:
                continue
            keys = []
            for i, (x,y,z) in enumerate(angles):
                keys.append({"uuid": uid(f"{clip}/{bone}/{i}"), "channel": "rotation",
                             "time": round(length*i/(len(angles)-1), 5), "interpolation": "linear",
                             "data_points": [{"x": str(-x), "y": str(y), "z": str(-z)}]})
            animators[groups[bone]["uuid"]] = {"name": bone, "type": "bone", "keyframes": keys}
        result.append({"uuid": uid("animation/"+clip), "name": clip, "length": length,
                       "loop": "loop" if loop else "once", "snapping": 24, "animators": animators})
    return result


def generate(name, bones):
    rng = random.Random(7301)
    pixels = bytearray(SIZE*SIZE*4)
    emissive = bytearray(SIZE*SIZE*4)
    runtime, elements, groups, origins = [], [], {}, {"root": (0,0,0)}
    cursor_x = cursor_y = row_height = 0
    def uid(key):
        return str(uuid.uuid5(uuid.NAMESPACE_URL, f"bloodmagic/{name}/{key}"))
    def bbpoint(p):
        return [p[0], 24-p[1], p[2]]
    for bone_name, parent, pivot, cubes in bones:
        if parent not in origins:
            raise ValueError(f"Missing parent {parent}")
        parent_p = origins[parent]
        origins[bone_name] = pivot
        rot = REST.get(name, {}).get(bone_name, (0,0,0))
        rb = {"id": bone_name, "parent": parent,
              "pivot": [pivot[i]-parent_p[i] for i in range(3)],
              "rotation": [math.radians(a) for a in rot], "cubes": []}
        gb = {"uuid": uid("bone/"+bone_name), "name": bone_name, "origin": bbpoint(pivot),
              "rotation": [-rot[0], rot[1], -rot[2]], "children": [], "export": True, "visibility": True}
        groups[bone_name] = gb
        if parent != "root":
            groups[parent]["children"].append(gb)
        for index, cube in enumerate(cubes):
            x,y,z,w,h,d,mat = cube
            # Separate coincident faces by a fraction of a model unit to avoid
            # depth fighting where layered tissue and armor plates overlap.
            offset = (len(elements) + 1) * 0.001
            x, y, z = x + offset*.43, y + offset, z + offset*.71
            tw, th = math.ceil(2*(w+d))+2, math.ceil(h+d)+2
            if cursor_x+tw > SIZE:
                cursor_x, cursor_y, row_height = 0, cursor_y+row_height, 0
            if cursor_y+th > SIZE:
                raise ValueError(f"Atlas overflow: {name}")
            u,v = cursor_x+1, cursor_y+1
            cursor_x += tw
            row_height = max(row_height, th)
            base = PALETTES[mat]
            for py in range(th):
                for px in range(tw):
                    xx, yy = cursor_x-tw+px, cursor_y+py
                    wave = math.sin(px*.53 + math.sin(py*.31)*2.0 + index)
                    fine = math.sin(py*1.7 + px*.19 + math.sin(px*.37))
                    noise = rng.uniform(-1,1)
                    shine = max(0, math.sin(py*.65 + px*.11 + index))**12
                    if mat == "skin":
                        variation = 3*wave + 2*fine + 4*noise
                    elif mat in ("robe", "trim", "boot"):
                        seam = 8 if (px + index*3) % 9 == 0 and py % 4 < 2 else 0
                        variation = 5*wave + 3*fine + 2*noise + seam
                    elif mat in ("shell", "bone"):
                        variation = 9*wave + 3*fine + 2*noise + 8*shine
                    else:
                        variation = 10*wave + 5*fine + 3*noise + 13*shine
                    off = (yy*SIZE+xx)*4
                    pixels[off:off+4] = bytes([max(0,min(255,round(c+variation))) for c in base]+[255])
                    if mat in ("heart", "glow"):
                        emissive[off:off+4] = bytes([190 if mat=="heart" else 255, 30, 48, 210])
            rb["cubes"].append({"pos": [x-pivot[0],y-pivot[1],z-pivot[2]],
                                "size": [w,h,d], "uv": [u,v]})
            # Explicit box UV rectangles mirror Minecraft's ModelPart cuboid layout.
            rects = {
                "west": [u,v+d,u+d,v+d+h], "north": [u+d,v+d,u+d+w,v+d+h],
                "east": [u+d+w,v+d,u+2*d+w,v+d+h],
                "south": [u+2*d+w,v+d,u+2*d+2*w,v+d+h],
                "up": [u+d,v,u+d+w,v+d], "down": [u+d+w,v,u+d+2*w,v+d]}
            eid = uid(f"cube/{bone_name}/{index}")
            e = {"name": f"{bone_name}_{index}", "uuid": eid,
                 "from": [x,24-y-h,z], "to": [x+w,24-y,z+d],
                 "origin": bbpoint(pivot), "autouv": 0,
                 "faces": {f: {"uv": r, "texture": 0, "rotation": 0} for f,r in rects.items()}}
            elements.append(e)
            gb["children"].append(eid)
        runtime.append(rb)
    roots = [groups[b[0]] for b in bones if b[1] == "root"]
    png = png_rgba(SIZE,SIZE,pixels)
    glow = png_rgba(SIZE,SIZE,emissive)
    (RES/"models/entity").mkdir(parents=True, exist_ok=True)
    (RES/"textures/entity").mkdir(parents=True, exist_ok=True)
    OUT.mkdir(parents=True, exist_ok=True)
    (RES/f"models/entity/{name}_rig.json").write_text(json.dumps(runtime,separators=(",",":")), encoding="utf-8")
    (RES/f"textures/entity/{name}.png").write_bytes(png)
    (RES/f"textures/entity/{name}_emissive.png").write_bytes(glow)
    model = {"meta": {"format_version": "4.10", "model_format": "free", "box_uv": False},
             "name": name, "model_identifier": name, "resolution": {"width": SIZE, "height": SIZE},
             "elements": elements, "outliner": roots, "groups": [], "animations": animation_clips(name, groups, uid),
             "textures": [{"id":"0","name":name+".png","width":SIZE,"height":SIZE,
                           "uv_width":SIZE,"uv_height":SIZE,
                           "source":"data:image/png;base64,"+base64.b64encode(png).decode()}]}
    (OUT/f"{name}.bbmodel").write_text(json.dumps(model,indent=2)+"\n", encoding="utf-8")


if __name__ == "__main__":
    generate("blood_thrall", thrall())
    generate("blood_double", double())
