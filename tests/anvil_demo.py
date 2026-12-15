"""Two isolated demo blocks in an artificial Anvil region, with a minimal offline Java parent."""
from pathlib import Path
import gzip
import json
import struct
import zlib


def string(s):
    b = s.encode("utf-8")
    return struct.pack(">H",len(b)) + b


def tag(t, key, value):
    return bytes([t]) + string(key) + value


def number(key, n):
    return tag(3,key,struct.pack(">i",n))


def compound(key, data):
    return tag(10,key,data + b"\0")


def items(name, t, entries):
    return tag(9,name,struct.pack(">Bi",t,len(entries)) + b"".join(entries))


def make_fixture():
    root = Path("world")
    region = root / "dimensions/minecraft/overworld/region"
    region.mkdir(parents=True,exist_ok=True)
    version = number("DataVersion",5023)
    level = compound("",compound("Data",version + tag(8,"LevelName",string("Demo"))))
    (root/"level.dat").write_bytes(gzip.compress(level))
    palette = [tag(8,"id",string(name))+b"\0"
               for name in ("minecraft:air","midnight_demo:lamp","midnight_demo:tile")]
    data = [0]*256
    data[4*16+4] = (1 << (4*4)) | (2 << (8*4))
    states = items("palette",10,palette) + tag(12,"data",struct.pack(">i256Q",256,*data))
    section = tag(1,"Y",b"\0") + compound("block_states",states)
    section += compound("biomes",items("palette",8,[string("minecraft:plains")])) + b"\0"
    chunk = version + number("xPos",0) + number("zPos",0) + number("yPos",0)
    chunk += tag(8,"Status",string("minecraft:full")) + items("sections",10,[section]) + items("block_entities",10,[])
    compressed = zlib.compress(compound("",chunk))
    sector = struct.pack(">iB",len(compressed)+1,2) + compressed
    assert len(sector)<=4096
    (region/"r.0.0.mca").write_bytes(struct.pack(">I",513).ljust(8192,b"\0")+sector.ljust(4096,b"\0"))
    base = Path("resources/base_resource_pack")
    models = base/"assets/minecraft/models/block"
    models.mkdir(parents=True,exist_ok=True)
    (base/"packInfo.json").write_text(json.dumps({"worldVersion":5023}))
    faces = {key: {"texture":"#all","cullface":key,"uv":[0,0,16,16]}
             for key in ("north","east","south","west","up","down")}
    (models/"cube_all.json").write_text(json.dumps({"elements":[{"from":[0,0,0],"to":[16,16,16],"faces":faces}]}))
    biomes = base/"data/minecraft/worldgen/biome"
    biomes.mkdir(parents=True,exist_ok=True)
    (biomes/"plains.json").write_text(json.dumps({"temperature":0.8,"downfall":0.4,"effects":{}}))
    Path("resources/ordinary_pack").mkdir(exist_ok=True)


if __name__ == "__main__":
    make_fixture()
