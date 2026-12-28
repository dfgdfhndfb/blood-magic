"""Generate the shared animated mote and vapour sprites used by every ability."""
from pathlib import Path
import math
from build_blood_tendril import png_rgba

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/bloodmagic"


def sprite(kind, frame):
    size = 24
    pixels = []
    for y in range(size):
        for x in range(size):
            u, v = (x-11.5)/11.5, (y-11.5)/11.5
            if kind == "mote":
                # A tapered droplet with a small, off-center glint.
                u += .10*math.sin(v*4 + frame*.7)
                radius = (u/(.48 + .12*(v+1)))**2 + (v/.83)**2
                alpha = max(0, min(1, (1-radius)*3.5))
                glint = max(0, 1-((u+.15)**2/.025 + (v+.32)**2/.05))
                shade = max(0, min(255, int(172 + 55*(1-v)/2 + 40*glint)))
            else:
                u += .16*math.sin(v*4 + frame*.8)
                cloud = max(0, 1-u*u-v*v)
                wisps = .72 + .16*math.sin(7*u+3*v+frame) + .12*math.cos(5*v-4*u)
                alpha = cloud**2 * wisps
                shade = 205
            pixels.extend((shade, shade, shade, round(255*alpha)))
    return png_rgba(size, size, pixels)


if __name__ == "__main__":
    dest = ROOT / "textures/particle"
    dest.mkdir(parents=True, exist_ok=True)
    for kind in ("mote", "vapor"):
        for frame in range(4):
            (dest / f"blood_{kind}_{frame}.png").write_bytes(sprite(kind, frame))
        (ROOT / f"particles/blood_{kind}.json").write_text(
            '{\n  "textures": [\n' + ",\n".join(f'    "bloodmagic:blood_{kind}_{i}"' for i in range(4))
            + "\n  ]\n}\n", encoding="utf-8")
