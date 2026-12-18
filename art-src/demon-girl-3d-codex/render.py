"""Render the saved Blender scene using Cycles on CPU."""

from pathlib import Path
import sys
import shutil
import subprocess
import tempfile
import bpy

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from build import ROOT, frame, render

OUT = ROOT / "docs/review/demon-girl-3d-codex"


def stills(scene):
    scene.frame_set(1)
    scene.cycles.samples = 16
    for angle, label in [(0, "front"), (40, "three-quarter"), (90, "side"), (180, "back"), (0, "face")]:
        close = label == "face"
        frame(scene, angle, close, 1280 if close else 1920)
        render(scene, OUT / (label + ".png"))


def turntable(scene):
    scene.cycles.samples = 6
    scene.render.use_persistent_data = True
    with tempfile.TemporaryDirectory(prefix="orbit-", dir=OUT) as temp:
        for i in range(144):
            scene.frame_set(i + 1)
            frame(scene, 360 * i / 144, False, 1024)
            scene.render.resolution_x = 640
            render(scene, Path(temp) / f"{i:03}.png")
        subprocess.run(
            [
                "ffmpeg",
                "-hide_banner",
                "-loglevel",
                "error",
                "-y",
                "-framerate",
                "24",
                "-i",
                str(Path(temp) / "%03d.png"),
                "-c:v",
                "libx264",
                "-crf",
                "15",
                "-pix_fmt",
                "yuv420p",
                "-movflags",
                "+faststart",
                str(OUT / "turntable.mp4"),
            ],
            check=True,
        )


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    bpy.ops.wm.open_mainfile(filepath=str(HERE / "demon-girl-codex.blend"), load_ui=False)
    scene = bpy.context.scene
    if "--movie-only" not in sys.argv:
        stills(scene)
    if "--stills-only" not in sys.argv and shutil.which("ffmpeg"):
        turntable(scene)
