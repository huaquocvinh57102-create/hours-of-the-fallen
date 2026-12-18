"""Tailored sections drawn against turnaround-freed.png, in sheet pixels."""

from math import cos, sin, pi
from mathutils import Vector
from mesh import CREAM, GOLD, SKIN, TAU, VELVET, WINE, cel, clamp, ellipse, mix, part, tube


def bodice():
    torso = part("11 · Bodice", "body")
    n = 24
    # Shoulder, décolletage and neckline share vertices. The corner at index 3
    # turns the ribbon up onto the shoulder, keeping the front square.
    rows = [
        ellipse(0, y, z, w, d, n)
        for z, y, w, d in [(163, 1, 18, 20), (193, 1, 17.5, 18), (212, 0, 16, 19), (221, 0, 21, 21)]
    ]
    rows[2] = [(x, y, z - 10 * abs(sin(TAU * i / n))) for i, (x, y, z) in enumerate(rows[2])]
    for step in [0, 1, 2, 3, 4]:
        row = []
        for j in range(n):
            k = min(j, n - j)
            s = 1 if j <= n / 2 else -1
            if step == 0:
                x, y, z = [
                    (0, -28, 236),
                    (13, -26, 234),
                    (27, -23, 231),
                    (36, -19, 229),
                    (38, -14, 228),
                    (39, -9, 228),
                    (39, -1, 227),
                    (39, 8, 228),
                    (37, 14, 229),
                    (35, 18, 231),
                    (27, 21, 233),
                    (14, 23, 234),
                    (0, 25, 235),
                ][k]
            else:
                h = [0, 0, 2.4, 7, 8.4][step]
                x, y, z = [
                    (0, -53 - h * 0.61, 272 + h),
                    (14, -52 - h * 0.61, 270 + h),
                    (27, -48 - h * 0.6, 269 + h),
                    (40 + h * 0.64, -40, 269 + h),
                    (41 + h * 0.81, -34, 253 + h * 0.31),
                    (42 + h, -22, 236),
                    (43 + h, -3, 227),
                    (43 + h, 14, 231),
                    (43 + h * 0.93, 25, 242),
                    (41 + h * 0.72, 34, 256 + h),
                    (28, 40 + h * 0.36, 257 + h),
                    (14, 43 + h * 0.36, 258 + h),
                    (0, 44 + h * 0.36, 258 + h),
                ][k]
            row.append((s * x, y, z))
        rows.append(row)
    for z, y, w, d, relief in [
        (288, -9, 58, 54, 6),
        (304, -10, 58, 57, 10),
        (316, -9, 55, 56, 10),
        (335, -5, 51, 51, 3),
        (353, -4, 48, 49, 0),
        (373, -4, 46, 48, 0),
        (381, -3, 41, 44, 0),
    ]:
        row = []
        for j, (x, depth, h) in enumerate(ellipse(0, y, z, w, d, n)):
            k = min(j, n - j)
            if k < 5:
                depth -= relief * [0, 0.69, 1, 0.78, 0.44][k]
                if z in (316, 335):
                    h += [-4, 1, 2, 0, -3][k]
            if k == 4 and z == 304:
                h += 8
            row.append((x, depth, h))
        rows.append(row)

    def fabric(i, j):
        if i < 5:
            if i == 0 or i == 1:
                return "d39a90"
            return SKIN
        if i in (5, 7, 15):
            return "4c1324"
        if i == 6:
            return CREAM
        if i == 11 or (i == 10 and 5 <= j <= 7):
            return VELVET
        return cel(WINE, "5c1c2e", n, offset=0.25)(i, j)

    torso.loft(rows, fabric, 0.79)
    for s in (-1, 1):
        torso.strip(
            [
                [(s * x, y, z), (s * x, y, z + t)]
                for x, y, z, t in [
                    (5, -31, 241, 0.15),
                    (9, -30, 236, 1.35),
                    (17, -28, 235, 0.95),
                    (28, -24, 234, 0.12),
                ]
            ],
            "9e635d",
        )
    torso.loft(
        [
            ellipse(0, -4, z, w, d, 20)
            for z, w, d in [(376, 42, 47), (378, 44, 49), (396, 45, 50), (399, 45, 50)]
        ],
        lambda i, j: cel("6d2032", "53182a", 20)(i, j) if i == 1 else VELVET,
        0.85,
    )


def skirt():
    skirt = part("12 · Hour pleats", "body")
    # Each box pleat has a narrow inset between two raised ridges.
    angles = []
    for i in range(8):
        for a, depth in [(0, 0), (0.30, 0), (0.45, 0), (0.5, -0.085), (0.55, -0.012), (0.7, 0)]:
            angles.append(((i + a) * TAU / 8, depth))
    table = [
        (392, 41, 45),
        (415, 56, 55),
        (451, 74, 65),
        (502, 89, 77),
        (747, 144, 128),
        (750.6, 145, 129),
        (770, 149.5, 132),
        (773.6, 150.3, 133),
        (784, 152, 135),
    ]

    def ring(z, w, d):
        t = (z - 392) / 392

        def pleat(j, a, v):
            # Taper the inner ridge where the cloth relaxes below the belt.
            opening = 0.2 + 0.8 * clamp(abs(z - 489) / 135)
            if j % 6 in (2, 4):
                a += (1 if j % 6 == 2 else -1) * 0.03 * (1 - opening)
            r = 1 + v * (opening if j % 6 == 3 else 1)
            return (
                w * sin(a) * r,
                -5 - d * cos(a) * r,
                z + t * t * (2 * cos(a) + 2 * cos(8 * a) + 40 * v - 6 * sin(a) ** 2),
            )

        return [pleat(j, a, v) for j, (a, v) in enumerate(angles)]

    def fabric(i, j):
        if i in (4, 6):
            return "ad713b" if j % 6 in (2, 3) else "efc16b"
        if i > 7:
            return "391321"
        if i == 2 and j % 6 in (2, 3):
            return "651e2f"
        if j % 6 in (2, 3):
            return "461521" if j % 6 == 2 else "581724"
        return cel(WINE, "641d2f", 48, cut=-0.35, offset=0.25)(i, j)

    skirt.loft([ring(*v) for v in table], fabric, 1.05)
    # Work on the facets themselves to avoid the marks floating over valleys.
    rows = [ring(*r) for r in table[5:7]]
    for j in range(0, len(angles), 6):
        for k, t in [(j, 0.035), (j + 1, 0.09), (j + 4, 0.91)]:
            a = angles[k][0]

            def mark(f, u):
                pt = mix(*[mix(Vector(r[k]), Vector(r[(k + 1) % 48]), u) for r in rows], f)
                return tuple(pt + Vector((sin(a), -cos(a), 0)) * 0.42)

            half = 0.044 if k == j else 0.09
            skirt.strip([(mark(f, t - half), mark(f, t + half)) for f in (0.22, 0.78)], "f6ce78")


def sleeve(s):
    ob = part("13 · Puff sleeves", "arm")
    sections = [
        (58, -1, 232, 8, 13, 0),
        (64, -2, 236, 14, 20, 2),
        (68, -3, 248, 17, 24, 2),
        (72, -3, 267, 19, 27, 0),
        (76, -2, 287, 23, 32, -3),
        (79, -1, 303, 28, 36, -5),
        (80, 0, 314, 26, 34, -6),
        (79, 1, 324, 21, 27, -5),
        (78, 1, 331, 17, 20, -4),
    ]

    def fabric(i, j):
        k = j if s > 0 else 13 - j
        if i == 7 or (i >= 6 and k in (0, 3, 6, 9, 11, 12)) or (i > 2 and k in (10, 11)):
            return "4b1624"
        return cel(WINE, "602031", 14, 0.02, 0.47)(i, j)

    # Gather towards each cuff, with an uneven line where the folds turn.
    rings = [ellipse(x * s, y, z, w, d, 14, s * tilt) for x, y, z, w, d, tilt in sections]
    for i in (6, 7):
        rings[i] = [(x, y, z + 3.5 * cos(j * TAU * 5 / 14)) for j, (x, y, z) in enumerate(rings[i])]
    ob.loft(rings, fabric, 0.96)
    ob.loft(
        [
            ellipse(x * s, 1, z, 19, 22, 12, -4.7 * s)
            for x, z in [(78, 329), (78.6, 331), (79.8, 336.3), (80.6, 340)]
        ],
        lambda i, j: CREAM if i == 1 else "491623",
        0.76,
    )


def build():
    bodice()
    skirt()
    for s in (1, -1):
        sleeve(s)
        arm(s)
        leg(s)
        shoes(s)


def arm(s):
    ob = part("14 · Arms and hands", "arm")
    # The last four sections turn the wrist into a flattened palm.
    rings = [
        (78, 0, 326, 16, 17, -4),
        (82, 1, 347, 15, 16, -4),
        (91, 2, 379, 14, 14, -4),
        (95, 1, 391, 15, 15, -5),
        (103, 0, 409, 17, 15.6, -6),
        (112, 0, 430, 16, 15, -5),
        (127, 1, 466, 12, 12, -4),
        (140, 3, 498, 9, 10, -2),
        (143, 4, 509, 10, 12, -1),
        (149, 5, 527, 13, 15, 1),
        (154, 5, 535, 12, 15, 0),
        (155, 5, 541, 10.2, 13.3, -1),
    ]

    def color(i, j):
        if i == 0:
            return "db998b"
        return "efbcac" if j in (4, 5, 6) else SKIN

    ob.loft([ellipse(x * s, y, z, w, d, 10, s * tilt) for x, y, z, w, d, tilt in rings], color, 1.04)
    # Index through little finger, then thumb. Staggered arcs in the palm plane.
    for i, (x, y, z, l, r, dx) in enumerate(
        [
            (148, -5, 532, 43, 4.35, 16),
            (153, 1, 533, 51, 4.25, 16),
            (157.5, 7.2, 531, 49, 4, 13.5),
            (161, 13.6, 531, 39, 3.45, 12),
            (141, -5, 519, 42, 4.95, 10),
        ]
    ):
        path = [
            (
                s * (x + dx * f + (2.5 if i < 4 else -2) * sin(pi * f)),
                y + (i - 1) * 1.2 * f - (3 if i == 4 else 0) * sin(pi * f),
                z + l * f,
                r * q,
                r * q,
            )
            for f, q in [(0, 1.13), (0.44, 0.94), (0.8, 0.78), (0.96, 0.59), (1, 0.29)]
        ]
        tube(ob, path, cel(SKIN, "edb5a4", 6, -0.56), 0.65, 6)


def leg(s):
    ob = part("15 · Legs", "leg")
    rows = [
        (448, 24, 1, 21, 33),
        (524, 27, 0, 25, 39),
        (705, 25, -4, 20, 24),
        (737, 25, 0, 21, 26),
        (779, 25, 3, 23, 28),
        (807, 24, 4, 22, 27),
        (859, 21, 2, 16, 20),
        (900, 19, 0, 12.4, 16),
        (936, 19, 0, 11.7, 15),
        (952, 19, 0, 13, 18),
        (966, 20, -6, 15, 26),
        (984, 21, -17, 16.8, 32),
        (995, 22, -32, 17.4, 31),
        (1006, 22, -44, 15, 25),
    ]

    def skin(i, j):
        if i <= 4:
            return "d99a8d"
        return cel(SKIN, "efbfaf", 10, -0.48, 0.54)(i, j)

    loops = []
    for z, x, y, w, d in rows:
        row = ellipse(s * x, y, z, w, d, 10, -s * 6 if z == 807 else 0)
        loops.append([(a, b, c - (max(0, b + 24) * 0.43 if z >= 984 else 0)) for a, b, c in row])
    ob.loft(loops, skin, 1.08)


def shoes(s):
    shoe = part("16 · Mary Janes", "leg")
    leather, sole = "5a3038", "361b25"
    # Profiles run from the round toe to the back of the counter.
    sections = [
        (-80, 23, 6, 1003, 1014),
        (-76, 23, 14, 999, 1018),
        (-63, 23, 19, 995, 1020),
        (-48, 22, 20, 992, 1020),
        (-33, 21, 19, 992, 1018),
        (-19, 20, 18, 985, 1006),
        (0, 19, 17, 974, 995),
        (16, 19, 16, 961, 991),
        (24, 19, 13, 958, 990),
        (28, 19, 7, 967, 985),
    ]
    rings = []
    for y, x, w, top, base in sections:
        loops = [
            (0, top),
            (w * 0.73, top + 0.7),
            (w, top + 6),
            (w, base - 3),
            (w * 0.92, base),
            (0, base),
            (-w * 0.92, base),
            (-w, base - 3),
            (-w, top + 6),
            (-w * 0.73, top + 0.7),
        ]
        rings.append([((x + k) * s, y, z) for k, z in loops])
    shoe.loft(rings, lambda i, j: sole if 3 <= j <= 6 and i < 9 else leather, 0.85)
    shoe.loft(
        [
            [((19 + x * w) * s, 11 + y * d, h) for x, y in [(-1, -1), (1, -1), (1, 1), (-1, 1)]]
            for h, w, d in [(982, 14, 15), (1016, 12.2, 12.5), (1019, 12.1, 12.4)]
        ],
        lambda i, j: sole if i == 1 or j == 0 else leather,
        0.7,
    )
    shoe.loft(
        [ellipse(s * 19, 0, z, 14.7, 19, 12) for z in (929, 940)], cel(leather, "44212b", 12), 0.74
    )
    # Raised brass buckle on the outside ankle, leather visible through the loop.
    buckle = [(-6, -7), (6, -7), (7, -6), (7, 6), (6, 7), (-6, 7), (-7, 6), (-7, -6)]
    pts = [
        (s * x, y * k, z * k + 934.5)
        for x, k in [(32, 1), (35, 1), (35, 0.7), (32, 0.7)]
        for y, z in buckle
    ]
    faces = [
        (i * 8 + j, i * 8 + (j + 1) % 8, (i + 1) % 4 * 8 + (j + 1) % 8, (i + 1) % 4 * 8 + j)
        for i in range(4)
        for j in range(8)
    ]
    shoe.add(pts, faces, lambda k: GOLD if k // 8 == 1 else "a05c32", 0.44)
    shoe.strip(
        [
            [(s * (x - w), y, z), (s * (x + w), y, z)]
            for x, y, z, w in [(29, -75, 998, 0.2), (31, -70, 996, 2.5), (32, -65, 994.8, 0.2)]
        ],
        "9b6268",
    )
