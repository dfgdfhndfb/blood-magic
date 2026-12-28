"""Build indexed, UV-mapped polygon meshes for the Blood Magic client renderer."""
import json
import math
from pathlib import Path
from build_minion_models import ROOT, RES, thrall, double

def unit(v):
    n = math.sqrt(sum(x*x for x in v))
    return [x/n for x in v]

def build(name, bones):
    rig = json.loads((RES / f"rigs/{name}.json").read_text())
    meshes, swatches = {}, {}
    for (_, _, _, source), bone in zip(bones, rig):
        for cube, src in zip(bone["cubes"], source):
            w,h,d = cube["size"]
            u,v = cube["uv"]
            swatches.setdefault(src[-1], (u+d,v+d,w,h))
    for (_, _, _, source), bone in zip(bones, rig):
        vertices, quads, glow = [], [], []
        def vertex(p, n, uv):
            vertices.append([*p, *n, uv[0]/256, uv[1]/256])
            return len(vertices)-1
        def grid(nu, nv, sample):
            start = len(vertices)
            for j in range(nv+1):
                for i in range(nu+1):
                    p,n,uv = sample(i/nu,j/nv)
                    vertex(p,n,uv)
            for j in range(nv):
                for i in range(nu):
                    a = start+j*(nu+1)+i
                    quads.append([a,a+1,a+nu+2,a+nu+1])
        if name == "blood_thrall" and bone["id"].startswith((
                "fascicle_", "artery_", "blue_branch_", "dorsal_fold_",
                "tendon_", "vessel_", "rib_", "gill_", "claw_ridge_", "jaw_spur_")):
            continue
        for cube, src in zip(bone["cubes"], source):
            first_face = len(quads)
            pos, size, (u,v) = cube["pos"], cube["size"], cube["uv"]
            w,h,d = size
            mat = src[-1]
            swatches.setdefault(mat, (u+d, v+d, w, h))
            if name == "blood_thrall" and bone["id"] == "body":
                continue
            if name == "blood_thrall" and mat in ("flesh","sinew","heart","glow"):
                # Ellipsoidal tissue masses, with a continuous surface and
                # analytic normals. The rig still controls each anatomical part.
                def ellipsoid(s,t):
                    a, b = math.tau*s, math.pi*(t-.5)
                    direction = [math.cos(b)*math.cos(a), math.sin(b), math.cos(b)*math.sin(a)]
                    radii = [w/2,h/2,d/2]
                    ripple = 1 + .025*math.sin(7*a+4*b)*math.cos(b)
                    p = [pos[k]+radii[k]+direction[k]*radii[k]*ripple for k in range(3)]
                    n = unit([direction[k]/radii[k] for k in range(3)])
                    uv = (s*256,128+t*128) if mat in ("flesh","sinew") else (u+d+s*w,v+d+t*h)
                    return p,n,uv
                grid(24,12,ellipsoid)
                if mat in ("heart","glow"): glow.extend(quads[first_face:])
                continue
            rects = [(u+d,v+d,w,h),(u+2*d+w,v+d,w,h),
                     (u,v+d,d,h),(u+d+w,v+d,d,h),
                     (u+d,v,w,d),(u+d+w,v,w,d)]
            # Each face is subdivided and projected onto a rounded cuboid.
            # Normals at shared edges agree, producing continuous highlights.
            faces = [(2,0,0,1),(2,1,0,1),(0,0,2,1),
                     (0,1,2,1),(1,0,0,2),(1,1,0,2)]
            radius = min(min(size)*0.38, 0.85 if mat in ("flesh","sinew","skin") else 0.38)
            for (axis,side,au,av), (tu,tv,tw,th) in zip(faces,rects):
                def sample(s,t,axis=axis,side=side,au=au,av=av,tu=tu,tv=tv,tw=tw,th=th):
                    p = [0.,0.,0.]
                    p[axis] = size[axis]*side
                    p[au],p[av] = size[au]*s,size[av]*t
                    center = [max(radius,min(size[k]-radius,p[k])) for k in range(3)]
                    normal = unit([p[k]-center[k] for k in range(3)])
                    q = [pos[k]+center[k]+normal[k]*radius for k in range(3)]
                    # Continuous low-amplitude relief, with matching gradients
                    # on adjacent faces, breaks up the machined flat surfaces.
                    if mat in ("flesh", "sinew", "heart", "glow", "shell"):
                        amp = 0.035 if mat == "shell" else 0.075
                        gradient = [0.,0.,0.]
                        height = 0.
                        for direction, strength in (((1.8,.5,.9),amp),
                                                    ((.6,1.4,2.1),amp*.45)):
                            phase = sum(q[k]*direction[k] for k in range(3))
                            height += strength*math.sin(phase)
                            for k in range(3):
                                gradient[k] += strength*math.cos(phase)*direction[k]
                        dot = sum(gradient[k]*normal[k] for k in range(3))
                        q = [q[k]+normal[k]*height for k in range(3)]
                        normal = unit([normal[k]-gradient[k]+dot*normal[k] for k in range(3)])
                    return q, normal, (tu+s*tw,tv+t*th)
                grid(max(3,min(10,math.ceil(size[au]*1.5))),
                     max(3,min(10,math.ceil(size[av]*1.5))), sample)
            if mat in ("heart", "glow"):
                glow.extend(quads[first_face:])
        if name == "blood_thrall" and bone["id"] == "body":
            pivot = next(b[2] for b in bones if b[0] == "body")
            def skin(t, angle):
                envelope = max(.0001, math.sin(math.pi*t))**.48
                ripple = 1 + .035*math.sin(angle*9+t*17) + .018*math.sin(angle*17-t*23)
                return [.65*math.sin(t*math.tau) + 6.6*envelope*math.cos(angle)*ripple,
                        20.2+.4*math.sin(t*math.tau)+4.5*envelope*math.sin(angle)*ripple,
                        -7+17*t]
            def skin_sample(s,t):
                t = .0001 + t*.9998
                angle = math.tau*s
                p = skin(t,angle)
                a,b = skin(t,angle-.001),skin(t,angle+.001)
                c,d = skin(max(0,t-.001),angle),skin(min(1,t+.001),angle)
                u = [b[k]-a[k] for k in range(3)]
                v = [d[k]-c[k] for k in range(3)]
                n = unit([u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]])
                return [p[k]-pivot[k] for k in range(3)],n,(s*256,128+t*128)
            grid(64,40,skin_sample)
            # Swept, tapered muscle bundles and vessels hug the skin surface.
            def tube(points, radius, material):
                first_face = len(quads)
                tu,tv,tw,th = swatches[material]
                rings, sides = 20, 8
                start = len(vertices)
                def point(t):
                    return points(t)
                for j in range(rings+1):
                    t = j/rings
                    p = point(t)
                    a,b = point(max(0,t-.001)),point(min(1,t+.001))
                    tangent = unit([b[k]-a[k] for k in range(3)])
                    right = unit([tangent[2],0,-tangent[0]])
                    up = [tangent[1]*right[2]-tangent[2]*right[1],
                          tangent[2]*right[0]-tangent[0]*right[2],
                          tangent[0]*right[1]-tangent[1]*right[0]]
                    r = radius*(0.18+0.82*math.sin(math.pi*t)**0.55)
                    for i in range(sides):
                        angle = 2*math.pi*i/sides
                        n = [math.cos(angle)*right[k]+math.sin(angle)*up[k] for k in range(3)]
                        uv = (i/sides*256,128+t*128) if material == "sinew" else (tu+tw*(i/sides),tv+th*t)
                        vertex([p[k]+r*n[k]-pivot[k] for k in range(3)], n, uv)
                for j in range(rings):
                    for i in range(sides):
                        a = start+j*sides+i
                        b = start+j*sides+(i+1)%sides
                        quads.append([a,b,b+sides,a+sides])
                if material == "heart":
                    glow.extend(quads[first_face:])
            for i in range(18):
                angle = math.pi + i*math.pi/18
                tube(lambda t,a=angle,i=i: skin(.09+.82*t, a+.13*math.sin(t*math.tau+i*.7)),
                     .36 + (i%3)*.10, "sinew")
            for i in range(8):
                angle = math.pi + (i+.5)*math.pi/8
                tube(lambda t,a=angle,i=i: skin(.06+.88*t, a+.20*math.sin(t*math.tau*1.4+i)),
                     .18 + (i%2)*.05, "heart" if i%2 == 0 else "vein")
        if vertices:
            meshes[bone["id"]] = {"vertices": vertices, "quads": quads, "glow": glow}
    out = RES / f"meshes/{name}.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    # Quantization keeps the asset small while retaining sub-pixel precision.
    for mesh in meshes.values():
        mesh["vertices"] = [[round(x,5) for x in v] for v in mesh["vertices"]]
    out.write_text(json.dumps(meshes,separators=(",",":")),encoding="utf-8")
    print(name, sum(len(m["quads"]) for m in meshes.values()), "quads")

if __name__ == "__main__":
    build("blood_thrall",thrall())
    build("blood_double",double())
