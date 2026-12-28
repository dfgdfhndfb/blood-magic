"""Build a smooth, articulated tentacle and a Blender-compatible OBJ."""
import json
import math
import random
from pathlib import Path
from build_lite_creatures import norm, sub, cross
from build_blood_tendril import png_rgba
from build_minion_models import ROOT, RES

def center(x):
    t=max(0,min(1,(x-3)/13.88))
    return [x,-3.2*math.sin(math.pi*t),1.9*math.sin(math.pi*t*1.5)*math.sin(math.pi*t)**.5]
def radius(x):
    if x<3:
        return 2.1+.55*math.sin((x+7)*math.pi/8) if x<1 else 2.1-(x-1)*.38
    t=(x-3)/13.88
    return max(.035,1.34*(1-t)**.72)
def skin(x,a,scale=1):
    c=center(x)
    tangent=norm(sub(center(min(16.88,x+.001)),center(max(-7,x-.001))))
    side=norm(cross(tangent,[0,1,0])); up=norm(cross(side,tangent))
    r=radius(x)*scale*(1+.045*math.sin(5*a+x*.8)+.025*math.sin(9*a-x*1.2))
    return [c[k]+r*(side[k]*math.cos(a)+up[k]*math.sin(a)) for k in range(3)]
def surface_normal(x,a):
    dx=sub(skin(min(16.88,x+.001),a),skin(max(-7,x-.001),a))
    da=sub(skin(x,a+.001),skin(x,a-.001))
    return norm(cross(dx,da))
def main():
    pivots=[center(-7),center(1)]+[center(3+i*1.05) for i in range(13)]
    bounds=[-7,1]+[3+i*1.05 for i in range(13)]+[16.88]
    faces=[[] for _ in pivots]
    obj=["# Blood Tendril | local bind pose, model units","mtllib blood_tendril.mtl"]
    index=1
    def emit(j,points,normals,uv,mat):
        nonlocal index
        faces[j].append({"p":[[round(q,5) for q in p] for p in points],
                         "ns":[[round(q,5) for q in n] for n in normals],
                         "n":normals[0],"uv":uv})
        obj.append("usemtl "+mat)
        for p in points: obj.append("v "+" ".join(map(str,p)))
        u0,v0,u1,v1=uv
        tex=[(u0,v1),(u1,v1),(u1,v0),(u0,v0)]
        for u,v in tex: obj.append(f"vt {u/128} {1-v/128}")
        for n in normals: obj.append("vn "+" ".join(map(str,n)))
        obj.append("f "+" ".join(f"{k}/{k}/{k}" for k in range(index,index+4)))
        index+=4
    sides,rings=10,2
    for j in range(len(pivots)):
        obj.append(f"g joint_{j:02}")
        lo,hi=bounds[j:j+2]
        for r in range(rings):
            x0=lo+(hi-lo)*r/rings; x1=lo+(hi-lo)*(r+1)/rings
            for s in range(sides):
                a0=math.tau*s/sides; a1=math.tau*(s+1)/sides
                coords=[(x0,a0),(x0,a1),(x1,a1),(x1,a0)]
                emit(j,[skin(x,a) for x,a in coords],[surface_normal(x,a) for x,a in coords],
                     [2+s*12,2+r*27,2+(s+1)*12,2+(r+1)*27],"flesh")
        # Two arteries and a vein follow the surface, tapering toward the tip.
        for lane in range(3):
            def vessel(x,a):
                angle=lane*math.tau/3+x*.31+.20*math.sin(x*.83+lane)
                c=skin(x,angle,1.005)
                n=surface_normal(x,angle)
                tangent=norm(sub(center(min(16.88,x+.001)),center(max(-7,x-.001))))
                b=norm(cross(tangent,n))
                rad=radius(x)*(.085 if lane<2 else .065)
                vn=[n[k]*math.cos(a)+b[k]*math.sin(a) for k in range(3)]
                return [c[k]+rad*vn[k] for k in range(3)],vn
            for r in range(2):
                x0=lo+(hi-lo)*r/2; x1=lo+(hi-lo)*(r+1)/2
                for s in range(5):
                    a0=math.tau*s/5; a1=math.tau*(s+1)/5
                    vals=[vessel(x,a) for x,a in ((x0,a0),(x0,a1),(x1,a1),(x1,a0))]
                    y=96 if lane<2 else 112
                    emit(j,[v[0] for v in vals],[v[1] for v in vals],[2,y+1,62,y+14],
                         "artery" if lane<2 else "vein")
    pix=bytearray(128*128*4); rng=random.Random(23)
    for y in range(128):
        for x in range(128):
            base=([100,22,37] if y<64 else [132,37,47] if y<96 else
                  [185,35,48] if y<112 else [62,54,105])
            w=math.sin(x*.43+2*math.sin(y*.17))+math.sin(x*.97+y*.22)
            shine=max(0,math.cos(x*.25-y*.13))**16
            off=(y*128+x)*4
            pix[off:off+4]=bytes([max(0,min(255,int(c+4*w+12*shine+rng.uniform(-2,2)))) for c in base]+[255])
    (RES/"models/entity/blood_tendril_mesh.json").write_text(
        json.dumps({"pivots":pivots,"faces":faces},separators=(",",":")),encoding="utf-8")
    (RES/"textures/entity/blood_tendril.png").write_bytes(png_rgba(128,128,pix))
    out=ROOT/"assets/models"; out.mkdir(parents=True,exist_ok=True)
    (out/"blood_tendril.obj").write_text("\n".join(obj)+"\n",encoding="utf-8")
    (out/"blood_tendril.mtl").write_text(
        "newmtl flesh\nKd 1 1 1\nmap_Kd ../../src/main/resources/assets/bloodmagic/textures/entity/blood_tendril.png\n"
        "newmtl artery\nKd .75 .15 .2\nnewmtl vein\nKd .25 .22 .5\n",encoding="utf-8")
    print("Blood Tendril:",sum(map(len,faces)),"quads")
if __name__=="__main__": main()
