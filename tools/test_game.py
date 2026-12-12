#!/usr/bin/env python3
"""Headless tests of the game tools core (com.star4droid.template.game): spatial index and tag masks."""


import glob, os, subprocess, sys, tempfile
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def classes():
    for v in ("debug/compileDebugJavaWithJavac", "release/compileReleaseJavaWithJavac"):
        c = os.path.join(ROOT, "template/build/intermediates/javac", v, "classes")
        if os.path.isfile(os.path.join(c, "com/star4droid/template/game/SpatialGrid.class")):
            return c
    return None


def main():
    c = classes()
    if not c:
        print("template classes missing: bash gradlew :template:compileDebugJavaWithJavac")
        return 2
    gdx = sorted(glob.glob(os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/com.badlogicgames.gdx/gdx/*/*/gdx-1*.jar")))
    gdx = [g for g in gdx if "sources" not in g]
    cp = os.pathsep.join([c] + gdx[-1:])
    out = tempfile.mkdtemp(prefix="s2_game_")
    r = subprocess.run(["javac", "-nowarn", "-d", out, "-cp", cp, os.path.join(ROOT, "tools/game_test/GameTest.java"), os.path.join(ROOT, "tools/game_test/FlowTest.java"), os.path.join(ROOT, "tools/game_test/AreasTest.java"), os.path.join(ROOT, "tools/game_test/StateTest.java"), os.path.join(ROOT, "tools/game_test/TableTest.java")], capture_output=True, text=True)
    if r.returncode != 0:
        print(r.stdout + r.stderr)
        return 1
    code = 0
    for cls in ("GameTest", "FlowTest", "StateTest", "TableTest", "AreasTest"):
        r = subprocess.run(["java", "-cp", os.pathsep.join([out, cp]), cls], capture_output=True, text=True)
        print("\n".join(l for l in (r.stdout + r.stderr).splitlines() if not l.startswith("Picked up")))
        code = code or r.returncode
    return code


if __name__ == "__main__":
    sys.exit(main())
