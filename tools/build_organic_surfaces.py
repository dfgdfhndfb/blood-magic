"""Build continuous, skinned organic surfaces from smooth implicit volumes.

Requires NumPy and SciPy. Runtime assets have no Python dependencies.
"""
import json
import math
from pathlib import Path
import numpy as np
from scipy.ndimage import gaussian_filter
from build_minion_models import RES, thrall, double
from build_blood_tendril import png_rgba

MATS = ["flesh","sinew","shell","bone","dark","heart","vein","robe","trim","skin","boot","eye","eye_white"]
PALETTE = [(86,22,37),(126,37,49),(61,25,35),(157,117,90),(40,13,24),
           (192,39,54),(59,67,112),(83,37,53),(133,82,60),(155,105,91),(61,32,39),(30,36,27),(194,167,145)]

def texture(name):
    rng = np.random.default_rng(441)
    atlas = np.zeros((1024,1024,4),dtype=np.uint8)
    glow = np.zeros_like(atlas)
    y,x = np.mgrid[0:256,0:256]/256
    for i,(mat,base) in enumerate(zip(MATS,PALETTE)):
        noise = gaussian_filter(rng.normal(size=(256,256)), 3, mode="wrap")
        noise /= max(noise.std(),1e-6)
        warp = x + .045*np.sin(2*np.pi*(2*y+3*x)) + .018*np.sin(2*np.pi*(5*y-2*x))
        fiber = np.sin(2*np.pi*(warp*18+y*3))
        fine = np.maximum(0,np.sin(2*np.pi*(warp*51-y*5)))**10
        wet = np.maximum(0,np.cos(2*np.pi*(warp*7-y*3)))**28
        if mat in ("flesh","sinew","heart","vein"):
            variation = 8*fiber + 10*fine + 2*noise
            rgb = np.array(base)[None,None,:] + variation[:,:,None]*np.array([1,.5,.65])
            rgb += wet[:,:,None]*np.array([51,39,37])
            if mat in ("flesh","sinew"):
                vessel = np.abs(np.sin(2*np.pi*(warp*3+y*.7)))
                mask = np.clip((.045-vessel)/.045,0,1)*.75
                rgb = rgb*(1-mask[:,:,None])+np.array([57,58,99])*mask[:,:,None]
        else:
            variation = 3*noise + (4*fiber if mat in ("robe","trim","shell") else 0)
            rgb = np.array(base)[None,None,:]+variation[:,:,None]
        a,b = (i//4)*256,(i%4)*256
        # Neutral detail map, multiplied by smoothly blended vertex colors.
        detail = (3*fiber + 4*fine + 7*wet) if name == "blood_thrall" else 0
        grey = np.clip(239 + detail + 1.5*noise, 210, 255)
        atlas[a:a+256,b:b+256,:3] = grey[:,:,None].astype(np.uint8)
        atlas[a:a+256,b:b+256,3] = 255
        if mat == "heart":
            glow[a:a+256,b:b+256,:] = [210,36,48,210]
    folder = RES/"textures/entity"
    # Glow faces use the same UVs as the surface. Face selection is in the mesh.
    glow[:256,:256] = [255,255,255,255]
    (folder/f"{name}_organic.png").write_bytes(png_rgba(1024,1024,atlas.tobytes()))
    (folder/f"{name}_organic_glow.png").write_bytes(png_rgba(1024,1024,glow.tobytes()))

def build(name, bones):
    shapes = []
    def ell(bone, center, radii, mat="flesh", blend=.65, axis=None):
        basis = np.eye(3)
        if axis is not None:
            z = np.array(axis,dtype=float); z /= np.linalg.norm(z)
            x = np.cross([0,1,0],z)
            if np.linalg.norm(x)<.01: x = np.cross([1,0,0],z)
            x /= np.linalg.norm(x); y = np.cross(z,x)
            basis = np.array([x,y,z])
        shapes.append((bone,np.array(center),np.array(radii),basis,mat,blend))
    def span(bone, a, b, width, height, mat="flesh", blend=.55):
        a,b = np.array(a,dtype=float),np.array(b,dtype=float)
        ell(bone,(a+b)/2,(width,height,np.linalg.norm(b-a)/2+width*.55),mat,blend,b-a)
    if name == "blood_thrall":
        ell("body",(0,20.2,1),(5.4,3.8,8.4))
        ell("body",(-2.1,18.5,0),(3.5,2.6,6.6),"sinew",1.1)
        ell("body",(2.4,18.8,1.4),(3.6,2.8,6.3),"sinew",1.1)
        ell("prow",(0,19.9,-6.9),(4.4,3.2,4.6),"flesh",1.0)
        ell("maw",(0,22,-9.4),(3.1,1.5,2.1),"dark",.45)
        ell("heart",(0,15.7,.1),(2.1,1.6,2.5),"heart",.45)
        for s in (-1,1):
            ell("prow",(s*2.6,18.4,-9.2),(.85,.7,1.05),"eye",.18)
            ell("body",(s*2.35,17.1,1.0),(2.5,1.45,6.5),"shell",.55)
            for j in range(3):
                ell("maw",(s*(.8+j*.8),21.5,-10.5+j*.15),(.32,.85,.55),"bone",.13)
            for j in range(3):
                span("body",(s*(1.0+j*1.55),16.6+j*.55,-4.8),
                     (s*(1.5+j*1.4),16.8+j*.65,6.4),.62,.55,"sinew",.42)
        span("tail",(0,21.6,6),(1.6,23,13),1.8,1.25,"sinew",.8)
        for side,s in (("left",1),("right",-1)):
            z = 0 if s>0 else 2
            span("arm_"+side,(s*4.5,20,z+1),(s*8,21,z-2),1.9,1.75,"flesh",1.0)
            span("claw_"+side,(s*8,21,z-2),(s*8.6,22.6,z-7),1.15,1.1,"bone",.5)
            span("flank_"+side,(s*4.8,21.4,3),(s*7,22.1,6),1.7,1.5,"flesh",.9)
            for j in range(3):
                z0 = -5+j*4
                sweep = -2.0 if j == 0 else 2.0 if j == 2 else .7
                leg = f"tendon_{side}_{j}"
                span(leg,(s*4.3,20,z0),(s*(8.5+j*.35),18.7,z0+sweep),1.1,1.05,"flesh",.7)
                span(leg,(s*(8.5+j*.35),18.7,z0+sweep),(s*(10.5+j*.3),23,z0+sweep*1.7),
                     .82,.85,"sinew",.38)
                span(leg,(s*(10.5+j*.3),23,z0+sweep*1.7),(s*(11.5+j*.3),24,z0+sweep*2),
                     .42,.5,"bone",.2)
            span("feeler_"+side,(s*2.7,19,-8),(s*4.2,19.8,-11),.7,.7,"sinew",.45)
            span("tip_"+side,(s*4.2,19.8,-11),(s*4.8,21,-13),.43,.5,"heart",.23)
            for j in range(3):
                span("body",(s*(1.2+j*1.5),16.9+j*.75,-4.7),
                     (s*(1.8+j*1.3),17.6+j*.9,6.5),.65,.65,"sinew",.5)
            for j in range(2):
                span("claw_"+side,(s*(7.4+j*1.1),22,z-4.8),
                     (s*(7.7+j*1.1),23,z-7.5),.4,.5,"bone",.22)
    else:
        ell("body",(0,16.5,0),(4.3,7.6,2.8),"robe",.8)
        ell("body",(0,21.7,.1),(4.6,4.4,3.0),"robe",.9)
        ell("body",(0,23.1,.1),(5.2,5.5,3.35),"robe",.65)
        ell("body",(0,18.3,0),(4.45,.75,2.95),"trim",.22)
        for s in (-1,1):
            for j in range(3):
                span("body",(s*(.8+j*1.25),19.5,-2.7),
                     (s*(1.0+j*1.55),26,-2.7),.35,.5,"robe",.2)
        ell("head",(0,5,0),(4.1,5.9,4.0),"skin",.7)
        ell("head",(0,7.4,-4.1),(1.55,3.0,2.35),"skin",.65)
        ell("mantle",(0,12,1.1),(5.0,2.3,3.2),"trim",.7)
        for side,s in (("left",1),("right",-1)):
            ell("head",(s*2.0,4.1,-3.6),(1.5,.65,.8),"trim",.3)
            ell("head",(s*2.0,5.25,-3.75),(.92,.58,.65),"eye_white",.10)
            ell("head",(s*2.0,5.25,-4.27),(.36,.46,.3),"eye",.08)
            ell("head",(s*1.9,7.1,-3.3),(1.4,1.25,.75),"skin",.5)
            ell("head",(s*4.0,6.5,.15),(.85,1.45,1.0),"skin",.4)
            ell("head",(s*.85,8.6,-5.35),(.3,.25,.3),"dark",.10)
            span("arm_"+side,(s*3.9,12,0),(s*5.5,18,-1.4),1.75,1.75,"robe",.85)
            span("arm_"+side,(s*5.5,18,-1.4),(s*2.8,19,-3.2),1.5,1.5,"robe",.65)
            ell("hand_"+side,(s*2.6,19,-3.2),(1.5,1.35,1.25),"skin",.5)
            span("leg_"+side,(s*2,22,0),(s*2,29,0),1.85,1.8,"robe",.7)
            ell("leg_"+side,(s*2,30.4,-.8),(2.0,1.7,3.1),"boot",.45)
        ell("head",(0,9.5,-3.4),(1.6,.42,.65),"dark",.15)
        ell("body",(0,16.4,0),(1.0,1.8,.7),"heart",.25)

    bone_ids = [b[0] for b in bones]
    def distance(points, shape):
        _,c,r,basis,_,_ = shape
        q = (points-c) @ basis.T
        return (np.sqrt(np.sum((q/r)**2,axis=-1))-1)*min(r)
    step = .45
    low = np.min([c-np.abs(basis.T)@r for _,c,r,basis,_,_ in shapes],axis=0)-2
    high = np.max([c+np.abs(basis.T)@r for _,c,r,basis,_,_ in shapes],axis=0)+2
    axes = [np.arange(low[i],high[i]+step,step) for i in range(3)]
    xyz = np.stack(np.meshgrid(*axes,indexing="ij"),axis=-1)
    field = np.full(xyz.shape[:-1],1e6)
    for shape in shapes:
        d = distance(xyz,shape); k = shape[-1]
        h = np.clip(.5+.5*(d-field)/k,0,1)
        field = d*(1-h)+field*h-k*h*(1-h)
    # Small continuous relief, independent of tessellation.
    if name == "blood_thrall":
        field += .065*np.sin(xyz[...,0]*3+np.sin(xyz[...,2]*2))*np.sin(xyz[...,1]*2+xyz[...,2])
        x,y,z=xyz[...,0],xyz[...,1],xyz[...,2]
        dorsal=np.exp(-((y-16.7)/1.7)**2)*np.exp(-((z-1)/7.2)**6)
        # A shallow dorsal suture and curved chitin folds are part of the
        # surface field, so their normals and animation remain continuous.
        field += .32*np.exp(-(x/.38)**2)*dorsal
        for seam in (-3.8,-.7,2.5,5.5):
            field += .16*np.exp(-((z-seam-.055*x*x)/.38)**2)*dorsal
    gradients = np.stack(np.gradient(field,step),axis=-1).reshape(-1,3)
    dims = field.shape
    offsets = np.array([[0,0,0],[1,0,0],[0,1,0],[1,1,0],[0,0,1],[1,0,1],[0,1,1],[1,1,1]])
    corners = [field[a:a+dims[0]-1,b:b+dims[1]-1,c:c+dims[2]-1] for a,b,c in offsets]
    active = np.argwhere((np.minimum.reduce(corners)<0)&(np.maximum.reduce(corners)>=0))
    corner_idx = np.ravel_multi_index((active[:,None,:]+offsets).transpose(2,0,1),dims)
    flat = field.ravel()
    edges = []
    for tet in ((0,1,3,7),(0,3,2,7),(0,2,6,7),(0,6,4,7),(0,4,5,7),(0,5,1,7)):
        ids = corner_idx[:,tet]
        mask = np.sum((flat[ids]<0)*(1<<np.arange(4)),axis=1)
        for case in range(1,15):
            cells = ids[mask==case]
            if not len(cells): continue
            ins = [i for i in range(4) if case & (1<<i)]
            outs = [i for i in range(4) if not case & (1<<i)]
            if len(ins)==1 or len(outs)==1:
                pairs = [(i,j) for i in ins for j in outs]
                edges.append(cells[:,np.array(pairs)])
            else:
                a,b=ins; c,d=outs
                for pairs in ([(a,c),(a,d),(b,d)],[(a,c),(b,d),(b,c)]):
                    edges.append(cells[:,np.array(pairs)])
    edge_faces = np.sort(np.concatenate(edges,axis=0),axis=-1)
    unique, inverse = np.unique(edge_faces.reshape(-1,2),axis=0,return_inverse=True)
    faces = inverse.reshape(-1,3)
    i,j=unique.T
    t=(flat[i]/(flat[i]-flat[j]))[:,None]
    coords=xyz.reshape(-1,3)
    points=coords[i]+t*(coords[j]-coords[i])
    normals=gradients[i]+t*(gradients[j]-gradients[i])
    normals/=np.maximum(np.linalg.norm(normals,axis=1)[:,None],1e-12)
    cross=np.cross(points[faces[:,1]]-points[faces[:,0]],points[faces[:,2]]-points[faces[:,0]])
    flip=np.sum(cross*normals[faces[:,0]],axis=1)<0
    faces[flip]=faces[flip][:,[0,2,1]]
    # Blend the four nearest bone volumes at every vertex.
    bone_dist=np.full((len(points),len(bone_ids)),1e5)
    for shape in shapes:
        bi=bone_ids.index(shape[0])
        bone_dist[:,bi]=np.minimum(bone_dist[:,bi],distance(points,shape))
    joints=np.argsort(bone_dist,axis=1)[:,:4]
    ds=np.take_along_axis(bone_dist,joints,axis=1)
    weights=np.exp(-(ds-ds[:,0,None])/.85)
    weights/=weights.sum(axis=1)[:,None]
    # Material boundaries are split so UVs do not interpolate across tiles.
    mat_dist=np.full((len(points),len(MATS)),1e5)
    for shape in shapes:
        mi=MATS.index(shape[4])
        mat_dist[:,mi]=np.minimum(mat_dist[:,mi],distance(points,shape))
    blend=np.exp(-(mat_dist-mat_dist.min(axis=1)[:,None])/.28)
    blend/=blend.sum(axis=1)[:,None]
    colors=blend @ (np.array(PALETTE,dtype=float)/255)
    if name == "blood_thrall":
        tissue=blend[:,MATS.index("flesh")]+blend[:,MATS.index("sinew")]
        x,y,z=points.T
        phase=1.6*x+.45*y+1.8*np.sin(z*.73)+.65*np.sin(z*1.7+x*.5)
        vein=np.clip(1-np.abs(np.sin(phase))/.28,0,1)*tissue*.5
        colors=colors*(1-vein[:,None])+np.array([.25,.29,.51])*vein[:,None]
    wetness = (blend[:,MATS.index("flesh")] + blend[:,MATS.index("sinew")]
               + blend[:,MATS.index("shell")] + blend[:,MATS.index("heart")])
    wetness *= .8 if name == "blood_thrall" else .08
    colors=np.minimum(1,colors/(239/255))
    p=points; n=normals
    uu=p[:,0]+.43*p[:,2]; vv=p[:,1]+.22*p[:,2]
    u=(.04+.92*(uu-uu.min())/(uu.max()-uu.min()))/4
    v=(.04+.92*(vv-vv.min())/(vv.max()-vv.min()))/4
    vertices=np.column_stack((p,n,u,v))
    def rounded(a): return np.round(a,5).tolist()
    heart_faces=blend[faces,MATS.index("heart")].mean(axis=1)>.75
    skin={"vertices":rounded(vertices),"joints":joints.tolist(),
          "weights":rounded(weights),"colors":rounded(colors),"wetness":rounded(wetness),
          "quads":faces.tolist(),
          "glow":faces[heart_faces].tolist()}
    # Spatial clustering provides a lower-detail mesh for distant entities.
    _,cluster=np.unique(np.floor((points-points.min(axis=0))/.85).astype(int),axis=0,return_inverse=True)
    count=np.bincount(cluster)
    def average(values):
        result=np.zeros((len(count),values.shape[1]))
        np.add.at(result,cluster,values)
        return result/count[:,None]
    low_vertices=average(vertices)
    low_vertices[:,3:6]/=np.maximum(np.linalg.norm(low_vertices[:,3:6],axis=1)[:,None],1e-9)
    influences=np.zeros((len(count),len(bone_ids)))
    for j in range(4):
        np.add.at(influences,(cluster,joints[:,j]),weights[:,j])
    low_joints=np.argsort(-influences,axis=1)[:,:4]
    low_weights=np.take_along_axis(influences,low_joints,axis=1)
    low_weights/=low_weights.sum(axis=1)[:,None]
    low_faces=cluster[faces]
    valid=(low_faces[:,0]!=low_faces[:,1])&(low_faces[:,1]!=low_faces[:,2])&(low_faces[:,0]!=low_faces[:,2])
    low={"vertices":rounded(low_vertices),"joints":low_joints.tolist(),"weights":rounded(low_weights),
         "colors":rounded(average(colors)),"wetness":rounded(average(wetness[:,None])[:,0]),
         "quads":low_faces[valid].tolist(),"glow":low_faces[valid&heart_faces].tolist()}
    mesh={"__skin":skin,"__lod":low}
    (RES/f"meshes/{name}.json").write_text(json.dumps(mesh,separators=(",",":")),encoding="utf-8")
    texture(name)
    print(name,len(vertices),"vertices",len(faces),"triangles")

if __name__ == "__main__":
    build("blood_thrall",thrall())
    build("blood_double",double())
