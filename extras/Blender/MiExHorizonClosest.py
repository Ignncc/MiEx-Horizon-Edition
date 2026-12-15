"""Set nearest-neighbour filtering on MiEx Horizon PNG nodes during Blender USD import."""
import re

import bpy

bl_info = {
    "name": "MiEx Horizon Closest",
    "author": "MiEx Horizon Edition contributors",
    "version": (0, 1, 1),
    "blender": (5, 0, 0),
    "category": "Import-Export",
    "description": "Use Closest filtering for imported MiEx Horizon pack textures",
    "location": "File > Import > Universal Scene Description",
}

_PACK_IMAGE = re.compile(r"(?:^|/)Horizon_[0-9a-f]{20}/assets/[a-z0-9_.-]+/textures/.+\.png$")


class MiExHorizonClosest(bpy.types.USDHook):
    """Apply only to the materials mapped by the current USD import."""
    bl_idname = "miex_horizon_closest"
    bl_label = "MiEx Horizon Closest"

    @staticmethod
    def on_import(import_context):
        materials = set()
        for group in import_context.get_prim_map().values():
            for data in group:
                if isinstance(data, bpy.types.Material):
                    materials.add(data)
                elif isinstance(data, bpy.types.Object) and data.type == "MESH":
                    materials.update(data.data.materials)
        for material in materials:
            if not material or not material.node_tree:
                continue
            for node in material.node_tree.nodes:
                if node.type != "TEX_IMAGE" or not node.image:
                    continue
                path = bpy.path.abspath(node.image.filepath).replace("\\", "/")
                if _PACK_IMAGE.search(path):
                    node.interpolation = "Closest"
        return True


def register():
    bpy.utils.register_class(MiExHorizonClosest)


def unregister():
    bpy.utils.unregister_class(MiExHorizonClosest)


if __name__ == "__main__":
    register()
