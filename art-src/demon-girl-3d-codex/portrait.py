"""Face profiles and the linework on the eyelids, using the two head studies."""

from math import cos, exp, pi, sin, sqrt
from mesh import ROSE, SKIN, TAU, part, sample

# height, half width, forehead/cheek, side plane, back of skull, nose/lip relief
profile = [
    (68, 9, -6, 2, 12, 0),
    (74, 28, -30, 2, 33, 0),
    (88, 43, -45, 2, 48, 0),
    (105, 49, -50, 2, 54, 0),
    (120, 50, -51, 2, 55, 0),
    (135, 49, -49, 2, 54, 0),
    (146, 48, -48, 1, 52, 1),
    (153, 47, -48, 0, 49, 2),
    (158, 46, -48, -1, 47, 5),
    (162, 45, -48, -2, 45, 10),
    (164, 44.5, -48, -3, 44, 9),
    (171, 42, -47, -6, 39, 3),
    (175, 40.5, -47, -8, 35, 3.5),
    (179, 38, -46, -10, 29, 2),
    (182, 35.5, -46, -12, 23, 2),
    (186, 31, -45, -15, 15, 1),
    (191, 21.5, -44, -19, 3, 0),
    (196, 11.5, -43, -26, -13, 0),
    (199, 4.3, -42, -33, -26, 0),
    (200, 1.35, -40, -37, -34, 0),
]


def face_y(x, z):
    w, front, side, back, relief = sample(profile, z)
    u = min(1, abs(x) / w)
    return front + (side - front) * (1 - sqrt(max(0, 1 - u**2.48))) - relief * exp(-((x / 4.6) ** 2))


def face(x, z, lift=0):
    return (x, face_y(x, z) - lift, z)


def skull():
    head = part("01 · Portrait")
    # Tighter loops on the centreline carry the nose through to the profile.
    angles = [
        0,
        0.075,
        0.18,
        0.34,
        0.5,
        0.66,
        0.82,
        0.98,
        1.14,
        1.30,
        1.46,
        pi / 2,
        1.84,
        2.15,
        2.48,
        2.8,
        pi,
    ]
    angles = angles + [-a for a in angles[-2:0:-1]]
    rows = []
    for z, w, front, side, back, relief in profile:
        rows.append(
            [
                (
                    w * sin(t),
                    face_y(w * sin(t), z) if abs(t) <= pi / 2 else side - (back - side) * cos(t),
                    z,
                )
                for t in angles
            ]
        )

    def complexion(i, j):
        a = angles[j]
        if abs(a) > 1.23:
            return "e6afa1"
        return SKIN

    head.loft(rows, complexion, 0.86)
    for s in (-1, 1):
        ear = part("02 · Ears")
        outlines = []
        for x, size in [(44, 0.75), (50, 1), (54, 0.83), (53, 0.59), (52, 0.25)]:
            outlines.append(
                [
                    (
                        s * (x + 2.2 * cos(a) + 1.8 * sin(a)),
                        5 + 11 * size * sin(a) + 4 * size * cos(a),
                        156 - 15 * size * cos(a),
                    )
                    for a in [TAU * j / 12 for j in range(12)]
                ]
            )
        ear.loft(outlines, lambda i, j: [SKIN, SKIN, "db9e93", "b3746b", ROSE, ROSE][i], 0.56)

        def ear_pt(u, v):
            return (s * 54.1, 5 + u, 156 + v)

        ear.strip(
            [
                (ear_pt(u, v), ear_pt(u + w, v + 0.3))
                for u, v, w in [
                    (-6, -3, 0.2),
                    (-4, -6, 1),
                    (-1, -5, 1.3),
                    (1, 0, 1.1),
                    (-1, 4, 0.7),
                    (-5, 8, 0.1),
                ]
            ],
            "844143",
        )


# Eye, glints, tapered strokes and blink are all curved meshes following the cheek.
# Image-local horizontal coordinates run outwards, in head-front.png pixels.
def features():
    ink = "421927"
    eye = part("03 · Eyes")
    pen = part("04 · Expression")
    for s in (-1, 1):

        def xy(u, v, lift):
            return face(s * u * 0.279, 200 + (v - 628) * 0.279, lift)

        def shut(u, v, lift):
            t = (u - 88) / 55
            # Collapse the eye into the face, retaining a precise curved lash.
            return xy(u, 461 - 11 * t * t - 6 * t + 0.012 * (v - 433), -0.9)

        def stroke(ob, points, col, lift, mode=None):
            rows = []
            target = []
            for u, v, w in points:
                rows.append([xy(u, v - w * 0.5, lift), xy(u, v + w * 0.5, lift)])
                if mode == "lash":
                    t = (u - 88) / 55
                    h = 461 - 11 * t * t - 6 * t
                    target.append([xy(u, h - w * 0.31, lift), xy(u, h + w * 0.31, lift)])
                if mode == "fade":
                    target.append([shut(u, v - w * 0.5, lift), shut(u, v + w * 0.5, lift)])
            ob.strip(rows, col, target or None)

        def disk(ob, u, v, w, h, col, lift, n=16, morph=False):
            points = [(u, v)] + [(u + w * sin(j * TAU / n), v - h * cos(j * TAU / n)) for j in range(n)]
            ob.add(
                [xy(x, z, lift) for x, z in points],
                [(0, i + 1, (i + 1) % n + 1) for i in range(n)],
                col,
                blink=[shut(x, z, lift) for x, z in points] if morph else None,
            )

        def iris(u, v, w, h, col, lift, n=16):
            disk(eye, u, v, w, h, col, lift, n, True)

        aperture = [
            (40, 428, 430),
            (49, 419, 449),
            (60, 414, 458),
            (74, 411, 462),
            (88, 410, 463),
            (104, 411, 460),
            (118, 413, 453),
            (129, 415, 440),
            (137, 417, 418),
        ]

        def patch(rows, col, lift):
            eye.strip(
                [(xy(u, a, lift), xy(u, b, lift)) for u, a, b in rows],
                col,
                [(shut(u, a, lift), shut(u, b, lift)) for u, a, b in rows],
            )

        patch(aperture, "fffaf3", 0.55)
        patch([(u, a, min(b, a + 12)) for u, a, b in aperture], "baa2a4", 0.76)
        iris(79, 434, 24.8, 30, ink, 1.06, 22)
        iris(79, 434, 21.5, 27.6, "872036", 1.38, 20)
        iris(79, 443, 20, 18, "bf3946", 1.64)
        iris(79, 452, 11, 8.2, "fc8979", 1.87)
        iris(77.5, 434, 7.3, 11.2, ink, 2.12)
        iris(66 if s == 1 else 91, 423, 4.5, 5.8, "fffdf8", 2.45, 12)
        iris(94 if s == 1 else 64, 425, 2.4, 3.1, "ed9c98", 2.25, 8)
        stroke(
            eye,
            [
                (35, 429, 0.3),
                (45, 419, 4),
                (54, 413, 8),
                (66, 409, 10),
                (80, 408, 11),
                (96, 408, 11),
                (116, 410, 12),
                (134, 414, 11),
                (142, 415, 7),
                (154, 412, 0.3),
            ],
            ink,
            2.63,
            "lash",
        )
        stroke(
            eye,
            [
                (109, 457, 0.25),
                (117, 453, 2),
                (124, 446, 8),
                (131, 434, 15),
                (137, 418, 11),
                (139, 415, 0.4),
            ],
            ink,
            1.75,
            "fade",
        )
        for u, v in [(103, 408), (126, 412)]:
            stroke(eye, [(u, v, 1), (u + 6, v - 2, 6), (u + 14, v - 12, 0.2)], ink, 2.72, "fade")
        stroke(
            eye,
            [
                (52, 456, 0.25),
                (64, 461, 1.5),
                (77, 463, 2.6),
                (90, 462, 1.9),
                (107, 458, 1),
                (118, 452, 0.2),
            ],
            ink,
            1.43,
            "fade",
        )
        for u, v in [(86, 463), (99, 461), (109, 457)]:
            stroke(eye, [(u - 1, v - 1, 0.2), (u + 1, v, 2), (u + 5, v + 4, 0.1)], ink, 1.6, "fade")
        stroke(
            eye, [(37, 417, 0.3), (46, 402, 9), (59, 395, 6), (78, 393, 0.1)], "d49c90", 0.94, "fade"
        )
        stroke(
            eye, [(40, 412, 0.1), (50, 399, 2.3), (76, 394, 2), (104, 394, 0.1)], "76434a", 1.15, "fade"
        )
        stroke(
            pen,
            [
                (32, 390, 0.4),
                (44, 382, 6.7),
                (59, 378, 8),
                (85, 373, 6.3),
                (113, 371, 4),
                (137, 373, 2),
                (153, 378, 0.2),
            ],
            "42202b",
            1.1,
        )
        stroke(
            pen,
            [(38, 386, 0.2), (54, 379, 3.4), (84, 373, 3.3), (111, 371, 2), (135, 373, 0.2)],
            "908698",
            1.31,
        )
        stroke(pen, [(2, 555, 0.5), (7, 555, 1.9), (12, 555.5, 1.6), (18, 558, 0.2)], ink, 0.75)
    disk(pen, 102, 480, 4.65, 4.9, ink, 1.22, 14)
    stroke(pen, [(0.25, 500, 0.3), (1.25, 507, 13), (3, 512, 5)], "ac665d", 1.0)
    stroke(pen, [(-6, 564, 0.1), (0, 565, 2), (7, 564, 0.1)], "f0b5a4", 0.8)


def build():
    skull()
    features()
