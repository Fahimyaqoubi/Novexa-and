#!/usr/bin/env python3
"""Developer helper. usage: collect_qemu.py <termux_usr_prefix> <jniLibs/arm64-v8a>
Copies qemu-system-aarch64 -> libqemu.so, qemu-img -> libqemu_img.so and all needed libs,
renames libfoo.so.N -> libfoo_N.so (APK only packages lib*.so) and patches NEEDED/SONAME with patchelf."""
import os, re, shutil, subprocess, sys

prefix, out = sys.argv[1], sys.argv[2]
lib = os.path.join(prefix, "lib")

def needed(path):
    o = subprocess.check_output(["readelf", "-d", path], text=True)
    return re.findall(r"Shared library: \[(.+?)\]", o)

def newname(n):
    m = re.match(r"(lib.+?)\.so\.(.+)$", n)
    return f"{m.group(1)}_{m.group(2).replace('.', '_')}.so" if m else n

os.makedirs(out, exist_ok=True)
queue = [("libqemu.so", os.path.join(prefix, "bin", "qemu-system-aarch64")),
         ("libqemu_img.so", os.path.join(prefix, "bin", "qemu-img"))]
done = {}
while queue:
    name, src = queue.pop()
    if name in done:
        continue
    dst = os.path.join(out, name)
    shutil.copy(src, dst); os.chmod(dst, 0o755)
    done[name] = dst
    for n in needed(src):
        p = os.path.join(lib, n)
        if os.path.exists(p):  # system libs (libc, libm, libdl, liblog...) are not in the prefix
            queue.append((newname(n), os.path.realpath(p)))

for name, dst in done.items():
    for n in needed(dst):
        if os.path.exists(os.path.join(lib, n)) and newname(n) != n:
            subprocess.check_call(["patchelf", "--replace-needed", n, newname(n), dst])
    if name not in ("libqemu.so", "libqemu_img.so"):
        subprocess.check_call(["patchelf", "--set-soname", name, dst])
    subprocess.check_call(["patchelf", "--remove-rpath", dst])
print("collected", len(done), "files into", out)
