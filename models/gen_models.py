"""Companions: original low-poly models, written in the game's compiled model format (see meshlib.py).

  Trail Hound      HnBody (main, origin on the ground under the body centre) / HnHead (origin = neck base)
                   HnLeg x4 (origin = shoulder / hip) / HnTail (origin = tail base)
  Companion House  CpHouse (a buildable piece: kennel with a water bowl by the door; origin on the ground,
                   +Z = the door side) with collision points in CpHouse.colliders
Units: metres, Y up, +Z = front. Flat colours from the game's own colour palette on one uniform atlas swatch;
nothing from the game is copied (the atlas is sampled at runtime).

Usage: python3 models/gen_models.py <output folder>     (Python 3 + numpy)
"""
import sys, os, math, struct
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import meshlib
from meshlib import quad, reset, verts, tris, pack_dir, half_bits, R
import numpy as np

# every face uses the atlas' uniform light swatch 'plain1' (constant colour and constant alpha), tinted by the palette
FLAT = 'plain1'
# styles (ttid, palette colour): 0 white, 4 brown, 9 orange, 11 tan, 12 grey, 13 light grey, 14 dark grey, 15 black
def S(c): return (5, c)
WHITE, BROWN, ORANGE, YELLOW, TAN, GREY, LGREY, DGREY, BLACK = S(0), S(4), S(9), S(10), S(11), S(12), S(13), S(14), S(15)
CYAN, BRIGHT, FBXBLUE = S(8), S(19), S(16)   # 19 = the palette's brightest (warm white) colour, used for glowing parts

def tri(p0, p1, p2, region, style):
    layer, x0, y0, x1, y1 = R[region]; ttid, ctid = style
    p = [np.array(q, float) for q in (p0, p1, p2)]
    n = np.cross(p[1] - p[0], p[2] - p[0]); ln = np.linalg.norm(n)
    if ln < 1e-9: return
    n /= ln
    t = p[1] - p[0]; t /= np.linalg.norm(t); b = np.cross(n, t)
    base = len(verts)
    for q, (s, tt) in zip(p, [(0, 0), (1, 0), (0.5, 1)]):
        u = (x0 + s * (x1 - x0)) / meshlib.ATLAS; v = 1.0 - (y1 - tt * (y1 - y0)) / meshlib.ATLAS
        verts.append(dict(pos=q, n=n, uv=(u, v), tile=ttid + ctid * 8, layer=layer, t=t, b=b))
    tris.append((base, base + 1, base + 2))

def face(pts, region, style, centre):
    """planar quad (4 points around the rim) facing away from centre"""
    p = [np.array(q, float) for q in pts]
    n = np.cross(p[1] - p[0], p[3] - p[0])
    if np.linalg.norm(n) < 1e-9: n = np.cross(p[2] - p[1], p[0] - p[1])
    if np.dot(n, np.mean(p, 0) - np.asarray(centre, float)) < 0: p = p[::-1]
    quad(*[tuple(q) for q in p], region, style)

def tface(pts, region, style, centre):
    p = [np.array(q, float) for q in pts]
    n = np.cross(p[1] - p[0], p[2] - p[0])
    if np.dot(n, np.mean(p, 0) - np.asarray(centre, float)) < 0: p = [p[0], p[2], p[1]]
    tri(*p, region, style)

def hexa(c, faces, ctr=None):
    """8-corner block: c = [b0,b1,b2,b3,t0,t1,t2,t3] (rims in the same order). faces = (region, style) for all
    sides or dict side -> (region, style); sides -y +y -z +x +z -x (index order as below)."""
    c = [np.array(q, float) for q in c]; ctr = np.mean(c, 0) if ctr is None else ctr
    sides = {'-y': (0, 1, 2, 3), '+y': (4, 5, 6, 7), '-z': (0, 1, 5, 4), '+x': (1, 2, 6, 5), '+z': (2, 3, 7, 6), '-x': (3, 0, 4, 7)}
    for s, idx in sides.items():
        rs = faces.get(s) if isinstance(faces, dict) else faces
        if rs is None: continue
        face([c[i] for i in idx], rs[0], rs[1], ctr)

def section(z, y0, y1, wb, wt):
    """cross-section rim at z: bottom width wb, top width wt (both full widths), from y0 to y1, as 4 points
    in the hexa order (-x bottom, +x bottom, +x top, -x top)"""
    return [(-wb / 2, y0, z), (wb / 2, y0, z), (wt / 2, y1, z), (-wt / 2, y1, z)]

def loft(secs, faces, cap_front=None, cap_back=None):
    """body along z from a list of sections (each: z, y0, y1, wb, wt). faces: dict 'side'/'top'/'bottom' -> style"""
    rims = [section(*s) for s in secs]
    ctr = np.mean([q for r in rims for q in r], 0)
    for a, b in zip(rims, rims[1:]):
        face([a[0], a[1], b[1], b[0]], *faces['bottom'], ctr)
        face([a[3], a[2], b[2], b[3]], *faces['top'], ctr)
        face([a[1], a[2], b[2], b[1]], *faces['side'], ctr)
        face([a[0], a[3], b[3], b[0]], *faces['side'], ctr)
    if cap_back: face(rims[0], *cap_back, ctr)
    if cap_front: face(rims[-1], *cap_front, ctr)

def bar(p0, p1, w, style, region=FLAT, w1=None):
    """square tube between two points (horns, tail), optionally tapered to w1"""
    p0 = np.array(p0, float); p1 = np.array(p1, float); d = p1 - p0; d /= np.linalg.norm(d)
    up = np.array([0, 1, 0.0]) if abs(d[1]) < 0.9 else np.array([1, 0, 0.0])
    a = np.cross(d, up); a /= np.linalg.norm(a); b = np.cross(d, a)
    h0 = w / 2; h1 = (w if w1 is None else w1) / 2
    c = [p0 - a * h0 - b * h0, p0 + a * h0 - b * h0, p0 + a * h0 + b * h0, p0 - a * h0 + b * h0]
    e = [p1 - a * h1 - b * h1, p1 + a * h1 - b * h1, p1 + a * h1 + b * h1, p1 - a * h1 + b * h1]
    ctr = (p0 + p1) / 2
    for i in range(4):
        face([c[i], c[(i + 1) % 4], e[(i + 1) % 4], e[i]], region, style, ctr)
    face(e, region, style, ctr); face(c, region, style, ctr)

def box(x0, x1, y0, y1, z0, z1, style, region=FLAT):
    hexa([(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1), (x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
         (region, style))

def lathe(profile, n, style, region=None, cx=0.0, cz=0.0, cap_top=True, cap_bottom=True):
    """surface of revolution around the Y axis: profile = [(radius, y), ...] from bottom to top, n segments"""
    region = region or FLAT
    rings = [[(cx + r * math.cos(2 * math.pi * k / n), y, cz + r * math.sin(2 * math.pi * k / n)) for k in range(n)] for r, y in profile]
    ctr = (cx, sum(y for _, y in profile) / len(profile), cz)
    for (ra, ya), (rb, yb), A, B in zip(profile, profile[1:], rings, rings[1:]):
        mid = (cx, (ya + yb) / 2, cz)
        for k in range(n):
            k2 = (k + 1) % n
            if ra < 1e-6:   tface([A[k], B[k], B[k2]], region, style, mid)
            elif rb < 1e-6: tface([A[k], A[k2], B[k]], region, style, mid)
            else:           face([A[k], A[k2], B[k2], B[k]], region, style, mid)
    if cap_bottom and profile[0][0] > 1e-6:
        for k in range(n): tface([rings[0][k], rings[0][(k + 1) % n], (cx, profile[0][1], cz)], region, style, (cx, profile[0][1] + 1, cz))
    if cap_top and profile[-1][0] > 1e-6:
        for k in range(n): tface([rings[-1][k], rings[-1][(k + 1) % n], (cx, profile[-1][1], cz)], region, style, (cx, profile[-1][1] - 1, cz))

def write(path):
    if not tris: raise SystemExit('empty model')
    pos = np.array([v['pos'] for v in verts]); mn = pos.min(0); mx = pos.max(0)
    out = bytearray()
    out += struct.pack('>b', 2)
    out += struct.pack('>4i', len(verts), len(tris), 0, 0)
    out += struct.pack('>3f', *mn) + struct.pack('>3f', *mx)
    out += struct.pack('>4i', 0, 0, 0, 0)
    out += struct.pack('>16f', *[1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1])
    for v in verts:
        out += struct.pack('>3f', *v['pos'])
        out += struct.pack('>I', pack_dir(v['n']))
        out += struct.pack('>I', half_bits(v['uv'][0]) | half_bits(v['uv'][1]) << 16)
        out += struct.pack('>I', (v['tile'] & 0xFF) | 255 << 8 | (v['layer'] & 0xFF) << 16 | 255 << 24)
        out += struct.pack('>I', pack_dir(v['t']))
        out += struct.pack('>I', pack_dir(v['b']))
    for a, b, c in tris: out += struct.pack('>3h', a, b, c)
    open(path, 'wb').write(out)
    return mn, mx

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, 'out')
os.makedirs(OUT, exist_ok=True)
def save(name, colliders=None):
    assert len(verts) < 32000, name
    mn, mx = write(os.path.join(OUT, name + '.model'))
    if colliders is not None:
        with open(os.path.join(OUT, name + ".colliders"), "w") as f:
            f.write("# collision points (x y z); the game puts a sphere around each\n")
            f.writelines(f"{x} {y} {z}\n" for x, y, z in colliders)
    print(f'{name}: {len(verts)} vertices, {len(tris)} triangles, bounds {mn.round(2)} .. {mx.round(2)}')
    reset()

RED, BLUE = S(1), S(2)

# ------------------------------------------------------------------ Trail Hound (about 0.6 m at the shoulder)
# joints in body space (keep in sync with tools/gen_descriptors.py and src/companions/GameBridge.java)
HN_NECK = (0.0, 0.58, 0.30)
HN_HIPS = [(sx * 0.11, 0.48, z) for z in (0.24, -0.26) for sx in (1, -1)]
HN_TAIL = (0.0, 0.57, -0.37)
COAT = {'side': (FLAT, LGREY), 'top': (FLAT, GREY), 'bottom': (FLAT, WHITE)}

def hound_body():
    loft([(-0.38, 0.44, 0.60, 0.20, 0.18), (-0.24, 0.42, 0.63, 0.25, 0.22), (0.00, 0.40, 0.62, 0.24, 0.22),
          (0.22, 0.36, 0.64, 0.26, 0.22), (0.36, 0.40, 0.62, 0.20, 0.16)], COAT, cap_back=(FLAT, GREY), cap_front=(FLAT, WHITE))
    box(-0.07, 0.07, 0.36, 0.42, 0.10, 0.30, WHITE)                                    # chest

def hound_head():
    bar((0, 0.0, -0.04), (0, 0.16, 0.10), 0.15, GREY, w1=0.12)                       # neck
    loft([(0.02, 0.10, 0.28, 0.17, 0.15), (0.16, 0.10, 0.29, 0.19, 0.16), (0.26, 0.11, 0.26, 0.15, 0.12)],
         {'side': (FLAT, LGREY), 'top': (FLAT, GREY), 'bottom': (FLAT, WHITE)}, cap_back=(FLAT, GREY))
    loft([(0.25, 0.11, 0.21, 0.10, 0.08), (0.42, 0.12, 0.19, 0.07, 0.06)],                # muzzle
         {'side': (FLAT, WHITE), 'top': (FLAT, LGREY), 'bottom': (FLAT, WHITE)}, cap_front=(FLAT, BLACK))
    box(-0.025, 0.025, 0.165, 0.20, 0.42, 0.445, BLACK)                                 # nose
    for sx in (1, -1):
        box(sx * 0.07 - 0.015, sx * 0.07 + 0.015, 0.22, 0.245, 0.245, 0.262, BLACK)       # eyes
        hexa([(sx * 0.04, 0.27, 0.10), (sx * 0.10, 0.27, 0.10), (sx * 0.10, 0.27, 0.16), (sx * 0.04, 0.27, 0.16),
              (sx * 0.065, 0.39, 0.115), (sx * 0.075, 0.39, 0.115), (sx * 0.075, 0.39, 0.13), (sx * 0.065, 0.39, 0.13)],
             {'-y': (FLAT, GREY), '+y': (FLAT, DGREY), '-z': (FLAT, DGREY), '+z': (FLAT, WHITE), '+x': (FLAT, DGREY), '-x': (FLAT, DGREY)})

def hound_leg():
    hexa([(-0.03, -0.45, -0.03), (0.03, -0.45, -0.03), (0.03, -0.45, 0.03), (-0.03, -0.45, 0.03),
          (-0.045, 0.02, -0.05), (0.045, 0.02, -0.05), (0.045, 0.02, 0.05), (-0.045, 0.02, 0.05)], (FLAT, LGREY))
    box(-0.04, 0.04, -0.48, -0.44, -0.03, 0.07, WHITE)                                 # paw

def hound_tail():
    bar((0, 0, 0), (0, 0.10, -0.20), 0.07, GREY, w1=0.08)
    bar((0, 0.10, -0.20), (0, 0.14, -0.34), 0.08, LGREY, w1=0.03)
    bar((0, 0.14, -0.34), (0, 0.15, -0.38), 0.03, WHITE, w1=0.01)

# ------------------------------------------------------------------ Companion House (kennel + water bowl)
HOUSE_W, HOUSE_D, WALL_H, ROOF_H = 0.80, 0.70, 1.00, 1.62
DOOR_W, DOOR_H = 0.30, 0.82
BOWL = (0.52, 0.0, 0.98)           # water bowl beside the door (x, ground, z)

def house():
    W, D = HOUSE_W, HOUSE_D
    box(-W - 0.05, W + 0.05, 0.0, 0.08, -D - 0.05, D + 0.05, DGREY)                     # base slab
    box(-W, W, 0.08, 0.10, -D, D, BROWN)                                                # floor
    T = 0.06
    box(-W, W, 0.08, WALL_H, -D, -D + T, TAN)                                           # back wall
    for s in (1, -1):
        box(s * W, s * (W - T), 0.08, WALL_H, -D, D, TAN)                              # side walls
        box(s * DOOR_W, s * W, 0.08, WALL_H, D - T, D, TAN)                            # front, beside the door
        box(s * DOOR_W - 0.03, s * DOOR_W + 0.03, 0.08, DOOR_H + 0.04, D - 0.005, D + 0.02, BROWN)   # door frame
    box(-DOOR_W, DOOR_W, DOOR_H, WALL_H, D - T, D, TAN)                                # above the door
    box(-DOOR_W - 0.03, DOOR_W + 0.03, DOOR_H, DOOR_H + 0.05, D - 0.005, D + 0.02, BROWN)
    for z in (-D, D - 0.001):                                                           # gables
        tface([(-W, WALL_H, z), (W, WALL_H, z), (0, ROOF_H, z)], FLAT, TAN, (0, WALL_H, 0))
        tface([(-W, WALL_H, z + 0.06), (W, WALL_H, z + 0.06), (0, ROOF_H, z + 0.06)], FLAT, TAN, (0, WALL_H, -5 if z < 0 else 5))
    ov = 0.12                                                                            # roof planes with overhang
    for s in (1, -1):
        a = (s * (W + ov), WALL_H - ov * 0.78, -D - ov); b = (0, ROOF_H, -D - ov); c = (0, ROOF_H, D + ov); d = (s * (W + ov), WALL_H - ov * 0.78, D + ov)
        hexa([a, d, c, b, (a[0], a[1] + 0.06, a[2]), (d[0], d[1] + 0.06, d[2]), (c[0], c[1] + 0.06, c[2]), (b[0], b[1] + 0.06, b[2])], (FLAT, RED))
    box(-0.03, 0.03, ROOF_H, ROOF_H + 0.08, -D - ov, D + ov, BROWN)                    # ridge
    box(-0.24, 0.24, DOOR_H + 0.07, DOOR_H + 0.15, D, D + 0.02, WHITE)                  # name board
    bx, by, bz = BOWL                                                                    # water bowl by the door
    lathe([(0.0, 0.0), (0.13, 0.0), (0.15, 0.02), (0.16, 0.075), (0.13, 0.075), (0.12, 0.03), (0.0, 0.03)], 16, ORANGE, cx=bx, cz=bz)
    lathe([(0.125, 0.0), (0.125, 0.055)], 16, CYAN, cx=bx, cz=bz, cap_bottom=False)            # the water

HOUSE_COLLIDERS = [(x, y, z) for y in (0.3, 0.8) for x, z in
                   ((-0.65, -0.55), (0.0, -0.55), (0.65, -0.55), (-0.65, 0.0), (0.65, 0.0), (-0.6, 0.55), (0.6, 0.55))] \
                  + [(0.0, 1.25, -0.3), (0.0, 1.25, 0.3)]

if __name__ == '__main__':
    reset()
    hound_body(); save('HnBody')
    hound_head(); save('HnHead')
    hound_leg(); save('HnLeg')
    hound_tail(); save('HnTail')
    house(); save('CpHouse', colliders=HOUSE_COLLIDERS)
