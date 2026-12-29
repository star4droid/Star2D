#!/usr/bin/env python3
"""Checks a minified release APK / AAB: everything a project's code may use must still have its name.

A project is compiled against assets/cp.zip and assets/java/game.zip, and its dex runs inside the editor with the editor's own
classes. A class or a public / protected member that R8 removed or renamed there would close the game ("NoSuchMethodError").

  python3 tools/check_release_dex.py app/build/outputs/apk/release/app-release.apk
"""
import struct
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app/src/main/assets"
# classes Android itself brings (the phone's copy is used), and what exists only in an exported game
PLATFORM = ("java/", "javax/", "android/", "org/json/", "org/xml/", "org/w3c/", "org/xmlpull/", "org/apache/http/", "dalvik/")


def uleb(b, o):
    r = s = 0
    while True:
        c = b[o]
        o += 1
        r |= (c & 127) << s
        s += 7
        if c < 128:
            return r, o


def dex_members(b, out):
    u32 = lambda o: struct.unpack_from("<I", b, o)[0]
    soff, toff, poff, foff, moff = u32(0x3C), u32(0x44), u32(0x4C), u32(0x54), u32(0x5C)
    csz, coff = u32(0x60), u32(0x64)
    strings, protos = {}, {}

    def string(i):
        if i not in strings:
            _, o = uleb(b, u32(soff + 4 * i))
            strings[i] = b[o:b.index(0, o)].decode("utf8", "replace")
        return strings[i]

    typ = lambda i: string(u32(toff + 4 * i))

    def proto(i):
        if i not in protos:
            _, _, po = struct.unpack_from("<III", b, poff + 12 * i)
            protos[i] = u32(po) if po else 0
        return protos[i]

    for i in range(csz):
        c = struct.unpack_from("<8I", b, coff + 32 * i)
        name = typ(c[0])[1:-1]
        have = out.setdefault(name, {"super": typ(c[2])[1:-1] if c[2] != 0xFFFFFFFF else None, "ifaces": [], "m": set(), "f": set()})
        if c[3]:
            have["ifaces"] = [typ(struct.unpack_from("<H", b, c[3] + 4 + 2 * k)[0])[1:-1] for k in range(u32(c[3]))]
        if not c[6]:
            continue
        o, n = c[6], []
        for _ in range(4):
            v, o = uleb(b, o)
            n.append(v)
        for group in n[:2]:
            idx = 0
            for _ in range(group):
                d, o = uleb(b, o)
                _, o = uleb(b, o)
                idx += d
                have["f"].add(string(u32(foff + 8 * idx + 4)))
        for group in n[2:]:
            idx = 0
            for _ in range(group):
                d, o = uleb(b, o)
                _, o = uleb(b, o)
                _, o = uleb(b, o)
                idx += d
                _, p, s = struct.unpack_from("<HHI", b, moff + 8 * idx)
                have["m"].add((string(s), proto(p)))


def class_members(b):
    """(name, access, super, [(field)], [(method, argument count)]): public and protected ones."""
    n = struct.unpack_from(">H", b, 8)[0]
    pool, o, i = [None] * n, 10, 1
    while i < n:
        t = b[o]
        if t == 1:
            l = struct.unpack_from(">H", b, o + 1)[0]
            pool[i] = b[o + 3:o + 3 + l].decode("utf8", "replace")
            o += 3 + l
        elif t in (7, 8, 16, 19, 20):
            pool[i] = struct.unpack_from(">H", b, o + 1)[0]
            o += 3
        elif t == 15:
            o += 4
        elif t in (5, 6):
            o += 9
            i += 1
        else:
            o += 5
        i += 1
    acc, this = struct.unpack_from(">HH", b, o)
    ni = struct.unpack_from(">H", b, o + 6)[0]
    o += 8 + 2 * ni
    res = []
    for kind in range(2):
        cnt = struct.unpack_from(">H", b, o)[0]
        o += 2
        l = []
        for _ in range(cnt):
            a, nm, ds, at = struct.unpack_from(">HHHH", b, o)
            o += 8
            for _ in range(at):
                o += 6 + struct.unpack_from(">I", b, o + 2)[0]
            if a & 5 and not a & 0x1000:  # public or protected, not synthetic
                l.append((pool[nm], args(pool[ds])) if kind else pool[nm])
        res.append(l)
    return pool[pool[this]], acc, res[0], res[1]


def args(d):
    i, n = 1, 0
    while d[i] != ")":
        while d[i] == "[":
            i += 1
        i = d.index(";", i) + 1 if d[i] == "L" else i + 1
        n += 1
    return n


def main():
    dex = {}
    with zipfile.ZipFile(sys.argv[1]) as z:
        for n in z.namelist():
            if n.endswith(".dex") and not n.split("/")[0] == "assets" and "/assets/" not in n:
                dex_members(z.read(n), dex)
    if not dex:
        sys.exit("no dex in " + sys.argv[1])

    def has(cls, kind, what, seen=None):
        c = dex.get(cls)
        if c is None:
            return cls is not None and cls.startswith(PLATFORM)
        return what in c[kind] or has(c["super"], kind, what) or any(has(i, kind, what) for i in c["ifaces"] if i in dex)

    missing, classes, members = [], 0, 0
    for jar in ("cp.zip", "java/game.zip"):
        with zipfile.ZipFile(ASSETS / jar) as z:
            for n in z.namelist():
                if not n.endswith(".class") or n.startswith(PLATFORM) or n.startswith("META-INF"):
                    continue
                name, acc, fields, methods = class_members(z.read(n))
                classes += 1
                if name not in dex:
                    missing.append((jar, name, ""))
                    continue
                for f in fields:
                    members += 1
                    if not has(name, "f", f):
                        missing.append((jar, name, f))
                for m in methods:
                    if m[0] == "<clinit>":
                        continue
                    members += 1
                    if not has(name, "m", m):
                        missing.append((jar, name, "%s/%d" % m))
    print("%d classes, %d members checked, %d missing" % (classes, members, len(missing)))
    for m in missing[:60]:
        print("  missing", *m)
    return missing


if __name__ == "__main__":
    # game.zip also holds what only an exported game has; tools/check_release_dex.allow lists it
    allow = Path(__file__).with_suffix(".allow")
    ok = set(allow.read_text().split()) if allow.exists() else set()
    bad = [m for m in main() if m[1] not in ok]
    sys.exit(1 if bad else 0)
