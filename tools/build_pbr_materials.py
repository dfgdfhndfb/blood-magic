"""Generate packed PBR atlases. Requires NumPy and SciPy.

Quadrants are albedo, tangent-space normal, and occlusion/roughness/metallic.
The unused fourth quadrant is reserved.
"""
from pathlib import Path
import numpy as np
from scipy.ndimage import gaussian_filter
from build_blood_tendril import png_rgba

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/bloodmagic/textures/entity"
size = 1024
y,x = np.mgrid[0:size,0:size]/size
for name, seed in (("blood_thrall",153),("blood_double",817)):
    rng=np.random.default_rng(seed)
    def noise(scale):
        n=gaussian_filter(rng.normal(size=(size,size)),scale,mode="wrap")
        return n/max(n.std(),1e-8)
    broad, pores, grain = noise(16), noise(2), noise(.65)
    warp=x+.025*np.sin(2*np.pi*(y*5+x*3))+.009*np.sin(2*np.pi*(y*13-x*7))
    fibers=np.sin(2*np.pi*(warp*61+y*9))
    ridges=np.maximum(0,np.cos(2*np.pi*(warp*23-y*4)))**5
    if name == "blood_thrall":
        height=.20*broad+.075*pores+.16*fibers+.55*ridges
        rough=np.clip(.31+.055*broad+.035*pores-.09*ridges,.13,.62)
    else:
        height=.12*broad+.12*pores+.045*grain
        rough=np.clip(.64+.055*broad+.035*pores,.4,.88)
    dy,dx=np.gradient(height)
    nx,ny=-dx*2.8,-dy*2.8
    norm=np.sqrt(nx*nx+ny*ny+1)
    normal=np.stack((nx/norm,ny/norm,1/norm),axis=-1)*.5+.5
    albedo=np.clip(239+2*broad+2*pores+(3*fibers+3*ridges if name=="blood_thrall" else 0),220,255)
    orm=np.stack((np.clip(.94+.015*pores,.75,1),rough,np.zeros_like(rough)),axis=-1)
    atlas=np.full((size*2,size*2,4),255,dtype=np.uint8)
    atlas[:size,:size,:3]=albedo[:,:,None].astype(np.uint8)
    atlas[:size,size:,:3]=np.clip(normal*255,0,255).astype(np.uint8)
    atlas[size:,:size,:3]=np.clip(orm*255,0,255).astype(np.uint8)
    (root/f"{name}_pbr.png").write_bytes(png_rgba(size*2,size*2,atlas.tobytes()))
