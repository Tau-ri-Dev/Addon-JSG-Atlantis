#!/usr/bin/env python3
"""
Generates the sample big structures used to test the big structure system.

Writes piece .nbt files + manifest.json into
    src/main/resources/data/jsg_atlantis/structures/big/<name>/
and the jigsaw annex templates into
    src/main/resources/data/jsg_atlantis/structures/big/annex/

Only the Python standard library is used. Run from anywhere:
    python tools/gen_sample_big_structures.py

Samples:
  test_city   300x72x300, pieces 48x48x48 (7x2x7 grid, last row/column partial).
              - wool floor, a different color per piece, glass on piece borders
              - perimeter wall, air cleared up to y=8 (removes terrain / trees)
              - corner marker (gold) + red arrow along local +X and blue arrow along local +Z (shows rotation)
              - central quartz tower, 70 tall, crossing the X seam at 144 and the vertical seam at y=48
              - chests with items in several pieces (block entity test)
              - upper layer contains only the tower -> most upper pieces are empty and skipped
              - jigsaw blocks on the outer walls (one exactly on the X=144 seam) and one facing into a courtyard
                that spans the X=240 seam, all pointing to the pool jsg_atlantis:big/test_annex
  test_small  100x30x100, pieces 48 (3x1x3), no jigsaws. Quick placement test.
  annex/*     small pool pieces: hut, tower, corridor (corridor has a second jigsaw for depth)
"""
import gzip
import io
import json
import os
import struct

DATA_VERSION = 3465  # 1.20.1
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "data", "jsg_atlantis", "structures", "big")

# ---------------------------------------------------------------- NBT writer
TAG_END, TAG_BYTE, TAG_SHORT, TAG_INT, TAG_LONG, TAG_FLOAT, TAG_DOUBLE, TAG_BYTE_ARRAY, TAG_STRING, TAG_LIST, TAG_COMPOUND = range(11)


class Byte(int):
    pass


class Int(int):
    pass


class NList(list):
    def __init__(self, tag_type, items=()):
        super().__init__(items)
        self.tag_type = tag_type


def _tag_type(v):
    if isinstance(v, Byte):
        return TAG_BYTE
    if isinstance(v, bool):
        return TAG_BYTE
    if isinstance(v, int):
        return TAG_INT
    if isinstance(v, str):
        return TAG_STRING
    if isinstance(v, NList):
        return TAG_LIST
    if isinstance(v, dict):
        return TAG_COMPOUND
    raise TypeError(type(v))


def _write_str(out, s):
    b = s.encode("utf-8")
    out.write(struct.pack(">H", len(b)))
    out.write(b)


def _write_payload(out, t, v):
    if t == TAG_BYTE:
        out.write(struct.pack(">b", int(v)))
    elif t == TAG_INT:
        out.write(struct.pack(">i", v))
    elif t == TAG_STRING:
        _write_str(out, v)
    elif t == TAG_LIST:
        out.write(struct.pack(">bi", v.tag_type if len(v) else TAG_END, len(v)))
        for item in v:
            _write_payload(out, v.tag_type, item)
    elif t == TAG_COMPOUND:
        for k, item in v.items():
            it = _tag_type(item)
            out.write(struct.pack(">b", it))
            _write_str(out, k)
            _write_payload(out, it, item)
        out.write(b"\x00")


def write_nbt(path, root):
    buf = io.BytesIO()
    buf.write(struct.pack(">b", TAG_COMPOUND))
    _write_str(buf, "")
    _write_payload(buf, TAG_COMPOUND, root)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.open(path, "wb", compresslevel=9) as f:
        f.write(buf.getvalue())


# ---------------------------------------------------------------- template model
class Block:
    """A block state (name + properties) with optional block entity NBT."""
    __slots__ = ("name", "props", "nbt")

    def __init__(self, name, props=None, nbt=None):
        self.name = name
        self.props = tuple(sorted((props or {}).items()))
        self.nbt = nbt

    def key(self):
        return self.name, self.props


AIR = Block("minecraft:air")
AIR_NAMES = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}


class Volume:
    """Sparse block volume. Positions not set are 'structure void' (not saved, keep the world)."""

    def __init__(self, sx, sy, sz):
        self.size = (sx, sy, sz)
        self.blocks = {}

    def set(self, x, y, z, block):
        sx, sy, sz = self.size
        if 0 <= x < sx and 0 <= y < sy and 0 <= z < sz:
            self.blocks[(x, y, z)] = block

    def fill(self, x0, y0, z0, x1, y1, z1, block):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, block)

    def to_template(self, x0=0, y0=0, z0=0, size=None):
        """Builds template NBT for the sub-box starting at (x0,y0,z0) with the given size."""
        sx, sy, sz = size or self.size
        palette, palette_index, blocks, solid = [], {}, [], False
        for (x, y, z), b in sorted(self.blocks.items(), key=lambda e: (e[0][1], e[0][0], e[0][2])):
            lx, ly, lz = x - x0, y - y0, z - z0
            if not (0 <= lx < sx and 0 <= ly < sy and 0 <= lz < sz):
                continue
            k = b.key()
            if k not in palette_index:
                palette_index[k] = len(palette)
                entry = {"Name": b.name}
                if b.props:
                    entry["Properties"] = {pk: str(pv) for pk, pv in b.props}
                palette.append(entry)
            entry = {"pos": NList(TAG_INT, [Int(lx), Int(ly), Int(lz)]), "state": Int(palette_index[k])}
            if b.nbt is not None:
                entry["nbt"] = b.nbt
            blocks.append(entry)
            if b.name not in AIR_NAMES:
                solid = True
        tag = {
            "DataVersion": Int(DATA_VERSION),
            "size": NList(TAG_INT, [Int(sx), Int(sy), Int(sz)]),
            "palette": NList(TAG_COMPOUND, palette),
            "blocks": NList(TAG_COMPOUND, blocks),
            "entities": NList(TAG_COMPOUND, []),
        }
        return tag, solid


# ---------------------------------------------------------------- helpers
def jigsaw(orientation, pool, name, target, final_state="minecraft:air"):
    nbt = {"id": "minecraft:jigsaw", "pool": pool, "name": name, "target": target,
           "joint": "aligned", "final_state": final_state}
    return Block("minecraft:jigsaw", {"orientation": orientation}, nbt)


def chest(items, facing="north"):
    nbt = {"id": "minecraft:chest", "Items": NList(TAG_COMPOUND, [
        {"Slot": Byte(i), "id": item, "Count": Byte(count)} for i, (item, count) in enumerate(items)])}
    return Block("minecraft:chest", {"facing": facing, "type": "single", "waterlogged": "false"}, nbt)


WOOL = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
        "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"]
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east"}


def save_big(name, volume, piece_size, jigsaws):
    out_dir = os.path.join(ROOT, name)
    os.makedirs(out_dir, exist_ok=True)
    for f in os.listdir(out_dir):
        if f.startswith("piece_") and f.endswith(".nbt"):
            os.remove(os.path.join(out_dir, f))
    sx, sy, sz = volume.size
    px, py, pz = piece_size
    pieces = []
    for iy in range((sy + py - 1) // py):
        for ix in range((sx + px - 1) // px):
            for iz in range((sz + pz - 1) // pz):
                x0, y0, z0 = ix * px, iy * py, iz * pz
                size = (min(px, sx - x0), min(py, sy - y0), min(pz, sz - z0))
                tag, solid = volume.to_template(x0, y0, z0, size)
                if not solid:
                    continue
                write_nbt(os.path.join(out_dir, f"piece_{ix}_{iy}_{iz}.nbt"), tag)
                pieces.append([ix, iy, iz])
    manifest = {"size": [sx, sy, sz], "piece_size": list(piece_size), "pieces": pieces, "jigsaws": jigsaws}
    with open(os.path.join(out_dir, "manifest.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(manifest, f, indent=2)
        f.write("\n")
    print(f"{name}: {len(pieces)} pieces written, {len(jigsaws)} jigsaws")


# ---------------------------------------------------------------- test_city
def build_city():
    S, H, P = 300, 72, 48
    v = Volume(S, H, S)
    stone = Block("minecraft:stone_bricks")
    glass = Block("minecraft:glass")
    glow = Block("minecraft:glowstone")
    quartz = Block("minecraft:quartz_block")

    # clear terrain above the floor (walls height)
    v.fill(0, 1, 0, S - 1, 8, S - 1, AIR)
    # floor: wool color per piece, glass on piece borders, glowstone dots
    for x in range(S):
        for z in range(S):
            if x % P == 0 or z % P == 0:
                b = glass
            elif x % 12 == 6 and z % 12 == 6:
                b = glow
            else:
                b = Block(f"minecraft:{WOOL[((x // P) * 7 + (z // P)) % 16]}_wool")
            v.set(x, 0, z, b)
    # perimeter wall
    for i in range(S):
        for y in range(1, 7):
            v.set(i, y, 0, stone)
            v.set(i, y, S - 1, stone)
            v.set(0, y, i, stone)
            v.set(S - 1, y, i, stone)
    # corner marker and rotation arrows (local +X red, local +Z blue)
    v.fill(1, 1, 1, 3, 3, 3, Block("minecraft:gold_block"))
    v.fill(4, 1, 2, 20, 1, 2, Block("minecraft:red_concrete"))
    v.set(19, 1, 1, Block("minecraft:red_concrete"))
    v.set(19, 1, 3, Block("minecraft:red_concrete"))
    v.fill(2, 1, 4, 2, 1, 20, Block("minecraft:blue_concrete"))
    v.set(1, 1, 19, Block("minecraft:blue_concrete"))
    v.set(3, 1, 19, Block("minecraft:blue_concrete"))
    # central tower: hollow cylinder r=8 around (150,150), crossing x=144 and y=48 seams
    cx = cz = 150
    for x in range(cx - 9, cx + 10):
        for z in range(cz - 9, cz + 10):
            d2 = (x - cx) ** 2 + (z - cz) ** 2
            if d2 <= 64:
                inner = d2 < 49
                for y in range(1, 71):
                    if not inner:
                        v.set(x, y, z, glass if y % 8 == 4 else quartz)
                    elif y % 12 == 0:
                        v.set(x, y, z, quartz)  # floors
                    else:
                        v.set(x, y, z, AIR)
    v.fill(cx - 1, 1, cz - 8, cx + 1, 3, cz - 8, AIR)  # door
    v.fill(cx - 3, 71, cz - 3, cx + 3, 71, cz + 3, Block("minecraft:sea_lantern"))
    # chests in some pieces
    loot = [("minecraft:diamond", 3), ("minecraft:bread", 16), ("minecraft:compass", 1)]
    for ix, iz in [(0, 0), (3, 3), (6, 6), (1, 5), (5, 1)]:
        v.set(ix * P + 24, 1, iz * P + 24, chest(loot))
    # courtyard across the x=240 seam: walls around x 210..270, z 30..80
    for x in range(210, 271):
        for y in range(1, 6):
            v.set(x, y, 30, stone)
            v.set(x, y, 80, stone)
    for z in range(30, 81):
        for y in range(1, 6):
            v.set(210, y, z, stone)
            v.set(270, y, z, stone)
    # no floor inside the courtyard (structure void, keeps the ground): it is space for the jigsaw pieces, which are
    # level with the city floor and can't overlap the structure's own blocks
    for x in range(211, 270):
        for z in range(31, 80):
            v.blocks.pop((x, 0, z), None)

    pool = "jsg_atlantis:big/test_annex"
    jigsaws = []

    def add_jigsaw(x, y, z, facing):
        # The jigsaw sits in the floor (like the annexes' entrance jigsaws), so connected pieces are level with it:
        # jigsaw connections join the two jigsaw blocks face to face at the same height.
        orientation = f"{facing}_up"
        floor = v.blocks[(x, y, z)].name
        v.set(x, y, z, jigsaw(orientation, pool, "jsg_atlantis:city_out", "jsg_atlantis:annex_in", floor))
        v.set(x, y + 1, z, AIR)  # 2 high doorway
        v.set(x, y + 2, z, AIR)
        jigsaws.append({"pos": [x, y, z], "orientation": orientation, "pool": pool,
                        "name": "jsg_atlantis:city_out", "target": "jsg_atlantis:annex_in",
                        "joint": "aligned", "final_state": floor})

    # outer walls (facing outwards)
    add_jigsaw(60, 0, 0, "north")
    add_jigsaw(230, 0, 0, "north")
    add_jigsaw(144, 0, S - 1, "south")  # exactly on the x=144 piece seam
    add_jigsaw(0, 0, 100, "west")
    add_jigsaw(S - 1, 0, 200, "east")
    # courtyard wall facing into the courtyard (east); the annex grows across the x=240 seam
    add_jigsaw(210, 0, 55, "east")

    save_big("test_city", v, (P, P, P), jigsaws)


# ---------------------------------------------------------------- test_small
def build_small():
    S, H = 100, 30
    v = Volume(S, H, S)
    v.fill(0, 1, 0, S - 1, 6, S - 1, AIR)
    for x in range(S):
        for z in range(S):
            v.set(x, 0, z, Block("minecraft:glass") if x % 48 == 0 or z % 48 == 0
                  else Block(f"minecraft:{WOOL[((x // 48) * 3 + z // 48) % 16]}_concrete"))
    for i in range(S):
        for y in range(1, 4):
            for (x, z) in ((i, 0), (i, S - 1), (0, i), (S - 1, i)):
                v.set(x, y, z, Block("minecraft:polished_andesite"))
    v.fill(1, 1, 1, 3, 3, 3, Block("minecraft:gold_block"))
    v.fill(4, 1, 2, 20, 1, 2, Block("minecraft:red_concrete"))
    v.fill(2, 1, 4, 2, 1, 20, Block("minecraft:blue_concrete"))
    v.fill(45, 1, 45, 54, 25, 54, Block("minecraft:smooth_stone"))  # pillar crossing the seam at 48
    v.set(30, 1, 30, chest([("minecraft:emerald", 5)]))
    save_big("test_small", v, (48, 48, 48), [])


# ---------------------------------------------------------------- annex pool pieces
def annex_in_jigsaw():
    # attaches to the city's jigsaws; final state keeps the floor intact
    return jigsaw("north_up", "minecraft:empty", "jsg_atlantis:annex_in", "minecraft:empty", "minecraft:stone_bricks")


def save_single(name, volume):
    tag, _ = volume.to_template()
    write_nbt(os.path.join(ROOT, "annex", name + ".nbt"), tag)
    print(f"annex/{name}: {volume.size}")


def build_annex():
    # hut 9x6x9, entrance jigsaw at (4,0,0) facing north (towards the parent)
    v = Volume(9, 6, 9)
    v.fill(0, 0, 0, 8, 0, 8, Block("minecraft:stone_bricks"))
    v.fill(0, 1, 0, 8, 4, 8, Block("minecraft:oak_planks"))
    v.fill(1, 1, 1, 7, 4, 7, AIR)
    v.fill(0, 5, 0, 8, 5, 8, Block("minecraft:dark_oak_planks"))
    v.fill(4, 1, 0, 4, 2, 0, AIR)
    v.set(4, 0, 0, annex_in_jigsaw())
    v.set(4, 1, 6, Block("minecraft:crafting_table"))
    save_single("hut", v)

    # tower 7x16x7
    v = Volume(7, 16, 7)
    v.fill(0, 0, 0, 6, 0, 6, Block("minecraft:stone_bricks"))
    v.fill(0, 1, 0, 6, 14, 6, Block("minecraft:cobblestone"))
    v.fill(1, 1, 1, 5, 14, 5, AIR)
    v.fill(0, 15, 0, 6, 15, 6, Block("minecraft:cobblestone_slab", {"type": "bottom", "waterlogged": "false"}))
    v.fill(3, 1, 0, 3, 2, 0, AIR)
    v.set(3, 0, 0, annex_in_jigsaw())
    v.set(3, 14, 3, Block("minecraft:glowstone"))
    save_single("tower", v)

    # corridor 5x5x14 with a second jigsaw at the far end -> tests depth
    v = Volume(5, 5, 14)
    v.fill(0, 0, 0, 4, 0, 13, Block("minecraft:polished_andesite"))
    v.fill(0, 1, 0, 4, 3, 13, Block("minecraft:andesite"))
    v.fill(1, 1, 0, 3, 3, 13, AIR)
    v.fill(0, 4, 0, 4, 4, 13, Block("minecraft:andesite_slab", {"type": "bottom", "waterlogged": "false"}))
    v.set(2, 0, 0, annex_in_jigsaw())
    v.set(2, 0, 13, jigsaw("south_up", "jsg_atlantis:big/test_annex", "jsg_atlantis:annex_out",
                           "jsg_atlantis:annex_in", "minecraft:polished_andesite"))
    save_single("corridor", v)


if __name__ == "__main__":
    build_city()
    build_small()
    build_annex()
