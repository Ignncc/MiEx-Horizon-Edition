"""Create an original two-block Horizon 0.2 content fixture with one shared 16x16 texture."""
import json
import struct
import sys
import zlib
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED


def chunk(kind, value):
    return struct.pack(">I", len(value)) + kind + value + struct.pack(">I", zlib.crc32(kind + value))


def tile():
    # PNG test pixels are defined exactly, including the edge and diagonal highlight.
    def pixel(x, y):
        edge = min(x, y, 15-x, 15-y)
        if edge == 0:
            return 0x131F33
        if edge == 1:
            return 0x3266BA if x+y < 16 else 0x233D61
        r = abs(2*x-15)+abs(2*y-15)
        return {2: 0xE2EAFF, 4: 0x83B4FF, 6: 0x3266BA, 12: 0x293B56}.get(r, 0x18273E)
    raw = b"".join(b"\0" + b"".join(pixel(x, y).to_bytes(3, "big") for x in range(16)) for y in range(16))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB",16,16,8,2,0,0,0))
            + chunk(b"IDAT",zlib.compress(raw,9)) + chunk(b"IEND",b""))


def generate(target):
    files = {
        "horizon-mod.toml": b'''id = "midnight_demo"
name = "Midnight Demo"
version = "0.1.0"
authors = []
api = "0.2"
side = "both"
capabilities = ["registries"]
''',
        "assets/midnight_demo/textures/block/tile.png": tile(),
    }
    lang = {}
    blocks = []
    for name, light in (("tile",0),("lamp",12)):
        identifier = "midnight_demo:" + name
        blocks.append(identifier)
        model = "midnight_demo:block/" + name
        lang["block.midnight_demo."+name] = "Midnight " + name.title()
        files["data/midnight_demo/horizon/block/"+name+".json"] = {
            "template":"minecraft:amethyst_block", "properties":{"hardness":2.0,"light":light}}
        files["assets/midnight_demo/blockstates/"+name+".json"] = {"variants":{"":{"model":model}}}
        files["assets/midnight_demo/models/block/"+name+".json"] = {
            "parent":"minecraft:block/cube_all", "textures":{"all":"midnight_demo:block/tile"}}
        files["assets/midnight_demo/items/"+name+".json"] = {"model":{"type":"minecraft:model","model":model}}
        files["data/midnight_demo/loot_table/blocks/"+name+".json"] = {
            "type":"minecraft:block","pools":[{"entries":[{"type":"minecraft:item","name":identifier}],"rolls":1}],
            "random_sequence":"midnight_demo:blocks/"+name}
    files["assets/midnight_demo/lang/en_us.json"] = lang
    files["data/minecraft/tags/block/mineable/pickaxe.json"] = {"values":blocks}
    with ZipFile(target,"w") as archive:
        for name, data in sorted(files.items()):
            entry = ZipInfo(name, (2000,1,1,0,0,0))
            entry.external_attr = 0o100644 << 16
            if not isinstance(data,bytes):
                data = json.dumps(data,indent=2).encode()
            archive.writestr(entry,data,compress_type=ZIP_DEFLATED)


if __name__ == "__main__":
    generate(Path(sys.argv[1]))
