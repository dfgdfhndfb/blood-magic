"""Low-cost swept meshes for Blood Magic. No third-party dependencies."""
import json
import math
import random
from pathlib import Path
from build_minion_models import ROOT, RES, thrall, double
from build_blood_tendril import png_rgba

MATS = ["flesh","sinew","shell","bone","dark","heart","vein","robe","trim","skin","boot","eye"]
BASE = [(91,24,39),(134,39,49),(61,24,35),(155,112,85),(40,13,24),(190,38,51),
        (59,57,105),(84,37,54),(133,82,60),(155,105,91),(61,32,39),(32,29,25)]

def atlas():
    rng=random.Random(933)
    pix=bytearray(256*256*4); glow=bytearray(len(pix))
    for i,base in enumerate(BASE):
        ox,oy=(i%4)*64,(i//4)*64
        for y in range(64):
            for x in range(64):
                wave=math.sin(x*.49+2*math.sin(y*.13+i))
                ridge=max(0,math.sin(x*.93+y*.13+math.sin(y*.19)))**12
                wet=max(0,math.cos(x*.24-y*.11+i))**18
                v=6*wave+9*ridge+rng.uniform(-2,2)
                if i in (0,1,5): v+=15*wet
                if i in (7,8,9,10,11): v*=.4
                off=((oy+y)*256+ox+x)*4
                pix[off:off+4]=bytes([max(0,min(255,round(c+v))) for c in base]+[255])
                if i==5: glow[off:off+4]=bytes([200,35,48,220])
    return png_rgba(256,256,pix),png_rgba(256,256,glow)

def norm(a):
    l=math.sqrt(sum(x*x for x in a)) or 1
    return [x/l for x in a]
def sub(a,b): return [x-y for x,y in zip(a,b)]
def cross(a,b): return [a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]]
def cat(points,t):
    q=t*(len(points)-1); i=min(int(q),len(points)-2); f=q-i
    a,b,c,d=[points[max(0,min(len(points)-1,k))] for k in (i-1,i,i+1,i+2)]
    return [.5*((2*b[k])+(-a[k]+c[k])*f+(2*a[k]-5*b[k]+4*c[k]-d[k])*f*f
                +(-a[k]+3*b[k]-3*c[k]+d[k])*f*f*f) for k in range(len(b))]
def surface(path,t,a):
    p=cat(path,t)
    tangent=norm(sub(cat(path,min(1,t+.001))[:3],cat(path,max(0,t-.001))[:3]))
    ref=[0,1,0] if abs(tangent[1])<.88 else [0,0,1]
    side=norm(cross(tangent,ref)); up=norm(cross(side,tangent))
    return [p[k]+side[k]*max(.015,p[3])*math.cos(a)+up[k]*max(.015,p[4])*math.sin(a) for k in range(3)]
def loft(path, sides, rings):
    vs=[]; fs=[]
    for j in range(rings+1):
        t=j/rings
        for i in range(sides+1):
            a=math.tau*i/sides
            p=surface(path,t,a)
            da=sub(surface(path,t,a+.001),surface(path,t,a-.001))
            dt=sub(surface(path,min(1,t+.001),a),surface(path,max(0,t-.001),a))
            n=norm(cross(dt,da))
            vs.append((p,n,i/sides,t))
    for j in range(rings):
        for i in range(sides):
            a=j*(sides+1)+i
            fs.append([a,a+1,a+sides+2,a+sides+1])
    return vs,fs

def creature(name,bones):
    pivots={b[0]:b[2] for b in bones}
    meshes={}
    def add(bone,path,mat="flesh",sides=7,rings=7):
        mesh=meshes.setdefault(bone,{"vertices":[],"quads":[],"glow":[]})
        vs,fs=loft(path,sides,rings); start=len(mesh["vertices"])
        pivot=pivots[bone]; mi=MATS.index(mat)
        for p,n,u,v in vs:
            # Inset UVs avoid neighboring material tiles.
            mesh["vertices"].append([*(round(p[k]-pivot[k],4) for k in range(3)),
                *n,((mi%4)*64+2+u*60)/256,((mi//4)*64+2+v*60)/256])
        faces=[[start+i for i in f] for f in fs]
        mesh["quads"].extend(faces)
        if mat=="heart": mesh["glow"].extend(faces)
    def P(x,y,z,a,b): return [x,y,z,a,b]
    if name=="blood_thrall":
        add("body",[P(0,21,-7,.1,.1),P(-.3,20,-4,4.6,3.2),P(.4,19.8,1,5.4,3.9),
                    P(.5,20.5,6,3.9,2.8),P(0,22,10,.15,.15)],"flesh",10,10)
        add("prow",[P(0,20,-11,.12,.12),P(0,19.5,-9,3.2,2.3),P(0,20,-6,4,2.8),
                    P(0,20,-4,1.5,1.4)],"sinew")
        add("maw",[P(0,22,-11,.1,.1),P(0,22,-9.8,2.7,1),P(0,22,-8,2.5,1)],"dark",8,5)
        add("heart",[P(0,16.5,-2,.15,.15),P(0,15.6,0,1.6,1),P(0,16.7,2,.1,.1)],"heart")
        add("tail",[P(0,21,6,2,1.5),P(1,22,9,1.4,1),P(2,23,12,.7,.6),P(3,23,14,.04,.04)],"sinew")
        for side,s in (("left",1),("right",-1)):
            for j in range(3):
                z=-5+j*4; sweep=(-2,.7,2)[j]
                add(f"tendon_{side}_{j}",[P(s*4,20,z,1,1),P(s*8.5,18.7,z+sweep,1,1),
                    P(s*10.5,23,z+sweep*1.7,.65,.7),P(s*12,24,z+sweep*2,.05,.05)],"sinew",6,6)
            z=0 if s>0 else 2
            add("arm_"+side,[P(s*4,20,z,1.3,1.4),P(s*7.5,20.5,z-2,1.5,1.5),
                             P(s*8.2,21,z-4,.8,.9)],"flesh")
            add("claw_"+side,[P(s*8,21,z-3,.9,1),P(s*8.7,22,z-5,.8,.8),
                               P(s*9.1,23,z-7,.03,.03)],"bone",6,5)
            add("feeler_"+side,[P(s*2.7,19,-8,.65,.65),P(s*4,18.8,-10,.5,.5),
                                 P(s*4.5,20,-11,.25,.25)],"sinew",6,4)
            add("tip_"+side,[P(s*4.5,20,-11,.3,.3),P(s*5,21,-13,.03,.03)],"heart",6,3)
            add("flank_"+side,[P(s*4,21,2,1.5,1.5),P(s*6,21.5,4,1.5,1.2),
                                 P(s*7.5,22.5,7,.15,.15)],"flesh")
        # Thin raised longitudinal ridges follow the body, attached to its bone.
        for j in range(3):
            x=(j-1)*2
            add("body",[P(x,17.5,-4,.08,.08),P(x+.4,16.3,0,.38,.34),
                        P(x-.3,17,4,.3,.3),P(x,19,7,.04,.04)],"sinew",5,5)
    else:
        add("body",[P(0,10,0,1.4,1.4),P(0,13,0,4.2,2.7),P(0,19,0,3.7,2.6),
                    P(0,25,0,5,3),P(0,28,0,4.8,2.8)],"robe",10,9)
        add("head",[P(0,0,0,.15,.15),P(0,2,0,3.4,3.2),P(0,6,0,4,3.7),
                    P(0,9,0,2.7,2.6),P(0,10,0,1,1)],"skin",10,8)
        add("head",[P(0,4,-3.4,.7,.7),P(0,7,-5,1.4,1.3),P(0,9,-4.1,.5,.5)],"skin",7,5)
        add("mantle",[P(0,10,0,2.5,2),P(0,12,0,5.1,3.2),P(0,15,0,4.2,2.8)],"trim",9,5)
        for side,s in (("left",1),("right",-1)):
            add("head",[P(s*.7,4,-3.3,.4,.4),P(s*2,3.8,-3.7,.65,.5),
                        P(s*3.3,4,-3,.1,.1)],"trim",6,4)
            add("head",[P(s*1.1,5.3,-3.6,.1,.1),P(s*2,5.2,-3.9,.52,.5),
                        P(s*2.9,5.3,-3.5,.1,.1)],"eye",6,4)
            add("arm_"+side,[P(s*3.6,12,0,1.6,1.6),P(s*5.4,17.8,-1,1.5,1.5),
                                P(s*2.8,19,-3,1.2,1.2)],"robe",7,7)
            add("hand_"+side,[P(s*3.5,19,-3,.8,.8),P(s*2.2,19,-3.3,1.15,1.1),
                                 P(s*1.3,19,-3.4,.25,.25)],"skin",6,4)
            add("leg_"+side,[P(s*2,22,0,1.7,1.7),P(s*2,28,0,1.6,1.6),
                              P(s*2,30,0,1.2,1.2)],"robe",7,5)
            add("leg_"+side,[P(s*2,29,.2,1.6,1.4),P(s*2,31,-1.1,2,1.3),
                              P(s*2,31,-3.3,.5,.5)],"boot",7,4)
    (RES/f"meshes/{name}.json").write_text(json.dumps(meshes,separators=(",",":")),encoding="utf-8")
    print(name,sum(len(m["quads"]) for m in meshes.values()),"quads")

if __name__=="__main__":
    for name,bones in (("blood_thrall",thrall()),("blood_double",double())):
        creature(name,bones)
    base,glow=atlas()
    for name in ("blood_thrall","blood_double"):
        (RES/f"textures/entity/{name}_lite.png").write_bytes(base)
        (RES/f"textures/entity/{name}_lite_glow.png").write_bytes(glow)
