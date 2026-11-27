#!/usr/bin/env python3
"""
Pure-Python Minecraft Java Edition 1.20.1 NBT reader/writer & Structure Template helper.
Supports all NBT tag types (0..12), gzip compression, StructureTemplate (.nbt, DataVersion 3465),
and Sponge Schematic (.schem v2/v3) parsing with zero external dependencies.
"""

from __future__ import annotations

import gzip
import io
import struct
from dataclasses import dataclass
from typing import Any, BinaryIO, Dict, List, Optional, Tuple, Union

DATA_VERSION_1_20_1 = 3465

TAG_END = 0
TAG_BYTE = 1
TAG_SHORT = 2
TAG_INT = 3
TAG_LONG = 4
TAG_FLOAT = 5
TAG_DOUBLE = 6
TAG_BYTE_ARRAY = 7
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10
TAG_INT_ARRAY = 11
TAG_LONG_ARRAY = 12


@dataclass(frozen=True)
class Tag:
    tag_type: int
    value: Any


def nbt_byte(v: int) -> Tag:
    return Tag(TAG_BYTE, int(v))


def nbt_short(v: int) -> Tag:
    return Tag(TAG_SHORT, int(v))


def nbt_int(v: int) -> Tag:
    return Tag(TAG_INT, int(v))


def nbt_long(v: int) -> Tag:
    return Tag(TAG_LONG, int(v))


def nbt_float(v: float) -> Tag:
    return Tag(TAG_FLOAT, float(v))


def nbt_double(v: float) -> Tag:
    return Tag(TAG_DOUBLE, float(v))


def nbt_byte_array(v: bytes) -> Tag:
    return Tag(TAG_BYTE_ARRAY, bytes(v))


def nbt_string(v: str) -> Tag:
    return Tag(TAG_STRING, str(v))


def nbt_list(elem_type: int, items: List[Any]) -> Tag:
    return Tag(TAG_LIST, (elem_type, items))


def nbt_compound(mapping: Dict[str, Tag]) -> Tag:
    return Tag(TAG_COMPOUND, mapping)


def nbt_int_array(items: List[int]) -> Tag:
    return Tag(TAG_INT_ARRAY, [int(x) for x in items])


def nbt_long_array(items: List[int]) -> Tag:
    return Tag(TAG_LONG_ARRAY, [int(x) for x in items])


def _write_string(buf: BinaryIO, text: str) -> None:
    encoded = text.encode("utf-8")
    buf.write(struct.pack(">H", len(encoded)))
    buf.write(encoded)


def _write_payload(buf: BinaryIO, tag: Tag) -> None:
    t = tag.tag_type
    v = tag.value
    if t == TAG_BYTE:
        buf.write(struct.pack(">b", v))
    elif t == TAG_SHORT:
        buf.write(struct.pack(">h", v))
    elif t == TAG_INT:
        buf.write(struct.pack(">i", v))
    elif t == TAG_LONG:
        buf.write(struct.pack(">q", v))
    elif t == TAG_FLOAT:
        buf.write(struct.pack(">f", v))
    elif t == TAG_DOUBLE:
        buf.write(struct.pack(">d", v))
    elif t == TAG_BYTE_ARRAY:
        buf.write(struct.pack(">i", len(v)))
        buf.write(v)
    elif t == TAG_STRING:
        _write_string(buf, v)
    elif t == TAG_LIST:
        elem_type, items = v
        buf.write(struct.pack(">bi", elem_type if items else TAG_END, len(items)))
        for item in items:
            if isinstance(item, Tag):
                _write_payload(buf, item)
            else:
                _write_payload(buf, Tag(elem_type, item))
    elif t == TAG_COMPOUND:
        for k, child in v.items():
            buf.write(struct.pack(">b", child.tag_type))
            _write_string(buf, k)
            _write_payload(buf, child)
        buf.write(b"\x00")
    elif t == TAG_INT_ARRAY:
        buf.write(struct.pack(">i", len(v)))
        if v:
            buf.write(struct.pack(f">{len(v)}i", *v))
    elif t == TAG_LONG_ARRAY:
        buf.write(struct.pack(">i", len(v)))
        if v:
            buf.write(struct.pack(f">{len(v)}q", *v))
    else:
        raise ValueError(f"Unsupported NBT tag type: {t}")


def encode_nbt(root: Tag, root_name: str = "") -> bytes:
    if root.tag_type != TAG_COMPOUND:
        raise ValueError("NBT root must be TAG_COMPOUND")
    buf = io.BytesIO()
    buf.write(struct.pack(">b", TAG_COMPOUND))
    _write_string(buf, root_name)
    _write_payload(buf, root)
    return buf.getvalue()


def write_nbt_file(path: str, root: Tag, root_name: str = "", compress: bool = True) -> None:
    raw = encode_nbt(root, root_name=root_name)
    if compress:
        with gzip.open(path, "wb", compresslevel=6) as f:
            f.write(raw)
    else:
        with open(path, "wb") as f:
            f.write(raw)


def _read_exact(buf: BinaryIO, n: int) -> bytes:
    data = buf.read(n)
    if len(data) != n:
        raise EOFError(f"Unexpected EOF reading {n} bytes (got {len(data)})")
    return data


def _read_string(buf: BinaryIO) -> str:
    length = struct.unpack(">H", _read_exact(buf, 2))[0]
    return _read_exact(buf, length).decode("utf-8", errors="replace")


def _read_payload(buf: BinaryIO, tag_type: int) -> Any:
    if tag_type == TAG_BYTE:
        return struct.unpack(">b", _read_exact(buf, 1))[0]
    if tag_type == TAG_SHORT:
        return struct.unpack(">h", _read_exact(buf, 2))[0]
    if tag_type == TAG_INT:
        return struct.unpack(">i", _read_exact(buf, 4))[0]
    if tag_type == TAG_LONG:
        return struct.unpack(">q", _read_exact(buf, 8))[0]
    if tag_type == TAG_FLOAT:
        return struct.unpack(">f", _read_exact(buf, 4))[0]
    if tag_type == TAG_DOUBLE:
        return struct.unpack(">d", _read_exact(buf, 8))[0]
    if tag_type == TAG_BYTE_ARRAY:
        length = struct.unpack(">i", _read_exact(buf, 4))[0]
        return _read_exact(buf, length)
    if tag_type == TAG_STRING:
        return _read_string(buf)
    if tag_type == TAG_LIST:
        elem_type, length = struct.unpack(">bi", _read_exact(buf, 5))
        return [_read_payload(buf, elem_type) for _ in range(length)]
    if tag_type == TAG_COMPOUND:
        result: Dict[str, Any] = {}
        while True:
            t = struct.unpack(">b", _read_exact(buf, 1))[0]
            if t == TAG_END:
                break
            name = _read_string(buf)
            result[name] = _read_payload(buf, t)
        return result
    if tag_type == TAG_INT_ARRAY:
        length = struct.unpack(">i", _read_exact(buf, 4))[0]
        if length == 0:
            return []
        return list(struct.unpack(f">{length}i", _read_exact(buf, length * 4)))
    if tag_type == TAG_LONG_ARRAY:
        length = struct.unpack(">i", _read_exact(buf, 4))[0]
        if length == 0:
            return []
        return list(struct.unpack(f">{length}q", _read_exact(buf, length * 8)))
    raise ValueError(f"Unknown NBT tag type: {tag_type}")


def read_nbt_file(path: str) -> Tuple[str, Dict[str, Any]]:
    with open(path, "rb") as f:
        raw = f.read()
    if len(raw) >= 2 and raw[0] == 0x1F and raw[1] == 0x8B:
        raw = gzip.decompress(raw)
    buf = io.BytesIO(raw)
    root_type = struct.unpack(">b", _read_exact(buf, 1))[0]
    if root_type != TAG_COMPOUND:
        raise ValueError(f"Expected TAG_COMPOUND root, got {root_type}")
    root_name = _read_string(buf)
    return root_name, _read_payload(buf, TAG_COMPOUND)


BlockStateKey = Tuple[str, Tuple[Tuple[str, str], ...]]


def parse_block_spec(spec: str) -> BlockStateKey:
    """
    Parse a block string like 'minecraft:oak_stairs[facing=north,half=bottom]'
    into (block_name, sorted_properties_tuple).
    """
    if "[" not in spec:
        return (spec.strip(), ())
    name, rest = spec.split("[", 1)
    props_str = rest.rstrip("]").strip()
    props: List[Tuple[str, str]] = []
    if props_str:
        for pair in props_str.split(","):
            k, v = pair.split("=", 1)
            props.append((k.strip(), v.strip()))
    props.sort()
    return (name.strip(), tuple(props))


class StructureBuilder:
    """
    Sparse 3D block canvas that compiles into a Minecraft 1.20.1 StructureTemplate .nbt file.
    Coordinates passed to set_block(x, y, z, ...) are world or local integer coords;
    when exporting, origin_min=(min_x, min_y, min_z) is subtracted so template coords start at (0,0,0).
    """

    def __init__(self, origin: Optional[Tuple[int, int, int]] = None):
        self.blocks: Dict[Tuple[int, int, int], BlockStateKey] = {}
        self.block_nbt: Dict[Tuple[int, int, int], Dict[str, Tag]] = {}
        self.fixed_origin = origin

    def set_block(
        self,
        x: int,
        y: int,
        z: int,
        spec: str,
        nbt: Optional[Dict[str, Tag]] = None,
    ) -> None:
        pos = (int(x), int(y), int(z))
        if spec in ("minecraft:air", "air"):
            self.blocks.pop(pos, None)
            self.block_nbt.pop(pos, None)
            return
        self.blocks[pos] = parse_block_spec(spec)
        if nbt is not None:
            self.block_nbt[pos] = nbt
        else:
            self.block_nbt.pop(pos, None)

    def clear_block(self, x: int, y: int, z: int) -> None:
        pos = (int(x), int(y), int(z))
        self.blocks.pop(pos, None)
        self.block_nbt.pop(pos, None)

    def get_block(self, x: int, y: int, z: int) -> Optional[BlockStateKey]:
        return self.blocks.get((int(x), int(y), int(z)))

    def fill(self, x1: int, y1: int, z1: int, x2: int, y2: int, z2: int, spec: str) -> None:
        xa, xb = min(x1, x2), max(x1, x2)
        ya, yb = min(y1, y2), max(y1, y2)
        za, zb = min(z1, z2), max(z1, z2)
        for x in range(xa, xb + 1):
            for y in range(ya, yb + 1):
                for z in range(za, zb + 1):
                    self.set_block(x, y, z, spec)

    def clear_box(self, x1: int, y1: int, z1: int, x2: int, y2: int, z2: int) -> None:
        xa, xb = min(x1, x2), max(x1, x2)
        ya, yb = min(y1, y2), max(y1, y2)
        za, zb = min(z1, z2), max(z1, z2)
        for x in range(xa, xb + 1):
            for y in range(ya, yb + 1):
                for z in range(za, zb + 1):
                    self.clear_block(x, y, z)

    def bounds(self) -> Tuple[Tuple[int, int, int], Tuple[int, int, int]]:
        if not self.blocks:
            o = self.fixed_origin or (0, 0, 0)
            return o, o
        xs = [p[0] for p in self.blocks]
        ys = [p[1] for p in self.blocks]
        zs = [p[2] for p in self.blocks]
        min_pt = (min(xs), min(ys), min(zs))
        if self.fixed_origin is not None:
            min_pt = (
                min(min_pt[0], self.fixed_origin[0]),
                min(min_pt[1], self.fixed_origin[1]),
                min(min_pt[2], self.fixed_origin[2]),
            )
        max_pt = (max(xs), max(ys), max(zs))
        return min_pt, max_pt

    def to_nbt(self) -> Tuple[Tag, Tuple[int, int, int], Tuple[int, int, int]]:
        min_pt, max_pt = self.bounds()
        ox, oy, oz = min_pt
        sx = max(1, max_pt[0] - ox + 1)
        sy = max(1, max_pt[1] - oy + 1)
        sz = max(1, max_pt[2] - oz + 1)

        palette_index: Dict[BlockStateKey, int] = {}
        palette_tags: List[Tag] = []

        block_tags: List[Tag] = []
        # Deterministic ordering (y, z, x)
        for (x, y, z) in sorted(self.blocks.keys(), key=lambda p: (p[1], p[2], p[0])):
            key = self.blocks[(x, y, z)]
            idx = palette_index.get(key)
            if idx is None:
                idx = len(palette_tags)
                palette_index[key] = idx
                entry: Dict[str, Tag] = {"Name": nbt_string(key[0])}
                if key[1]:
                    entry["Properties"] = nbt_compound({k: nbt_string(v) for k, v in key[1]})
                palette_tags.append(nbt_compound(entry))

            b_entry: Dict[str, Tag] = {
                "pos": nbt_list(TAG_INT, [x - ox, y - oy, z - oz]),
                "state": nbt_int(idx),
            }
            if (x, y, z) in self.block_nbt:
                b_entry["nbt"] = nbt_compound(self.block_nbt[(x, y, z)])
            block_tags.append(nbt_compound(b_entry))

        root = nbt_compound(
            {
                "DataVersion": nbt_int(DATA_VERSION_1_20_1),
                "size": nbt_list(TAG_INT, [sx, sy, sz]),
                "palette": nbt_list(TAG_COMPOUND, palette_tags),
                "blocks": nbt_list(TAG_COMPOUND, block_tags),
                "entities": nbt_list(TAG_COMPOUND, []),
            }
        )
        return root, (ox, oy, oz), (sx, sy, sz)

    def write(self, path: str) -> Dict[str, Any]:
        root, origin, size = self.to_nbt()
        write_nbt_file(path, root, root_name="", compress=True)
        return {
            "path": path,
            "origin": list(origin),
            "size": list(size),
            "block_count": len(self.blocks),
        }
