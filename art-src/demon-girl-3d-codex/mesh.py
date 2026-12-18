"""Sheet-space mesh tools. +X is the character's left, +Y points behind her.
The third coordinate runs down the drawing. Blender gets metres and +Z up.
"""

from math import sin, cos, pi
from functools import lru_cache
import bpy
from mathutils import Vector

SCALE = 0.00175
TAU = 2 * pi
parts = {}
SKIN, ROSE = "ffe6d8", "df9f92"
SILVER, SHADE = "c5c5cf", "89899b"
WINE, VELVET = "702335", "471520"
GOLD, CREAM, HORN = "dfb460", "fff1d9", "502c3c"


def world(pt):
    x, y, z = pt
    return Vector((x, y, 1020 - z)) * SCALE


def clamp(t):
    return max(0.0, min(1.0, t))


def mix(a, b, t):
    return a * (1 - t) + b * t


@lru_cache(None)
def rgb(h):
    return tuple(int(h[i : i + 2], 16) / 255 for i in (0, 2, 4))


def color(c):
    return rgb(c) if isinstance(c, str) else c


def blend(a, b, t):
    return tuple(mix(x, y, t) for x, y in zip(color(a), color(b)))


def sample(rows, t):
    """Interpolate a cross-section table indexed by its first column."""
    for a, b in zip(rows, rows[1:]):
        if t <= b[0]:
            f = clamp((t - a[0]) / (b[0] - a[0]))
            return [mix(x, y, f) for x, y in zip(a[1:], b[1:])]
    return rows[-1][1:]


def spline(rows, steps=2):
    out = []
    for i, (a, b) in enumerate(zip(rows, rows[1:])):
        prev, nxt = rows[max(0, i - 1)], rows[min(i + 2, len(rows) - 1)]
        for j in range(steps):
            t = j / steps
            out.append(
                [
                    mix(x, y, t * t * (3 - 2 * t))
                    + 0.5 * t * (1 - t) * ((1 - t) * (y - u) - t * (v - x))
                    for u, x, y, v in zip(prev, a, b, nxt)
                ]
            )
    return out + [rows[-1]]


def part(name, region="head"):
    if name not in parts:
        parts[name] = Part(name, region)
    return parts[name]


class Part:
    def __init__(self, name, region):
        self.name, self.region = name, region
        self.verts, self.faces, self.colors, self.widths = [], [], [], []
        self.blink = []

    def add(self, pts, faces, paint, width=0, blink=None):
        start = len(self.verts)
        self.verts.extend(map(world, pts))
        self.widths.extend(width if isinstance(width, list) else [width] * len(pts))
        if blink is not None:
            self.blink.extend(map(world, blink))
        if width:
            # Keep closed sections outward even after reflection in the sheet.
            volume = 0.0
            for f in faces:
                a, b, c = (self.verts[start + i] for i in f[:3])
                volume += a.dot(b.cross(c))
                if len(f) == 4:
                    volume += a.dot(c.cross(self.verts[start + f[-1]]))
            reverse = volume < 0
        else:
            reverse = False
        for i, f in enumerate(faces):
            flip = reverse
            if not width:
                a, b, c = (self.verts[start + j] for j in f[:3])
                normal = (b - a).cross(c - a)
                flip = normal.y > 0 if self.region != "fall" else normal.y < 0
                if "Mantle" in self.name:
                    flip = normal.x * a.x + normal.y * (a.y - 0.09) < 0
                if "Hour pleats" in self.name:
                    flip = normal.x * a.x + normal.y * a.y < 0
                if "Mary Janes" in self.name:
                    flip = normal.z < 0
                if "Ears" in self.name:
                    # Keep the winding continuous around the turn of the ear stroke.
                    flip = a.x > 0
            if flip:
                f = f[::-1]
            self.faces.append(tuple(start + k for k in f))
            col = paint(i) if callable(paint) else paint
            self.colors.extend(
                [color(col)] * len(f) if not isinstance(col, list) else [color(col[k]) for k in f]
            )

    def loft(self, rows, paint, width=0.8, closed=True):
        """Connect successive section loops, using triangle fans for the ends."""
        n = len(rows[0])
        pts = [v for row in rows for v in row]
        faces = []
        for i in range(len(rows) - 1):
            for j in range(n):
                a = i * n + j
                b = i * n + (j + 1) % n
                faces.append((a, b, b + n, a + n))
        if closed:
            for i in (0, len(rows) - 1):
                p = len(pts)
                pts.append(tuple(sum(v[k] for v in rows[i]) / n for k in range(3)))
                for j in range(n):
                    f = (i * n + j, i * n + (j + 1) % n, p)
                    faces.append(f[::-1] if i == 0 else f)
        if callable(paint):
            fn = paint
            paint = lambda k: fn(k // n, k % n)
        if isinstance(width, list):
            width = [w for w in width for _ in range(n)] + [width[0], width[-1]]
        self.add(pts, faces, paint, width)

    def strip(self, pairs, paint, blink=None):
        f = [(i, i + 1, i + 3, i + 2) for i in range(0, len(pairs) * 2 - 2, 2)]
        self.add(
            sum((list(r) for r in pairs), []),
            f,
            paint,
            blink=sum((list(r) for r in blink), []) if blink else None,
        )

    def finish(self, rig, weights, materials, collection):
        def obj(name, verts, faces, mat):
            m = bpy.data.meshes.new(name)
            m.from_pydata(verts, [], faces)
            m.update()
            assert not m.validate(), name
            ob = bpy.data.objects.new(name, m)
            collection.objects.link(ob)
            ob.parent = rig
            ob.data.materials.append(mat)
            return ob

        def skin(ob, indices):
            groups = {}
            for i, k in enumerate(indices):
                p = self.verts[k] / SCALE
                influences = weights(self.region, p.x, p.y, 1020 - p.z)
                for bone, w in influences.items():
                    if bone not in groups:
                        groups[bone] = ob.vertex_groups.new(name=bone)
                    groups[bone].add([i], w, "REPLACE")
            ob.modifiers.new("Skin", "ARMATURE").object = rig

        ob = obj(self.name, self.verts, self.faces, materials[0])
        attr = ob.data.color_attributes.new(name="Cel", type="BYTE_COLOR", domain="CORNER")
        attr.data.foreach_set("color_srgb", [v for c in self.colors for v in (*c, 1.0)])
        skin(ob, range(len(self.verts)))
        if self.blink:
            assert len(self.blink) == len(self.verts)
            ob.shape_key_add(name="Basis")
            key = ob.shape_key_add(name="Blink")
            for pt, pos in zip(key.data, self.blink):
                pt.co = pos
            for frame, value in [(1, 0), (13, 0), (16, 1), (17, 1), (21, 0), (145, 0)]:
                key.value = value
                key.keyframe_insert(data_path="value", frame=frame)
        # Expand along the shared vertex normals before splitting corners by colour.
        # Only the closed volumes produce ink. Linework, iris and glints stay single.
        ids = [i for i, w in enumerate(self.widths) if w]
        if ids:
            remap = {idx: i for i, idx in enumerate(ids)}
            hull = [self.verts[i] + ob.data.vertices[i].normal * (SCALE * self.widths[i]) for i in ids]
            faces = [tuple(remap[k] for k in reversed(f)) for f in self.faces if f[0] in remap]
            ink = obj("Ink · " + self.name, hull, faces, materials[1])
            skin(ink, ids)
        print(self.name, len(ob.data.loop_triangles), "base tris")


def ellipse(x, y, z, w, d, n=12, tilt=0):
    return [
        (x + w * sin(TAU * j / n), y - d * cos(TAU * j / n), z + tilt * sin(TAU * j / n))
        for j in range(n)
    ]


def cel(light, shadow, n, cut=0.0, offset=0.68):
    def paint(i, j):
        v = cos(TAU * (j + 0.5) / n + offset)
        return shadow if v < cut else blend(light, shadow, 0.13 * (1 - v))

    return paint


def tube(ob, path, paint, width=0.5, n=8, axis=(1, 0, 0)):
    """Elliptical sections normal to a 3D spline. Rows are x, depth, down, width, depth radius."""
    rows = []
    for i, p in enumerate(path):
        v = Vector(p[:3])
        t = (Vector(path[min(i + 1, len(path) - 1)][:3]) - Vector(path[max(0, i - 1)][:3])).normalized()
        across = t.cross(Vector(axis)).normalized()
        right = across.cross(t)
        rows.append(
            [
                tuple(v + p[3] * sin(TAU * j / n) * right - p[4] * cos(TAU * j / n) * across)
                for j in range(n)
            ]
        )
    ob.loft(rows, paint, width)
