"""Rest skeleton, automatic envelope skinning and six-second idle."""

from math import cos, radians, sin
import bpy
from mesh import SCALE, TAU, clamp, world


def build():
    data = bpy.data.armatures.new("Freed")
    data.display_type = "OCTAHEDRAL"
    rig = bpy.data.objects.new("Freed", data)
    bpy.context.collection.objects.link(rig)
    bpy.context.view_layer.objects.active = rig
    rig.select_set(True)
    bpy.ops.object.mode_set(mode="EDIT")

    def bone(name, a, b, parent=None):
        t = data.edit_bones.new(name)
        t.head, t.tail = world(a), world(b)
        if parent:
            t.parent = data.edit_bones[parent]

    bone("Hips", (0, 0, 470), (0, 0, 387))
    bone("Spine", (0, 0, 387), (0, 0, 313), "Hips")
    bone("Chest", (0, 0, 313), (0, 0, 231), "Spine")
    bone("Neck", (0, 0, 231), (0, 0, 173), "Chest")
    bone("Head", (0, 0, 173), (0, 0, 61), "Neck")
    bone("Hair", (0, 30, 154), (0, 65, 294), "Head")
    bone("Ends", (0, 65, 294), (0, 98, 470), "Hair")
    for s, side in ((1, ".L"), (-1, ".R")):
        bone("Curl" + side, (42 * s, -24, 163), (44 * s, -64, 369), "Head")
        bone("Arm" + side, (59 * s, 0, 249), (96 * s, 0, 389), "Chest")
        bone("Forearm" + side, (96 * s, 0, 389), (140 * s, 10, 500), "Arm" + side)
        bone("Hand" + side, (140 * s, 10, 500), (171 * s, 25, 583), "Forearm" + side)
        bone("Thigh" + side, (26 * s, 0, 465), (25 * s, -4, 715), "Hips")
        bone("Shin" + side, (25 * s, -4, 715), (19 * s, 0, 935), "Thigh" + side)
        bone("Foot" + side, (19 * s, 0, 935), (20 * s, -63, 1006), "Shin" + side)
    bpy.ops.object.mode_set(mode="OBJECT")
    rig.select_set(False)
    return rig


def weights(region, x, y, z):
    """Blend neighbouring bones in overlapping envelopes along each limb.
    Region masks keep the hair, hem and arms from borrowing one another's bones.
    """
    side = ".L" if x > 0 else ".R"

    def ramp(a, b):
        t = clamp((z - a) / (b - a))
        return t * t * (3 - 2 * t)

    def pair(a, b, t):
        return {k: v for k, v in [(a, 1 - t), (b, t)] if v > 0}

    if region == "head":
        return {"Head": 1}
    if region == "fall":
        if z < 230:
            return pair("Head", "Hair", ramp(160, 225))
        return pair("Hair", "Ends", ramp(248, 350))
    if region == "front":
        return pair("Head", "Curl" + side, ramp(159, 236))
    if region == "leg":
        if z < 820:
            return pair("Thigh" + side, "Shin" + side, ramp(686, 741))
        return pair("Shin" + side, "Foot" + side, ramp(909, 961))
    if region == "arm":
        if z < 325:
            return pair("Chest", "Arm" + side, clamp((abs(x) - 48) / 29) * 0.55 + 0.45 * ramp(224, 284))
        if z < 450:
            return pair("Arm" + side, "Forearm" + side, ramp(362, 406))
        return pair("Forearm" + side, "Hand" + side, ramp(485, 517))
    if z < 203:
        return pair("Head", "Neck", ramp(167, 201))
    if z < 260:
        return pair("Neck", "Chest", ramp(205, 233))
    if z < 350:
        return pair("Chest", "Spine", ramp(278, 344))
    return pair("Spine", "Hips", ramp(355, 399))


def animate(rig):
    scene = bpy.context.scene
    scene.frame_start, scene.frame_end = 1, 145
    scene.render.fps = 24
    for f in range(1, 146, 3):
        a = TAU * (f - 1) / 144
        wave, breath = sin(a), 0.5 - 0.5 * cos(a * 2)

        def pose(name, x=0, y=0, z=0, lift=0):
            b = rig.pose.bones[name]
            b.rotation_mode = "XYZ"
            b.rotation_euler = tuple(map(radians, (x, y, z)))
            b.keyframe_insert(data_path="rotation_euler", frame=f)
            if name == "Chest":
                b.location.y = lift * SCALE
                b.keyframe_insert(data_path="location", frame=f)

        pose("Spine", -0.45 * breath, 1.15 * wave, 0.85 * wave)
        pose("Chest", -0.35 * breath, 0.35 * wave, 0.25 * wave, 2.35 * breath)
        pose("Neck", 0.42 * breath, -0.5 * wave, -0.45 * wave)
        pose("Head", 0.53 * breath, -1.95 * wave, -1.25 * wave)
        pose("Hair", 0.34 * breath, 0.4 * wave, 1.05 * wave)
        pose("Ends", -0.95 * breath, 0.4 * wave, 1.7 * sin(a - 0.5))
        for s, side in ((1, ".L"), (-1, ".R")):
            pose("Curl" + side, -0.45 * breath, 0, 0.9 * wave + s * 0.6 * breath)
            pose("Arm" + side, 0.28 * wave, 0, -s * 0.48 * breath)
            pose("Forearm" + side, 0.66 * wave, 0, s * 0.28 * breath)
    rig.animation_data.action.name = "Idle"
    scene.frame_set(1)
