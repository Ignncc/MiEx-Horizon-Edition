"""Import the actual exported USD using Blender's own importer in background mode."""
from pathlib import Path
import sys
import bpy

scene = Path("build/horizon/isolated/demo.usd").resolve()
bpy.ops.wm.read_factory_settings(use_empty=True)
with_hook = "--check-closest" in sys.argv
if with_hook:
    sys.path.insert(0,str(Path("extras/Blender").resolve()))
    import MiExHorizonClosest as addon
    addon.register()
    untouched = bpy.data.materials.new("Existing material")
    untouched.use_nodes = True
    old_node = untouched.node_tree.nodes.new("ShaderNodeTexImage")
    old_node.image = bpy.data.images.load(str(next((scene.parent/"resources").glob(
        "Horizon_*/assets/midnight_demo/textures/block/tile.png"))))
    old_node.interpolation = "Linear"
    assert not addon._PACK_IMAGE.search("/resources/base_resource_pack/assets/minecraft/textures/block/stone.png")
print("Blender", bpy.app.version_string, "importing", scene, flush=True)
status = bpy.ops.wm.usd_import(filepath=str(scene), import_visible_only=False, scale=1/16)
assert "FINISHED" in status, status
bpy.context.view_layer.update()
objects = [o for o in bpy.context.scene.objects if o.type == 'MESH' and o.data.polygons]
print("Imported meshes", [(o.name,len(o.data.polygons)) for o in objects])
assert sum(len(o.data.polygons) for o in objects)==12, "Expected exactly two isolated cubes"
vertices = []
tiles = []
for obj in objects:
    data = obj.data
    uv = data.uv_layers.active
    assert uv and len(uv.data)==len(data.loops), "Missing UV map"
    for axis in range(2):
        values = [point.uv[axis] for point in uv.data]
        assert max(values)-min(values)>0.9, "Collapsed UVs"
    vertices.extend(obj.matrix_world @ v.co for v in data.vertices)
    for mat in data.materials:
        if not mat or not mat.node_tree:
            continue
        print("Material",mat.name, [n.type for n in mat.node_tree.nodes])
        for node in mat.node_tree.nodes:
            if node.type != "TEX_IMAGE" or not node.image:
                continue
            image = node.image
            path = Path(bpy.path.abspath(image.filepath))
            print("Blender image",path,tuple(image.size),node.interpolation)
            if path.as_posix().endswith("assets/midnight_demo/textures/block/tile.png"):
                assert path.is_file() and tuple(image.size)==(16,16)
                assert node.outputs["Color"].is_linked
                if with_hook:
                    assert node.interpolation=="Closest", "Horizon pixel filter was not applied"
                tiles.append(path)
span = sorted(round(max(v[i] for v in vertices)-min(v[i] for v in vertices),4) for i in range(3))
print("Blender world-space bounds", span)
assert span==[1,1,5], "Wrong relative placement or scale"
assert tiles, "Blender did not bind the shared demo PNG"
if with_hook:
    assert old_node.interpolation=="Linear", "Existing material was edited"
    addon.unregister()
    print("PASS Horizon Closest: new import only")
print("PASS Blender USD import: two cubes, scale and separation, UVs and a connected 16x16 PNG")
