#!/usr/bin/env python3
"""Headless tests of the general kit (com.star4droid.template.kit): tags and searches by place (2000 elements), lists and
maps, signals, states, the fixed step at different frame rates, seeded random numbers, commands alone, crowds, and commands
between three "phones" (a host and two others in their own class loaders, messages arriving late, one phone opening the
scene 2 seconds late): the same commands in the same steps and the same random numbers everywhere. No phone, no GL: the
scene, the elements and the network are small stand-ins in tools/kit_test/stub.
Needs gdx-1.14.2.jar and gdx-box2d-1.14.2.jar in ~/.gradle, or GDX_JARS=/path/gdx.jar:/path/gdx-box2d.jar.
Usage: python3 tools/test_kit.py
"""
import glob, os, subprocess, sys, tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CACHE = os.path.expanduser("~/.gradle/caches/modules-2/files-2.1")


def jar(pattern):
    r = [j for j in glob.glob(CACHE + "/" + pattern) if "sources" not in j and "javadoc" not in j]
    return sorted(r)[-1] if r else None


def main():
    jars = os.environ.get("GDX_JARS", "").split(os.pathsep) if os.environ.get("GDX_JARS") else [
        jar("com.badlogicgames.gdx/gdx/1.14.2/*/gdx-1.14.2.jar"), jar("com.badlogicgames.gdx/gdx-box2d/1.14.2/*/gdx-box2d-1.14.2.jar")]
    if not all(j and os.path.isfile(j) for j in jars):
        print("gdx jars missing: build once with gradle or set GDX_JARS")
        return 2
    out, drv = tempfile.mkdtemp(prefix="kit"), tempfile.mkdtemp(prefix="kitdrv")
    t = os.path.join(ROOT, "tools/kit_test")
    src = glob.glob(os.path.join(ROOT, "app/src/main/java/com/star4droid/template/kit/*.java")) + glob.glob(t + "/stub/com/star4droid/template/*/*.java") \
        + [t + "/com/star4droid/template/kit/KitTest.java"]
    cp = os.pathsep.join(jars)
    for cmd in (["javac", "-nowarn", "-d", out, "-cp", cp, "-sourcepath", t + "/stub"] + src, ["javac", "-nowarn", "-d", drv, t + "/KitNetTest.java"]):
        c = subprocess.run(cmd, capture_output=True, text=True)
        if c.returncode != 0:
            print(c.stdout + c.stderr)
            return 1
    code = 0
    for cmd in (["java", "-cp", out + os.pathsep + cp, "com.star4droid.template.kit.KitTest"], ["java", "-cp", drv, "KitNetTest", out + "/"] + jars):
        r = subprocess.run(cmd, capture_output=True, text=True)
        print(r.stdout.strip())
        if r.returncode != 0:
            print(r.stderr.strip())
            code = 1
    return code


if __name__ == "__main__":
    sys.exit(main())
