"""Run in Blender's background mode. See README.md for the full command."""

import sys
from pathlib import Path
import json
import struct
import bpy
from math import radians, sin, cos
from mathutils import Vector

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))
import mesh, portrait, hair, rig, costume


def materials():
    cel = bpy.data.materials.new("Cel")
    cel.use_nodes = True
    nt = cel.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    v = nt.nodes.new("ShaderNodeVertexColor")
    v.layer_name = "Cel"
    emit = nt.nodes.new("ShaderNodeEmission")
    v.location = (-450, 0)
    emit.location = (-220, 0)
    nt.links.new(v.outputs["Color"], emit.inputs[0])
    nt.links.new(emit.outputs[0], out.inputs[0])

    ink = bpy.data.materials.new("Ink")
    ink.use_nodes = True
    ink.use_backface_culling = True
    ink.diffuse_color = (0.034, 0.009, 0.018, 1)
    nt = ink.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    mix = nt.nodes.new("ShaderNodeMixShader")
    emit = nt.nodes.new("ShaderNodeEmission")
    emit.inputs[0].default_value = ink.diffuse_color
    geo = nt.nodes.new("ShaderNodeNewGeometry")
    tr = nt.nodes.new("ShaderNodeBsdfTransparent")
    mix.location = (-210, 0)
    emit.location = (-470, 20)
    geo.location = (-740, 220)
    tr.location = (-470, -160)
    nt.links.new(geo.outputs["Backfacing"], mix.inputs[0])
    nt.links.new(emit.outputs[0], mix.inputs[1])
    nt.links.new(tr.outputs[0], mix.inputs[2])
    nt.links.new(mix.outputs[0], out.inputs[0])
    return cel, ink


def studio():
    scene = bpy.context.scene
    scene.view_settings.view_transform = "Standard"
    scene.render.engine = "CYCLES"
    scene.cycles.samples = 12
    scene.cycles.filter_width = 1.1
    scene.cycles.max_bounces = 0
    scene.cycles.transparent_max_bounces = 24
    scene.cycles.use_denoising = False
    scene.world = bpy.data.worlds.new("Ivory")
    scene.world.color = (0.962, 0.95, 0.941)
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGB"
    scene.render.dither_intensity = 0
    cam = bpy.data.cameras.new("Orthographic")
    cam.type = "ORTHO"
    obj = bpy.data.objects.new("Orthographic", cam)
    scene.collection.objects.link(obj)
    scene.camera = obj
    obj.hide_set(True)
    return scene


def frame(scene, angle, close=False, size=1024):
    cam = scene.camera
    a = radians(angle)
    aim = mesh.world((0, 0, 153 if close else 521))
    vec = Vector((sin(a), -cos(a), 0 if close else 0.052))
    cam.location = aim + vec * 5
    cam.rotation_euler = (-vec).to_track_quat("-Z", "Y").to_euler()
    cam.data.ortho_scale = (284 if close else 1064) * mesh.SCALE
    scene.render.resolution_x = size if close else int(size * 0.56)
    scene.render.resolution_y = size


def render(scene, path):
    scene.render.filepath = str(path)
    bpy.ops.render.render(write_still=True)


def export(path):
    # Preserve the painted vertex colours and the winding of the expanded ink
    # shells. glTF has no equivalent of the Cycles Backfacing mix, so encode
    # both as unlit materials, single-sided for Ink.
    bpy.ops.export_scene.gltf(
        filepath=str(path),
        export_format="GLB",
        export_texcoords=False,
        export_normals=False,
        export_vertex_color="ACTIVE",
        export_all_vertex_colors=False,
        export_morph_normal=False,
        export_animation_mode="SCENE",
        export_anim_scene_split_object=False,
        export_frame_step=1,
        export_armature_object_remove=True,
        export_anim_slide_to_zero=True,
        export_cameras=False,
        export_lights=False,
    )
    buf = path.read_bytes()
    size = struct.unpack_from("<I", buf, 12)[0]
    doc = json.loads(buf[20 : 20 + size])
    for mat in doc["materials"]:
        ink = mat["name"] == "Ink"
        base = list(bpy.data.materials["Ink"].diffuse_color) if ink else [1, 1, 1, 1]
        mat.update(
            extensions={"KHR_materials_unlit": {}},
            doubleSided=not ink,
            pbrMetallicRoughness={"baseColorFactor": base, "metallicFactor": 0},
        )
        mat.pop("emissiveFactor", None)
        mat.pop("alphaMode", None)
    doc["extensionsUsed"] = ["KHR_materials_unlit"]
    assert len(doc["animations"]) == 1
    doc["animations"][0]["name"] = "Idle"
    primitives = [p for m in doc["meshes"] for p in m["primitives"]]
    for p in primitives:
        assert "WEIGHTS_0" in p["attributes"]
        assert "COLOR_0" in p["attributes"] or doc["materials"][p["material"]]["name"] == "Ink"
    tris = sum(doc["accessors"][p["indices"]]["count"] // 3 for p in primitives)
    data = json.dumps(doc, separators=(",", ":")).encode()
    data += b" " * (-len(data) % 4)
    tail = buf[20 + size :]
    path.write_bytes(
        struct.pack("<4sIII4s", b"glTF", 2, len(data) + len(tail) + 20, len(data), b"JSON")
        + data
        + tail
    )
    print("GLB", tris, "triangles", path.stat().st_size, "bytes")
    assert tris < 30000 and path.stat().st_size < 3000000


def arrange_view(skeleton):
    # Use vertex colours in Blender's default solid viewport too. The exported
    # outline already uses a solid ink material, so do this after exporting.
    from mathutils import Quaternion

    for ob in bpy.data.objects:
        if ob.name.startswith("Ink ·"):
            layer = ob.data.color_attributes.new(name="Ink", type="BYTE_COLOR", domain="CORNER")
            layer.data.foreach_set("color", list(ob.data.materials[0].diffuse_color) * len(layer.data))
    skeleton.hide_set(True)
    for area in bpy.context.screen.areas:
        if area.type == "VIEW_3D":
            view = area.spaces.active
            view.overlay.show_overlays = False
            view.shading.type = "SOLID"
            view.shading.light = "FLAT"
            view.shading.color_type = "VERTEX"
            view.shading.show_backface_culling = True
            view.shading.background_type = "VIEWPORT"
            view.shading.background_color = (0.32, 0.30, 0.35)
            rv = view.region_3d
            rv.view_rotation = Quaternion((0, 0, 1), 0.32) @ Quaternion((1, 0, 0), 1.54)
            rv.view_perspective = "ORTHO"
            rv.view_location = mesh.world((0, 0, 520))
            rv.view_distance = 1.88


def main():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.context.preferences.filepaths.save_version = 0
    scene = studio()
    skeleton = rig.build()
    portrait.build()
    hair.build()
    costume.build()
    mats = materials()
    character = bpy.data.collections.new("Demon Girl")
    scene.collection.children.link(character)
    for p in mesh.parts.values():
        p.finish(skeleton, rig.weights, mats, character)
    rig.animate(skeleton)
    frame(scene, 0, size=1800)
    tris = sum(len(o.data.loop_triangles) for o in bpy.data.objects if o.type == "MESH")
    print("TOTAL TRIANGLES", tris, flush=True)
    args = sys.argv[sys.argv.index("--") + 1 :] if "--" in sys.argv else []
    if "--draft" in args:
        folder = Path(args[args.index("--draft") + 1])
        folder.mkdir(exist_ok=True, parents=True)
        scene.cycles.samples = 3
        for a in [0, 40, 90]:
            frame(scene, a, True, 700)
            render(scene, folder / f"face{a}.png")
        for a in [0, 40, 90, 180]:
            frame(scene, a, False, 1090)
            render(scene, folder / f"body{a}.png")
        return
    path = ROOT / "public/assets/character/demon-girl/demon-girl-codex.glb"
    path.parent.mkdir(exist_ok=True, parents=True)
    export(path)
    scene.frame_set(1)
    arrange_view(skeleton)
    bpy.ops.wm.save_as_mainfile(filepath=str(HERE / "demon-girl-codex.blend"), compress=True)


if __name__ == "__main__":
    main()
