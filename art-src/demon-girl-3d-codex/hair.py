"""Sculpted locks, clock hands and key. All highlights follow the strand surfaces."""

from math import cos, sin
from mathutils import Vector
from mesh import GOLD, HORN, SHADE, SILVER, TAU, blend, cel, clamp, ellipse, mix, part, spline, tube


def crown():
    cap = part("05 · Crown")
    n = 22
    rings = []
    for i in range(10):
        row = []
        for j in range(n):
            a = TAU * j / n
            b = 0.07 + (1.46 - 0.59 * cos(a) + 0.18 * (1 - cos(a))) * i / 9
            row.append((60 * sin(a) * sin(b), 4 - 65 * cos(a) * sin(b), 134 - 74 * cos(b)))
        rings.append(row)
    # Pull the underside inside the skull.
    rings.append([(x * 0.78, y * 0.72, z - 12) for x, y, z in rings[-1]])
    cap.loft(rings, lambda i, j: SHADE if i >= 9 or (i >= 8 and 5 <= j <= 15) else SILVER, 0.68)


def lock(ob, path, s=1, axis=(1, 0, 0), shine=None, shadow=False, steps=2, n=8, width=0.73):
    points = spline(path, steps)
    rows = []
    for i, p in enumerate(points):
        v = Vector(p[:3])
        t = (
            Vector(points[min(i + 1, len(points) - 1)][:3]) - Vector(points[max(0, i - 1)][:3])
        ).normalized()
        front = t.cross(Vector(axis)).normalized()
        right = front.cross(t)
        row = []
        for j in range(n):
            a = TAU * j / n
            pt = v + max(0.27, p[3]) * sin(a) * right - max(0.23, p[4]) * cos(a) * front
            row.append((s * pt.x, pt.y, pt.z))
        rows.append(row)

    def hair_color(i, j):
        k = min(len(points) - 1, i)
        h = points[k][2]
        b = cos(TAU * (j + 0.5) / n + 0.43 * s)
        if shadow:
            return "a09faf" if b > 0.15 else "807e91"
        if ob.region == "fall" and axis[0] < 0 and b < 0.28:
            return "8c8da0" if b < -0.3 else "a4a3b4"
        if b < -0.72:
            return "9090a2"
        if b < 0.02:
            return "aaa9ba"
        return blend("d4d4dd", "bcbbca", clamp((h - 90) / 120) * 0.7 + (1 - b) * 0.3)

    ob.loft(rows, hair_color, [width * min(1, max(0.19, p[3] * 0.36)) for p in points])
    if shine:
        # Graphic broken reflection painted on the lit face of the lock.
        middle, span = shine

        def surface(f, u):
            q = min(len(rows) - 1.001, max(0.0, f * steps))
            i = int(q)
            j = int(u // 1)
            a, b = j % n, (j + 1) % n

            def edge(k):
                return mix(Vector(rows[k][a]), Vector(rows[k][b]), u - j)

            v = mix(edge(i), edge(i + 1), q - i)
            centre = mix(Vector(points[i][:3]), Vector(points[i + 1][:3]), q - i)
            centre.x *= s
            return v + (v - centre).normalized() * 0.88

        shape = [
            (-1, 0.02, 0.03),
            (-0.37, -0.17, 0.29),
            (-0.15, -0.35, 0.32),
            (0.02, -0.43, 0.16),
            (0.17, -0.42, 0.1),
            (0.47, -0.33, -0.07),
            (1, -0.56, -0.55),
        ]
        ob.strip(
            [(surface(middle + span * f, l), surface(middle + span * f, r)) for f, l, r in shape],
            "faf9fd",
        )
        ob.strip(
            [
                (surface(middle + span * f, l), surface(middle + span * f, r))
                for f, l, r in [(-0.63, 0.65, 0.66), (-0.18, 0.23, 0.52), (0.26, 0.14, 0.15)]
            ],
            "faf9fd",
        )


def fringe():
    ob = part("06 · Fringe")
    lock(
        ob,
        [
            (1, -33, 70, 4, 3),
            (-6, -48, 82, 12, 6),
            (-10, -57, 100, 11, 6),
            (-9, -59, 122, 10, 5),
            (-4, -58, 140, 7, 4),
            (3, -55, 149, 3.6, 2.4),
            (10, -51, 154, 0.35, 0.3),
        ],
        shine=(2.2, 0.63),
    )
    lock(
        ob,
        [
            (2, -38, 75, 5, 4),
            (4, -53, 94, 6, 4),
            (1, -56, 117, 3, 3),
            (2, -55, 135, 2, 2),
            (7, -53, 147, 0.28, 0.25),
        ],
        width=0.39,
        n=6,
    )
    for s in (-1, 1):
        # Front sweep is parted off centre, leaving a triangle of forehead.
        path = [
            (6, -32, 70, 4, 3),
            (16, -46, 79, 11, 6),
            (25, -53, 95, 14, 7),
            (34, -52, 115, 12, 7),
            (43, -42, 133, 10, 6),
            (51, -27, 141, 7, 4),
            (59, -5, 144, 0.45, 0.4),
        ]
        if s < 0:
            path = [
                (1, -33, 70, 4, 3),
                (17, -45, 80, 12, 5),
                (30, -50, 99, 13, 7),
                (38, -44, 119, 11, 6),
                (45, -33, 137, 9, 6),
                (41, -29, 156, 5, 4),
                (32, -32, 170, 0.4, 0.35),
            ]
        lock(ob, path, s, (1, 0.58, 0), shine=(1.98, 0.61))
        lock(
            ob,
            [
                (4, -24, 67, 4, 2),
                (25, -35, 75, 12, 6),
                (42, -39, 92, 13, 6),
                (49, -34, 113, 11, 6),
                (53, -21, 132, 9, 5),
                (54, 2, 137, 6, 4),
                (57, 20, 144, 0.3, 0.2),
            ],
            s,
            (0.82, 0.65, 0),
            shine=(2.1, 0.5),
        )
        lock(
            ob,
            [
                (28, -23, 79, 5, 4),
                (51, -21, 104, 10, 8),
                (55, -16, 125, 7, 6),
                (61, 8, 136, 5.5, 4),
                (69, 28, 154, 2.8, 2.5),
                (71, 39, 177, 0.4, 0.3),
            ],
            s,
            (0.8, 0.55, 0),
            width=0.48,
            n=6,
        )
        lock(
            ob,
            [
                (42, -35, 123, 4, 3),
                (48, -34, 140, 6, 5),
                (49, -29, 158, 5.5, 3),
                (46, -29, 174, 3.7, 2.8),
                (39, -31, 181, 0.32, 0.22),
            ],
            s,
            (0.85, 0.55, 0),
            width=0.38,
            n=6,
        )
        lock(
            ob,
            [
                (38, -37, 106, 5, 3),
                (47, -29, 125, 7, 5),
                (54, -18, 148, 6, 4),
                (55, -14, 164, 4.5, 3),
                (47, -16, 181, 0.33, 0.3),
            ],
            s,
            (0.88, 0.5, 0),
            n=6,
            width=0.45,
        )
        # The long locks in front curl back into the bodice.
        tail = part("07 · Ringlet" + (".L" if s == 1 else ".R"), "front")
        lock(
            tail,
            [
                (45, -19, 131, 8, 6),
                (43, -19, 159, 8.8, 7),
                (40, -26, 191, 7.6, 6),
                (39, -35, 225, 6.6, 6),
                (43, -52, 251, 6, 5),
                (50, -65, 277, 7, 6),
                (51, -72, 299, 8, 6),
                (39, -69, 326, 6, 5),
                (36, -69, 339, 5, 4),
                (46, -59, 358, 4.6, 3.9),
                (44, -58, 372, 3.7, 3),
                (35, -57, 376, 2, 1.6),
                (29, -55, 371, 0.3, 0.25),
            ],
            s,
            shine=(6.25, 0.61),
        )


def waves():
    ob = part("08 · Mantle", "fall")
    # A continuous inner mass keeps the far shoulder and skull covered in profile.
    table = [
        (117, 12, 45, 46),
        (146, 17, 51, 47),
        (185, 22, 57, 46),
        (213, 38, 68, 34),
        (253, 52, 92, 30),
        (303, 64, 107, 35),
        (360, 75, 112, 36),
        (409, 79, 96, 26),
        (439, 91, 67, 12),
        (450, 95, 36, 5),
    ]
    ob.loft(
        [ellipse(0, y, z, w, d, 14) for z, y, w, d in table],
        lambda i, j: "868598" if j < 4 or j > 13 else "b6b5c3",
        0.68,
    )
    for s in (-1, 1):
        lock(
            ob,
            [
                (50, 17, 112, 6, 7),
                (54, 34, 158, 10, 14),
                (60, 32, 194, 10, 14),
                (78, 20, 222, 11, 12),
                (103, 12, 248, 8, 10),
                (115, 15, 276, 5, 6),
                (110, 19, 296, 2, 3),
                (101, 27, 307, 0.4, 0.35),
            ],
            s,
            (0.85, 0.53, 0),
            shine=(4, 0.72),
        )
        lock(
            ob,
            [
                (42, 25, 142, 9, 10),
                (44, 25, 184, 13, 16),
                (48, 16, 218, 12, 15),
                (83, 25, 259, 23, 16),
                (108, 41, 300, 18, 16),
                (125, 56, 341, 12, 14),
                (118, 50, 381, 10, 9),
                (98, 41, 410, 13, 10),
                (93, 41, 436, 13, 12),
                (88, 47, 458, 7, 7),
                (95, 56, 469, 3.5, 4),
                (106, 60, 465, 0.33, 0.24),
            ],
            s,
            (0.8, 0.58, 0),
            shadow=True,
            n=6,
            steps=1,
        )
        lock(
            ob,
            [
                (36, 27, 93, 7, 6),
                (49, 37, 129, 14, 13),
                (56, 43, 184, 16, 17),
                (72, 49, 232, 21, 19),
                (94, 63, 275, 20, 22),
                (116, 89, 308, 19, 20),
                (131, 119, 343, 13, 16),
                (131, 121, 377, 10, 12),
                (119, 107, 403, 3, 5),
                (111, 104, 410, 0.45, 0.3),
            ],
            s,
            (0.78, 0.65, 0),
            shine=(3.3, 0.72),
            n=7,
        )
        # A fine detached edge to the wave over the shoulder.
        lock(
            ob,
            [
                (51, 27, 121, 3, 3),
                (60, 37, 156, 4, 5),
                (65, 40, 193, 4, 4),
                (78, 42, 220, 3, 4),
                (106, 53, 248, 3, 4),
                (118, 68, 272, 2.7, 3),
                (114, 78, 290, 1.7, 2),
                (106, 82, 298, 0.28, 0.3),
            ],
            s,
            (0.75, 0.55, 0),
            n=6,
            width=0.5,
        )
        # Rear-facing surfaces use a reversed axis for the ink and shine.
        lock(
            ob,
            [
                (23, 31, 84, 6, 6),
                (40, 45, 121, 17, 12),
                (43, 60, 181, 21, 16),
                (57, 75, 229, 20, 16),
                (74, 98, 274, 18, 17),
                (80, 126, 311, 17, 17),
                (75, 135, 341, 17, 16),
                (58, 123, 382, 13, 13),
                (59, 115, 412, 8, 10),
                (72, 123, 430, 6, 7),
                (85, 143, 431, 4, 4),
                (94, 153, 419, 0.3, 0.3),
            ],
            s,
            (-1, 0.15, 0),
            shine=(4.5, 1.1),
            n=7,
        )
        lock(
            ob,
            [
                (36, 41, 115, 10, 10),
                (53, 54, 171, 16, 16),
                (70, 69, 231, 22, 16),
                (99, 91, 279, 21, 17),
                (119, 108, 316, 15, 14),
                (117, 122, 359, 15, 17),
                (109, 126, 398, 13, 13),
                (117, 133, 426, 11, 10),
                (135, 142, 435, 7, 8),
                (147, 151, 429, 4, 5),
                (148, 155, 417, 0.4, 0.35),
            ],
            s,
            (-0.92, 0.45, 0),
            shine=(4, 0.46),
            n=6,
        )
        lock(
            ob,
            [
                (5, 20, 68, 4, 4),
                (20, 45, 90, 20, 13),
                (26, 64, 137, 27, 15),
                (19, 71, 182, 24, 15),
                (27 + s * 6, 90, 234, 23, 17),
                (35 + s * 9, 109, 284, 23, 19),
                (29 + s * 6, 113, 331, 22, 18),
                (18 - s * 7, 100, 371, 18, 15),
                (25 - s * 3, 90, 413, 17, 14),
                (34, 95, 445, 11, 9),
                (29, 111, 464, 6, 5),
                (17, 119, 469, 0.5, 0.5),
            ],
            s,
            (-1, 0.1, 0),
            shine=(2.0, 0.64),
        )
    lock(
        ob,
        [
            (0, 70, 194, 7, 7),
            (8, 95, 253, 14, 16),
            (-4, 114, 305, 17, 17),
            (-15, 110, 344, 16, 17),
            (-10, 100, 378, 18, 16),
            (7, 96, 414, 16, 18),
            (10, 92, 441, 13, 14),
            (1, 99, 466, 9, 10),
            (-1, 108, 478, 5, 6),
            (-12, 111, 483, 0.4, 0.3),
        ],
        1,
        (-1, 0, 0),
        shine=(5.5, 0.82),
    )


def ornaments():
    horns = part("09 · Hour and minute")
    for s in (-1, 1):
        stalk = [(19 * s, -19, 83, 9.4, 9), (23 * s, -14, 67, 7.6, 8), (28 * s, -8, 57, 6.8, 7)]
        if s > 0:
            stalk += [
                (32, -2, 54, 6, 6.4),
                (47, 21, 49, 4.6, 5),
                (62, 60, 41, 2.7, 2.9),
                (69, 83, 34, 1.5, 1.5),
                (72, 95, 27, 0.22, 0.24),
            ]
        else:
            stalk += [
                (-31, -6, 52, 5.7, 6),
                (-32, -3, 47, 4, 4.6),
                (-31, 1, 42, 2.6, 3),
                (-28, 6, 35, 0.25, 0.24),
            ]

        def horncolor(i, j):
            if j == 9 and i > 0:
                return "88525d"
            return HORN if j in (9, 0, 1, 7) else "341523"

        tube(horns, stalk, horncolor, 0.6, n=10)
        tube(
            horns,
            [(21 * s, -16, 77, 10, 10), (22 * s, -15, 73, 9.9, 9.9)],
            cel(HORN, "411b29", 10),
            0.45,
            n=10,
        )
        horns.strip(
            [
                [(s * (x + d), y, z) for d in (-0.57, 0.57)]
                for x, y, z in [(22, -24.4, 72), (24, -22.6, 67), (26, -19.5, 62)]
            ],
            GOLD,
        )

    key = part("10 · Winding key")
    # Two actual openings in the bow, with a bevel and inset shank.
    u = Vector((0.79, 0.55, -0.28)).normalized()
    w = Vector((-0.58, 0.816, 0)).normalized()
    v = u.cross(w).normalized()
    origin = Vector((40, -57, 102))

    def pos(x, y, z):
        return tuple(origin + x * u + z * v + y * w)

    for sign in (-1, 1):
        sections = []
        for r, y in [(4.1, 1), (4.1, -1.7), (4.6, -2.1), (8, -2.1), (8.65, -1.5), (8.65, 1)]:
            sections.append(
                [pos(sign * 7.9 + r * sin(TAU * j / 18), y, r * cos(TAU * j / 18)) for j in range(18)]
            )
        pts = sum(sections, [])
        fs = [
            (
                i * 18 + j,
                i * 18 + (j + 1) % 18,
                ((i + 1) % 6) * 18 + (j + 1) % 18,
                ((i + 1) % 6) * 18 + j,
            )
            for i in range(6)
            for j in range(18)
        ]
        key.add(
            pts, fs, lambda k: ["86451e", "ffd37b", GOLD, "ffe3a3", "995a2a", "ac743b"][k // 18], 0.43
        )
    for top, bottom, r in [(-4, 4, 4.5), (2, 14.5, 2.1), (3.7, 5.6, 2.5)]:
        key.loft(
            [
                [pos(x, y, z) for x, y in [(-r, -1.7), (r, -1.7), (r, 1), (-r, 1)]]
                for z in (top, bottom)
            ],
            lambda i, j: [GOLD, "995423", "c99147", "ffdb80"][j],
            0.43,
        )


def build():
    crown()
    waves()
    fringe()
    ornaments()
