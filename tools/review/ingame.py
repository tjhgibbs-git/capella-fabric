#!/usr/bin/env python3
"""Places Capella buildings in a running block-scraper client and photographs them, outside and on every floor.

    tools/review/ingame.py squarekeep cottage --out DIR            # a contact sheet each: DIR/<name>.jpg
    tools/review/ingame.py squarekeep --set width=13,height=40 --tag narrow
    tools/review/ingame.py squarekeep --only inside --floors 12    # or --only outside
    tools/review/ingame.py squarekeep --cam "3.5,6,2.5,90,10"      # one shot: x,feet y,z from the origin, yaw, pitch

The blocks come from the classes in core/build (run.sh compile), written into the world by a datapack function, so a
changed generator needs no restart of the client, and several checkouts can share one. --mod uses /capella build instead.

Needs BLOCK_SCRAPER_DIR (a 26.4 checkout) and a running client (BLOCK_SCRAPER_PORT, default 25599). Each picture is
also kept on its own under DIR/<name>/. Every building gets a fresh plot; a sea is dug for harbour buildings, and
buildings with cellars stand on raised ground. Inside shots use night vision unless --true-light.
The coordinates are those Review.java prints: player facing south, so the building runs towards +z.
"""
import argparse
import fcntl
import importlib.machinery
import importlib.util
import json
import math
import os
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont, ImageStat

HERE = Path(__file__).resolve().parent
PORT = int(os.environ.get("BLOCK_SCRAPER_PORT", "25599"))
GROUND = -60  # first air block over a superflat world


def scraper():
    path = str(Path(os.environ.get("BLOCK_SCRAPER_DIR", "../block-scraper")) / "block-scraper")
    loader = importlib.machinery.SourceFileLoader("block_scraper_cli", path)
    sys.dont_write_bytecode = True
    mod = importlib.util.module_from_spec(importlib.util.spec_from_loader("block_scraper_cli", loader))
    sys.modules["block_scraper_cli"] = mod
    loader.exec_module(mod)
    return mod


BS = scraper()


def send(cmd, **args):
    return BS.send(PORT, cmd, args, timeout=600)


def run(text):
    return send("command", text=text)


def world():
    st = send("status")
    if not st.get("world"):
        send("world", creative=True, seed="1")
    send("close")
    for c in ("gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamerule random_tick_speed 0", "gamerule max_command_sequence_length 2000000",
              "time set 5000", "weather clear", "gamemode creative @a"):
        try:
            run(c)
        except BS.BlockScraperError as e:
            print("note:", c, e, file=sys.stderr)
    if not st.get("hudHidden"):
        try:
            send("hud", on=False)
        except BS.BlockScraperError:
            pass


def fill(x0, y0, z0, x1, y1, z1, block):
    """In pieces under the 32768 block limit."""
    for x in range(x0, x1 + 1, 32):
        for z in range(z0, z1 + 1, 32):
            for y in range(y0, y1 + 1, 24):
                run(f"fill {x} {y} {z} {min(x + 31, x1)} {min(y + 23, y1)} {min(z + 31, z1)} {block}")


def plot():
    f = Path(f"/tmp/capella-plot-{PORT}")
    n = int(f.read_text()) if f.exists() else 0
    f.write_text(str(n + 1))
    return 1000 + (n % 40) * 260, 1000 + (n // 40) * 320


def place(plan, function):
    """Returns the world position of the building's origin."""
    x, z = plot()
    b = plan["bbox"]
    y = GROUND
    run(f"execute in minecraft:overworld run tp @a {x}.5 {y + 40} {z}.5 0 20")
    send("wait", ticks=15)
    m = 14
    # Far ends of long buildings lie in chunks the client has not asked for, where a fill would fail without a word.
    area = f"{x + b[0] - m} {z + min(b[2], 0) - m} {x + b[3] + m} {z + b[5] + m}"
    run("execute in minecraft:overworld run forceload add " + area)
    send("wait", ticks=20)
    if plan["harbour"]:
        depth = min(14, max(5, -b[1]))
        y = GROUND + depth
        fill(x + b[0] - m, GROUND, z - 12, x + b[3] + m, y - 1, z + b[5] + m, "grass_block")
        fill(x + b[0] - m + 1, GROUND, z + 1, x + b[3] + m - 1, y - 1, z + b[5] + m - 1, "water")
    elif plan["bridge"]:
        y = GROUND - b[1]
    elif b[1] < -3:
        y = GROUND - b[1]
        fill(x + b[0] - m, GROUND, z + b[2] - m, x + b[3] + m, y - 1, z + b[5] + m, "dirt")
        fill(x + b[0] - m, y - 1, z + b[2] - m, x + b[3] + m, y - 1, z + b[5] + m, "grass_block")
    if plan["bridge"]:
        fill(x - 1, y - 1, z - 1, x + 1, y - 1, z, "stone")
    send("messages", clear=True)
    run("gamemode creative @a")
    run(f"tp @a {x}.5 {y} {z}.5 0 0")
    send("wait", ticks=3)
    run(f"execute as @a at @s run tp @s {x}.5 {y} {z}.5 0 0")
    if function:
        pack = Path(f"/tmp/capella-pack-{PORT}")
        target = pack / "data/review/function/build.mcfunction"
        target.parent.mkdir(parents=True, exist_ok=True)
        (pack / "pack.mcmeta").write_text((Path(os.environ.get("BLOCK_SCRAPER_DIR", "../block-scraper")) / "examples/sample-datapack/pack.mcmeta").read_text())
        target.write_text(function.read_text())
        send("datapack", path=str(pack))
        run(f"execute positioned {x} {y} {z} run function review:build")
    else:
        run("execute as @p at @s run capella build " + plan["params"])
        for _ in range(60):
            send("wait", ticks=5)
            if "Built" in json.dumps(send("messages")):
                break
        else:
            print("warning: no 'Built' message", file=sys.stderr)
    run("gamemode spectator @a")
    send("wait", ticks=25)
    run("execute in minecraft:overworld run forceload remove " + area)
    return x, y, z


def shoot(path, x, y, z, yaw, pitch, wait=8):
    """Feet at y."""
    run(f"tp @a {x:.2f} {y:.2f} {z:.2f} {yaw:.1f} {pitch:.1f}")
    send("shot", path=str(path), wait=wait)
    for _ in range(4):
        # Nothing but sky in the middle: the chunks are not drawn yet.
        im = Image.open(path).convert("L")
        w, h = im.size
        if ImageStat.Stat(im.crop((w * 3 // 8, h // 5, w * 5 // 8, h * 4 // 5))).stddev[0] > 6:
            break
        send("shot", path=str(path), wait=30)


def aim(frm, to):
    dx, dy, dz = (to[i] - frm[i] for i in range(3))
    return math.degrees(math.atan2(-dx, dz)), -math.degrees(math.atan2(dy, math.hypot(dx, dz)))


def outside(plan, o, folder):
    b = plan["bbox"]
    c = [o[i] + (b[i] + b[i + 3] + 1) / 2 for i in range(3)]
    w, h, l = (b[i + 3] - b[i] + 1 for i in range(3))
    r = math.sqrt(w * w + h * h + l * l) / 2
    shots = []
    for name, sx, sz, up in (("front-left", 1, -1, .28), ("back-right", -1, 1, .55)):
        d = r / math.sin(math.radians(35)) * .74
        k = math.hypot(1, 1)
        eye = (c[0] + sx * d / k, max(o[1] + 2, c[1] + d * up), c[2] + sz * d / k)
        yaw, pitch = aim((eye[0], eye[1] + 1.62, eye[2]), c)
        shots.append((name, eye, yaw, pitch))
    for name, side in (("front", -1), ("side", 1)):
        half = max(h / 2, (w if side < 0 else l) / 2 / 1.7)
        d = half / math.tan(math.radians(35)) * 1.12
        eye = (c[0], c[1] - 1.6, c[2] - l / 2 - d) if side < 0 else (c[0] - w / 2 - d, c[1] - 1.6, c[2])
        eye = (eye[0], max(o[1] + .1, eye[1]), eye[2])
        yaw, pitch = aim((eye[0], eye[1] + 1.62, eye[2]), c)
        shots.append((name, eye, yaw, pitch))
    d = min(22, max(7, h * .6))
    shots.append(("approach", (o[0] + .5 + d * .45, o[1] + 0.05, o[2] + b[2] - d * .6), *aim((o[0] + .5 + d * .45, 1.6, o[2] + b[2] - d * .6), (o[0] + .5, 1.6 + min(9, h * .22), o[2] + .5))))
    out = []
    for name, eye, yaw, pitch in shots:
        p = folder / f"{name}.png"
        shoot(p, *eye, yaw, pitch, wait=12)
        out.append((name, p))
    return out


def inside(plan, o, folder, limit, true_light):
    run("effect clear @a" if true_light else "effect give @a night_vision infinite 0 true")
    rooms = plan["rooms"]
    # The biggest first, but one of every level before a second on any.
    by_level, order = {}, []
    for r in rooms:
        by_level.setdefault(r["y"], []).append(r)
    k = 0
    while len(order) < min(limit, len(rooms)):
        for y in sorted(by_level):
            if k < len(by_level[y]) and len(order) < limit:
                order.append(by_level[y][k])
        k += 1
    out = []
    for i, r in enumerate(sorted(order, key=lambda r: r["y"])):
        cx, cy, cz, yaw = r["cam"]
        p = folder / f"in{i:02d}.png"
        shoot(p, o[0] + cx, o[1] + cy, o[2] + cz, yaw, 8)
        out.append((f"y{r['y']} {r['cells']} cells{'' if r['roofed'] else ' open'}{'' if r['reached'] else ' UNREACHED'} cam {cx},{cy:.0f},{cz},{yaw:.0f}", p))
    run("effect clear @a")
    return out


def sheet(path, title, shots, cols=3, cell=640):
    font = ImageFont.load_default(17)
    ch = cell * 9 // 16
    rows = -(-len(shots) // cols)
    im = Image.new("RGB", (cols * cell, rows * (ch + 24) + 28), "#1b1b1b")
    d = ImageDraw.Draw(im)
    d.text((8, 4), title, fill="white", font=font)
    for i, (name, p) in enumerate(shots):
        x, y = i % cols * cell, 28 + i // cols * (ch + 24)
        im.paste(Image.open(p).convert("RGB").resize((cell, ch), Image.LANCZOS), (x, y + 24))
        d.text((x + 6, y + 2), name, fill="#ffd479", font=font)
    im.save(path, quality=86)


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("presets", nargs="+")
    a.add_argument("--seed", type=int, default=1)
    a.add_argument("--set", default="", help="settings over the preset's, e.g. width=13,stone=sandstone")
    a.add_argument("--tag", default="")
    a.add_argument("--out", default="shots")
    a.add_argument("--only", choices=("inside", "outside"))
    a.add_argument("--floors", type=int, default=9, help="most inside shots")
    a.add_argument("--true-light", action="store_true")
    a.add_argument("--cam", action="append", default=[], help="x,y,z,yaw,pitch instead of the planned shots")
    a.add_argument("--mod", action="store_true", help="build with the client's own mod, as a player would")
    a.add_argument("--time", type=int, default=5000, help="time of day, e.g. 18000 for night; give --true-light with it")
    a.add_argument("--keep", action="store_true", help="with --cam: shoot the building placed last, without placing it again")
    o = a.parse_args()
    last = Path(f"/tmp/capella-last-{PORT}-" + str(HERE).replace("/", "_"))
    lock = open(f"/tmp/capella-lock-{PORT}", "w")
    for preset in o.presets:
        function = None if o.mod else Path(f"/tmp/capella-build-{PORT}-{os.getpid()}.mcfunction")
        what = ["plan"] if o.mod else ["function", str(function)]
        plan = json.loads(subprocess.run([str(HERE / "run.sh"), *what, preset, str(o.seed), o.set], check=True, stdout=subprocess.PIPE, text=True).stdout)
        fcntl.flock(lock, fcntl.LOCK_EX)
        world()
        name = ("custom" if "=" in preset else preset) + (f"-{o.tag}" if o.tag else "")
        folder = Path(o.out).resolve() / name
        folder.mkdir(parents=True, exist_ok=True)
        if o.keep:
            at = tuple(json.loads(last.read_text()))
        else:
            at = place(plan, function)
            last.write_text(json.dumps(at))
        if o.time != 5000:
            run(f"time set {o.time}")
        shots = []
        if o.cam:
            run("gamemode spectator @a")
            run("effect clear @a" if o.true_light else "effect give @a night_vision infinite 0 true")
            for i, c in enumerate(o.cam):
                x, y, z, yaw, pitch = map(float, c.split(","))
                p = folder / f"cam{i:02d}.png"
                shoot(p, at[0] + x, at[1] + y, at[2] + z, yaw, pitch, wait=12)
                shots.append((c, p))
        else:
            if o.only != "inside":
                run("effect clear @a")
                shots += outside(plan, at, folder)
            if o.only != "outside":
                shots += inside(plan, at, folder, o.floors, o.true_light)
        fcntl.flock(lock, fcntl.LOCK_UN)
        if function:
            function.unlink(missing_ok=True)
        out = folder.parent / f"{name}{'-cam' if o.cam else ''}.jpg"
        sheet(out, f"{name}  seed {o.seed}  {o.set}  {plan['blocks']} blocks  at {at}", shots, cols=min(3, max(1, len(shots))))
        print(out)


main()
