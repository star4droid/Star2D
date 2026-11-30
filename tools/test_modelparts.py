#!/usr/bin/env python3
"""Headless test of the model parts logic (template/d3/ModelParts.java): text round trip, apply, restore, re-parenting that
keeps the place, hide / delete, the tree the editor lists, and the cost of re-applying on a 300 node rig. No phone, no GL.
Needs gdx-1.14.2.jar in ~/.gradle (any gradle build of the project fetches it) or GDX_JAR=/path/to/gdx.jar.
Usage: python3 tools/test_modelparts.py
"""
import glob, os, subprocess, sys, tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def main():
    gdx = os.environ.get("GDX_JAR")
    if not gdx:
        r = [p for p in glob.glob(os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/com.badlogicgames.gdx/gdx/1.14.2/*/gdx-1.14.2.jar"))]
        gdx = r[0] if r else None
    if not gdx or not os.path.isfile(gdx):
        print("gdx jar missing: build once with gradle or set GDX_JAR")
        return 2
    out = tempfile.mkdtemp(prefix="modelparts")
    src = [os.path.join(ROOT, "app/src/main/java/com/star4droid/template/d3/ModelParts.java"), os.path.join(ROOT, "tools/modelparts_test/ModelPartsTest.java")]
    c = subprocess.run(["javac", "-nowarn", "-d", out, "-cp", gdx] + src, capture_output=True, text=True)
    if c.returncode != 0:
        print(c.stdout + c.stderr)
        return 1
    r = subprocess.run(["java", "-cp", out + os.pathsep + gdx, "ModelPartsTest"], capture_output=True, text=True)
    print(r.stdout.strip())
    if r.returncode != 0: print(r.stderr.strip())
    return r.returncode


if __name__ == "__main__":
    sys.exit(main())
