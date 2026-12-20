#!/usr/bin/env python3
"""Generates app/src/main/assets/room.glb — the Google Filament PBR scene.

Coordinate system = Scene.java coordinates (identity):
  x: left(-)..right(+), y: height 0..3.5, z: back(-)..front(+).
Camera in RoomView orbits: eye=(dist*sin(yaw), elev, dist*cos(yaw)), center=(0,1.05,0).

All geometry is procedural; no external assets. Materials are glTF
metallicRoughness factors rendered by gltfio's embedded ubershader.
Per-part materials let the app animate emissive beams / selection pulse
from REAL scene data (gain, selection, facing) at runtime.

Usage: python3 tools/make_room_glb.py [output-path]
"""
import json, struct, math, sys

OUT = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/room.glb"

SPEAKER_HEX = {
    0: (0xb8, 0xa5, 0xf0), 1: (0x7f, 0xc4, 0xea), 2: (0x72, 0xd8, 0xe8),
    3: (0x4e, 0xc2, 0xdc), 4: (0x8d, 0x9e, 0xf2), 5: (0x80, 0x69, 0xc6),
    6: (0xa4, 0x92, 0xec), 7: (0xc0, 0xae, 0xf6),
}

buf = bytearray()
accessors = []
bufferViews = []
meshes = []
materials = {}
material_order = []

def vecminmax(start, count):
    mn = [1e30] * 3
    mx = [-1e30] * 3
    for i in range(count):
        x, y, z = struct.unpack_from('<3f', buf, start + i * 12)
        for k, v in enumerate((x, y, z)):
            mn[k] = min(mn[k], v)
            mx[k] = max(mx[k], v)
    return mn, mx

class Primitive:
    def __init__(self, mesh, material_name):
        self.mesh = mesh
        self.material = material_name
        self.indices = []
    def tri(self, a, b, c):
        self.indices += [a, b, c]
    def quad(self, a, b, c, d):
        self.tri(a, b, c)
        self.tri(a, c, d)
    def vert(self, pos, nor):
        self.mesh.verts.append(list(pos))
        self.mesh.norms.append(list(nor))
        return len(self.mesh.verts) - 1

class MeshBuilder:
    """One glTF mesh = own vertex list; primitives = (material, index list)."""
    def __init__(self, name):
        self.name = name
        self.verts = []
        self.norms = []
        self.pris = []
    def prim(self, material_name):
        p = Primitive(self, material_name)
        self.pris.append(p)
        return p
    def _add_view(self, data):
        while len(buf) % 4:
            buf.append(0)
        bv = {"buffer": 0, "byteOffset": len(buf), "byteLength": len(data)}
        buf.extend(data)
        bufferViews.append(bv)
        return len(bufferViews) - 1
    def _acc(self, bv, count, type_, ctype, mn=None, mx=None):
        a = {"bufferView": bv, "byteOffset": 0, "componentType": ctype,
             "count": count, "type": type_}
        if mn is not None:
            a["min"] = mn
            a["max"] = mx
        accessors.append(a)
        return len(accessors) - 1
    def finish(self):
        mesh = {"name": self.name, "primitives": []}
        n = len(self.verts)
        for p in self.pris:
            ib = self._add_view(struct.pack('<%dH' % len(p.indices), *p.indices))
            ia = self._acc(ib, len(p.indices), "SCALAR", 5123)
            vb = self._add_view(struct.pack('<%df' % (n * 3), *[c for v in self.verts for c in v]))
            va = self._acc(vb, n, "VEC3", 5126, *vecminmax(vb, n))
            nb = self._add_view(struct.pack('<%df' % (n * 3), *[c for v in self.norms for c in v]))
            na = self._acc(nb, n, "VEC3", 5126)
            mesh["primitives"].append({
                "attributes": {"POSITION": va, "NORMAL": na},
                "indices": ia,
                "material": material_order.index(p.material)})
        return mesh

def material(name, base, rough=0.5, metal=0.0, emissive=None, blend=False, double=False):
    if name not in materials:
        m = {"name": name, "pbrMetallicRoughness": {
            "baseColorFactor": list(base), "metallicFactor": metal, "roughnessFactor": rough}}
        if emissive:
            m["emissiveFactor"] = list(emissive)
        if blend:
            m["alphaMode"] = "BLEND"
        if double:
            m["doubleSided"] = True
        materials[name] = m
        material_order.append(name)
    return name

def C(hx, a=1.0):
    return ((hx >> 16 & 255) / 255, (hx >> 8 & 255) / 255, (hx & 255) / 255, a)

mat_floor    = material("floor",    C(0x0e1420), rough=.82, metal=.15)
mat_grid     = material("grid",     C(0x16202e), rough=.9,  emissive=(0.030, 0.105, 0.14))
mat_ring_hi  = material("ring_hi",  C(0x101826), rough=.8,  emissive=(0.10, 0.28, 0.34))
mat_ring     = material("ring",     C(0x0d1520), rough=.85, emissive=(0.035, 0.12, 0.16))
mat_wall     = material("wall",     C(0x0a0e16), rough=.95, double=True)
mat_cab      = material("cab",      C(0x171c26), rough=.38, metal=.85)
mat_cab_dark = material("cab_dark", C(0x0c0f16), rough=.5,  metal=.6)
mat_listener = material("listener", C(0x1a1f2c), rough=.68, metal=.2)
mat_nose     = material("nose",     C(0x23283a), rough=.6,  emissive=(0.45, 0.38, 0.75))
mat_orb      = material("orb",      C(0x2a2440), rough=.5,  emissive=(0.35, 0.28, 0.62))
mat_selring  = material("selring",  C(0x101820), rough=.7,  emissive=(0.5, 0.58, 0.72))
mat_drv = {}
for i, rgb in SPEAKER_HEX.items():
    mat_drv[i] = material("drv%d" % i, (rgb[0]/255*.5, rgb[1]/255*.5, rgb[2]/255*.5, 1.0), rough=.32, metal=.7)
mat_beam = {}
for i, rgb in SPEAKER_HEX.items():
    mat_beam[i] = material("beam%d" % i, (rgb[0]/255, rgb[1]/255, rgb[2]/255, 0.16), rough=.3, blend=True, double=True)

# ---- floor ----
m = MeshBuilder("floor")
p = m.prim(mat_floor)
a = p.vert((-4, 0, -4), (0, 1, 0)); b = p.vert((4, 0, -4), (0, 1, 0))
c = p.vert((4, 0, 4), (0, 1, 0)); d = p.vert((-4, 0, 4), (0, 1, 0))
p.quad(a, b, c, d)
meshes.append(m.finish())

# ---- thin axis-aligned box helper (correct outward winding) ----
def thin_box(pr, x0, y0, z0, x1, y1, z1):
    cx, cy, cz = (x0+x1)/2, (y0+y1)/2, (z0+z1)/2
    hx, hy, hz = (x1-x0)/2, (y1-y0)/2, (z1-z0)/2
    v = {}
    for key in ((-1,-1,-1), (1,-1,-1), (1,1,-1), (-1,1,-1), (-1,-1,1), (1,-1,1), (1,1,1), (-1,1,1)):
        v[key] = pr.vert((cx+key[0]*hx, cy+key[1]*hy, cz+key[2]*hz), key)
    s = v
    # +z face (normal +z): CCW when viewed from +z
    pr.quad(s[(-1,-1,1)], s[(1,-1,1)], s[(1,1,1)], s[(-1,1,1)])
    # -z face
    pr.quad(s[(1,-1,-1)], s[(-1,-1,-1)], s[(-1,1,-1)], s[(1,1,-1)])
    # +x face
    pr.quad(s[(1,-1,1)], s[(1,-1,-1)], s[(1,1,-1)], s[(1,1,1)])
    # -x face
    pr.quad(s[(-1,-1,-1)], s[(-1,-1,1)], s[(-1,1,1)], s[(-1,1,-1)])
    # +y face
    pr.quad(s[(-1,1,1)], s[(1,1,1)], s[(1,1,-1)], s[(-1,1,-1)])
    # -y face
    pr.quad(s[(-1,-1,-1)], s[(1,-1,-1)], s[(1,-1,1)], s[(-1,-1,1)])

# ---- grid lines + corner stems ----
m = MeshBuilder("grid")
pg = m.prim(mat_grid)
for k in range(-3, 4):
    thin_box(pg, k-.007, 0.001, -3, k+.007, 0.005, 3)
    thin_box(pg, -3, 0.001, k-.007, 3, 0.005, k+.007)
for x in (-3, 3):
    for z in (-3, 3):
        thin_box(pg, x-.012, 0, z-.012, x+.012, 3.5, z+.012)
meshes.append(m.finish())

# ---- holographic rings ----
m = MeshBuilder("rings")
def annulus(y, r_out, r_in, mat_name):
    pr = m.prim(mat_name)
    O = []; I = []
    N = 64
    for i in range(N + 1):
        a = 2 * math.pi * i / N
        O.append(pr.vert((math.cos(a)*r_out, y, math.sin(a)*r_out), (0, 1, 0)))
        I.append(pr.vert((math.cos(a)*r_in, y, math.sin(a)*r_in), (0, 1, 0)))
    for i in range(N):
        pr.quad(O[i], O[i+1], I[i+1], I[i])
annulus(0.05, 2.80, 2.755, mat_ring_hi)
annulus(1.30, 2.80, 2.775, mat_ring)
annulus(3.20, 2.80, 2.775, mat_ring)
meshes.append(m.finish())

# ---- walls (inward-facing) ----
m = MeshBuilder("walls")
pw = m.prim(mat_wall)
def wall(cx, cz, half_width, nx, nz):
    right = (-nz, 0, nx)
    pts = []
    for du, dv in ((-half_width, 0), (half_width, 0), (half_width, 2.9), (-half_width, 2.9)):
        pts.append(pw.vert((cx + right[0]*du, dv, cz + right[2]*du), (nx, 0, nz)))
    pw.quad(pts[0], pts[1], pts[2], pts[3])
wall(0, 3.9, 3.9, 0, -1)    # front wall, faces -z toward listener
wall(0, -3.9, 3.9, 0, 1)    # rear wall
wall(-3.9, 0, 3.9, 1, 0)    # left wall, faces +x
wall(3.9, 0, 3.9, -1, 0)    # right wall, faces -x
meshes.append(m.finish())

# ---- speaker cabinets ----
def box_prim(pr, cx, cy, cz, hx, hy, hz):
    thin_box(pr, cx-hx, cy-hy, cz-hz, cx+hx, cy+hy, cz+hz)

def cylinder_z(pr, cx, cy, cz, r, h, seg=12):
    base = len(pr.mesh.verts)
    for k in range(seg + 1):
        a = 2 * math.pi * k / seg
        x, y = math.cos(a), math.sin(a)
        pr.vert((cx + x*r, cy + y*r, cz), (x, y, 0))
        pr.vert((cx + x*r, cy + y*r, cz + h), (x, y, 0))
    for k in range(seg):
        s0 = base + k*2
        s1 = base + (k+1)*2
        pr.quad(s0 + 1, s1 + 1, s1, s0)
    c0 = pr.vert((cx, cy, cz + h), (0, 0, 1))
    ring = []
    for k in range(seg + 1):
        a = 2 * math.pi * k / seg
        ring.append(pr.vert((cx + math.cos(a)*r, cy + math.sin(a)*r, cz + h), (0, 0, 1)))
    for k in range(seg):
        pr.tri(c0, ring[k], ring[k + 1])

for i in range(8):
    m = MeshBuilder("cab%d" % i)
    pc = m.prim(mat_cab)
    box_prim(pc, 0, 0, 0, .15, .23, .13)
    pb = m.prim(mat_cab_dark)
    box_prim(pb, 0, 0, .132, .135, .205, .006)
    pd = m.prim(mat_drv[i])
    cylinder_z(pd, 0, .105, .136, .072, .012)
    cylinder_z(pd, 0, -.105, .136, .072, .012)
    cylinder_z(pd, 0, 0, .140, .026, .014)
    meshes.append(m.finish())

# ---- listener capsule ----
m = MeshBuilder("listener")
p = m.prim(mat_listener)
def sphere(pr, cx, cy, cz, r, phi0, phi1, lat=7, lon=12):
    rows = []
    for a in range(lat + 1):
        phi = phi0 + (phi1 - phi0) * a / lat
        row = []
        for b in range(lon + 1):
            th = 2 * math.pi * b / lon
            n = (math.sin(phi)*math.cos(th), math.cos(phi), math.sin(phi)*math.sin(th))
            row.append(pr.vert((cx + n[0]*r, cy + n[1]*r, cz + n[2]*r), n))
        rows.append(row)
    for a in range(lat):
        for b in range(lon):
            pr.quad(rows[a][b], rows[a][b+1], rows[a+1][b+1], rows[a+1][b])
base = len(m.verts)
for k in range(13):
    a = 2 * math.pi * k / 12
    x, z = math.cos(a), math.sin(a)
    p.vert((x*.16, -.09, z*.16), (x, 0, z))
    p.vert((x*.16, .09, z*.16), (x, 0, z))
for k in range(12):
    s0 = base + k*2
    s1 = base + (k+1)*2
    p.quad(s0 + 1, s1 + 1, s1, s0)
sphere(p, 0, .09, 0, .16, 0, math.pi / 2)
sphere(p, 0, -.09, 0, .16, math.pi / 2, math.pi)
meshes.append(m.finish())

# ---- nose (heading indicator, points +z before rotation) ----
m = MeshBuilder("nose")
p = m.prim(mat_nose)
apex = p.vert((0, 0, .15), (0, 0, 1))
ring = []
for k in range(13):
    a = 2 * math.pi * k / 12
    ring.append(p.vert((math.cos(a)*.05, math.sin(a)*.05, 0), (math.cos(a), math.sin(a), 0)))
for k in range(12):
    p.tri(ring[k], ring[k + 1], apex)
meshes.append(m.finish())

# ---- Top Center orb ----
m = MeshBuilder("orb")
p = m.prim(mat_orb)
def sphere2(pr, r, lat=7, lon=12):
    rows = []
    for a in range(lat + 1):
        phi = math.pi * a / lat
        row = []
        for b in range(lon + 1):
            th = 2 * math.pi * b / lon
            n = (math.sin(phi)*math.cos(th), math.cos(phi), math.sin(phi)*math.sin(th))
            row.append(pr.vert((n[0]*r, n[1]*r, n[2]*r), n))
        rows.append(row)
    for a in range(lat):
        for b in range(lon):
            pr.quad(rows[a][b], rows[a][b+1], rows[a+1][b+1], rows[a+1][b])
sphere2(p, .09)
meshes.append(m.finish())

# ---- selection ring ----
m = MeshBuilder("selring")
p = m.prim(mat_selring)
O = []; I = []
N = 48
for i in range(N + 1):
    a = 2 * math.pi * i / N
    O.append(p.vert((math.cos(a)*.42, 0, math.sin(a)*.42), (0, 1, 0)))
    I.append(p.vert((math.cos(a)*.375, 0, math.sin(a)*.375), (0, 1, 0)))
for i in range(N):
    p.quad(O[i], O[i+1], I[i+1], I[i])
meshes.append(m.finish())

# ---- beams (unit cylinder y 0..1; scale/orient at runtime) ----
for i in range(8):
    m = MeshBuilder("beam%d" % i)
    p = m.prim(mat_beam[i])
    base = len(m.verts)
    for k in range(11):
        a = 2 * math.pi * k / 10
        x, z = math.cos(a), math.sin(a)
        p.vert((x*.048, 0, z*.048), (x, 0, z))
        p.vert((x*.048, 1, z*.048), (x*.6, .35, z*.6))
    for k in range(10):
        s0 = base + k*2
        s1 = base + (k+1)*2
        p.quad(s0, s1, s1 + 1, s0 + 1)
    meshes.append(m.finish())

# ---- assemble GLB ----
mesh_index = {mm["name"]: k for k, mm in enumerate(meshes)}
nodes = []
def node(name, mesh_key, translation=None, scale=None):
    n = {"name": name, "mesh": mesh_index[mesh_key]}
    if translation:
        n["translation"] = list(translation)
    if scale:
        n["scale"] = list(scale)
    nodes.append(n)

node("floor", "floor")
node("grid", "grid")
node("rings", "rings")
node("walls", "walls")
for i in range(8):
    node("cab%d" % i, "cab%d" % i)
node("listener", "listener")
node("nose", "nose", translation=(0, .28, .12))
node("orb9", "orb", translation=(0, 3.0, .5))
node("selring", "selring")
for i in range(8):
    node("beam%d" % i, "beam%d" % i)

gltf = {
    "asset": {"version": "2.0", "generator": "RoomStage room.glb generator (procedural)"},
    "scene": 0,
    "scenes": [{"nodes": list(range(len(nodes)))}],
    "nodes": nodes,
    "meshes": meshes,
    "materials": [materials[n] for n in material_order],
    "accessors": accessors,
    "bufferViews": bufferViews,
    "buffers": [{"byteLength": len(buf)}],
}

js = json.dumps(gltf, separators=(',', ':')).encode('utf-8')
while len(js) % 4:
    js += b' '
while len(buf) % 4:
    buf.append(0)

total = 12 + 8 + len(js) + 8 + len(buf)
with open(OUT, 'wb') as f:
    f.write(struct.pack('<4sII', b'glTF', 2, total))
    f.write(struct.pack('<I4s', len(js), b'JSON'))
    f.write(js)
    f.write(struct.pack('<I4s', len(buf), b'BIN'))
    f.write(buf)
print("written %s: json=%d bin=%d meshes=%d materials=%d nodes=%d"
      % (OUT, len(js), len(buf), len(meshes), len(material_order), len(nodes)))
