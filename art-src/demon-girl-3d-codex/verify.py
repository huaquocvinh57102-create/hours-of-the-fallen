"""Check the saved Blender file and reimport the GLB without changing either file."""

import json
import struct
from pathlib import Path

import bmesh
import bpy

HERE = Path(__file__).resolve().parent
GLB = HERE.parents[1] / "public/assets/character/demon-girl/demon-girl-codex.glb"


def verify_source():
    bpy.ops.wm.open_mainfile(filepath=str(HERE / "demon-girl-codex.blend"), load_ui=False)
    triangles = 0
    for obj in bpy.context.scene.objects:
        if obj.type != "MESH":
            continue
        mesh = obj.data
        triangles += len(mesh.loop_triangles)
        bm = bmesh.new()
        bm.from_mesh(mesh)
        assert all(v.link_faces for v in bm.verts), obj.name
        assert all(f.calc_area() > 1e-14 for f in bm.faces), obj.name
        # Painted strokes are open. Each edge of a closed ink hull needs two faces.
        ink = obj.name.startswith("Ink ·")
        assert all((e.is_boundary and not ink) or e.is_contiguous for e in bm.edges), obj.name
        bm.free()
        for v in mesh.vertices:
            assert abs(sum(g.weight for g in v.groups) - 1) < 1e-5, obj.name
    return triangles


def verify_export(expected):
    buf = GLB.read_bytes()
    magic, version, size, length, kind = struct.unpack_from("<4sIII4s", buf)
    assert (magic, version, size, kind) == (b"glTF", 2, len(buf), b"JSON")
    doc = json.loads(buf[20 : 20 + length])
    assert not doc.get("images") and len(doc["skins"]) == 1
    triangles = {"Ink": 0, "Cel": 0}
    for m in doc["meshes"]:
        for p in m["primitives"]:
            mat = doc["materials"][p["material"]]
            assert "KHR_materials_unlit" in mat["extensions"]
            assert "JOINTS_0" in p["attributes"] and "WEIGHTS_0" in p["attributes"]
            if mat["name"] == "Cel":
                assert "COLOR_0" in p["attributes"]
            else:
                assert not mat.get("doubleSided", False)
            triangles[mat["name"]] += doc["accessors"][p["indices"]]["count"] // 3
    assert min(triangles.values()) > 0
    assert sum(triangles.values()) == expected < 30000 and size < 3000000
    print("Triangles", triangles, "total", expected, "GLB bytes", size)
    (idle,) = doc["animations"]
    assert idle["name"] == "Idle"
    assert any(c["target"]["path"] == "weights" for c in idle["channels"])
    for s in idle["samplers"]:
        times = doc["accessors"][s["input"]]
        assert times["min"] == [0] and times["max"] == [6]


def verify_playback():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = 24
    bpy.ops.import_scene.gltf(filepath=str(GLB))
    (arm,) = [o for o in scene.objects if o.type == "ARMATURE"]
    (eyes,) = [o for o in scene.objects if o.type == "MESH" and o.data.shape_keys]
    assert len(arm.pose.bones) == 21

    def sample(frame):
        scene.frame_set(frame)
        return {b.name: b.matrix.copy() for b in arm.pose.bones}

    start = sample(0)
    assert eyes.data.shape_keys.key_blocks["Blink"].value < 0.01
    sample(15)
    assert eyes.data.shape_keys.key_blocks["Blink"].value > 0.99
    mid = sample(36)
    end = sample(144)
    for name, initial in start.items():
        assert (initial.translation - end[name].translation).length < 1e-5, name
        assert abs(initial.to_quaternion().dot(end[name].to_quaternion())) > 0.99999, name
    for name in ["Chest", "Head", "Ends"]:
        assert (start[name].translation - mid[name].translation).length > 0.0001, name
    print("Passed scene, GLB, blink, body and hair motion, and loop checks")


if __name__ == "__main__":
    verify_export(verify_source())
    verify_playback()
