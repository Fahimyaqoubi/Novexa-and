import gzip, lzma, os, re, subprocess, sys, urllib.request

arch = os.environ["ARCH"]
out = sys.argv[1]
bases = [
    "https://packages-cf.termux.dev/apt/termux-main",
    "https://packages.termux.dev/apt/termux-main",
    "https://plug-mirror.rcac.purdue.edu/termux/apt/termux-main",
]
want = ["qemu-system-aarch64-headless", "qemu-utils"]

def get(u):
    req = urllib.request.Request(u, headers={"User-Agent": "Mozilla/5.0"})
    return urllib.request.urlopen(req, timeout=180).read()

data = None
base = None
for b in bases:
    for name, fn in (("Packages.xz", lzma.decompress), ("Packages.gz", gzip.decompress), ("Packages", lambda x: x)):
        try:
            data = fn(get(f"{b}/dists/stable/main/binary-{arch}/{name}")).decode()
            base = b
            break
        except Exception as e:
            print("failed", b, name, e)
    if data is not None:
        break
if data is None:
    sys.exit("cannot download the Termux package index")
print("using", base)

pk, prov = {}, {}
for block in data.split("\n\n"):
    f = {}
    for line in block.split("\n"):
        if line[:1] in (" ", "\t") or ":" not in line:
            continue
        k, v = line.split(":", 1)
        f[k] = v.strip()
    if "Package" in f:
        pk[f["Package"]] = f
        for p in re.split(r",\s*", f.get("Provides", "")):
            p = re.sub(r"\(.*?\)", "", p).strip()
            if p:
                prov[p] = f["Package"]

for w in want:
    if w not in pk:
        sys.exit(f"package {w} is not in the Termux repo for {arch}")

seen, queue = set(), list(want)
while queue:
    n = queue.pop()
    if n not in pk:
        n = prov.get(n)
    if not n or n in seen:
        continue
    seen.add(n)
    for d in re.split(r",\s*", pk[n].get("Depends", "")):
        d = re.sub(r"\(.*?\)", "", d.split("|")[0]).strip()
        if d:
            queue.append(d)

os.makedirs("debs", exist_ok=True)
os.makedirs(out, exist_ok=True)
for n in sorted(seen):
    fn = os.path.join("debs", os.path.basename(pk[n]["Filename"]))
    print("download", n)
    open(fn, "wb").write(get(f"{base}/{pk[n]['Filename']}"))
    subprocess.check_call(["dpkg-deb", "-x", fn, out])
print("done,", len(seen), "packages")
