# MiEx – Horizon Edition

Modificación no oficial de [MiEx, de Bram Stout Productions](https://github.com/BramStoutProductions/MiEx). Se conserva su licencia BSD de tres cláusulas. El código de esta edición parte de v2.0.0.experimental-34 y permite analizar mods .hmod y activar recursos estáticos de bloques de Horizon.

## Beta 0.1.1

Instala Java 21 de 64 bits con escritorio, guarda el JAR en una carpeta propia y ábrelo. La barra superior contiene Horizon Mods y el selector de tema. Midnight Blue está activado por defecto.

En la ventana principal abre **Horizon Mods → Import mods**, selecciona el archivo .hmod y pulsa **Apply to MiEx**. Espera el mensaje **Active pack**. Abre una copia del mundo Anvil y vuelve a exportar el área a un USD nuevo. Se admiten estados, modelos Java y texturas PNG estáticos compatibles. Conserva la carpeta resources junto a MiEx para mantener las rutas de las texturas.

La prueba de integración importa lamp y tile en Blender 5.0.1 mediante USD. El complemento opcional MiExHorizonClosest.py activa el filtrado de vecino más cercano para las texturas del paquete. Falta comprobar mundos reales en Blender. Unique Materials, entidades de Horizon, registros dinámicos y regiones nativas siguen pendientes.

- [Instalación, instrucciones para Windows y limitaciones](docs/beta-0.1.1.md)
- [Funcionamiento interno, compilación, ramas y pruebas](docs/arquitectura.md)
- [Historial de cambios](CHANGELOG.md)
- [Licencia](LICENSE)

Para compilar desde el código se necesita JDK 21 y Python 3.9 o posterior. Ejecuta el comando siguiente desde la raíz.

    python3 tools/build.py

El paquete ejecutable y su suma SHA-256 quedan en dist. El mod de prueba queda en build/horizon/midnight_demo.hmod. Para inspeccionar archivos sin activar recursos, abre el panel independiente con el siguiente comando.

    java -jar dist/MiEx-Horizon-Beta-0.1.1.jar --horizon-mods build/horizon/midnight_demo.hmod

## Créditos y descripción original de MiEx

La documentación original de MiEx se conserva a continuación. Sus enlaces de soporte y sus versiones corresponden al proyecto original.

![Header image](https://bramstout.nl/content/miex_main_artwork_logo.jpg)
MiEx is a modern Minecraft and Hytale World Exporter written in Java, originally created for use by Bram Stout Productions to help create sets for animations. It has also been used for animations in Minecraft Live and Element Animation videos. MiEx exports out worlds into USD (Universal Scene Description).

# Features
* Uses Minecraft's Resource Pack system for an accurate export of the world, and allowing it to export with custom resource packs (including custom models).
* Support for modded worlds.
* Support for Minecraft Bedrock Edition worlds and resource packs.
* Support for Hytale worlds and resource packs / mods.
* Exports worlds out into big chunks (called export chunks) which each are payloaded into your scene, allowing you to only load in specific parts of the world when animating, so that the world won't slow down your computer.
* Level-of-Detail system to reduce polygon count in the far background, making it feasable to have massive sets.
* Remove caves feature to reduce polygon count.
* Ability to export certain blocks as a new instance for each occurence of the block, making it easy to replace those block (like a chest or a door) with a rig of the block.
* Up to 3x faster rendering with ray tracers (like Renderman, Arnold, Redshift, and Cycles) due to a custom made raytracing optimiser.
* Face optimiser that combines faces into larger faces, whenever possible, in order to reduce polycount.
* Powerful material templating system.
* Support for pipeline integration.
* Option to separate the world out into a foreground section and a background section.
* Custom random noise generator for block model selection to make randomly rotated textures appear nicer to the eye.
* Support for maps in item frames.
* Support for biome colours, including biome blending.
* Support for animated textures.
* Support for random frame offsets on animated textures.
* Support for grouping textures together into atlases in order to reduce material count.
* Support for adding a random offset to certain blocks (like vegetation) to reproduce what happens in Minecraft.
* Support for connected textures using Optifine's CTM format.
* Support for a modifier system that runs per block or per face that can modify biome colours, vertex colour sets, and face normals.
And many more features!

MiEx currently supports worlds from Minecraft Java Edition 1.2.1 and later, Minecraft Bedrock Edition 1.17 and later, and all versions of Hytale.

# Installing and Using MiEx
MiEx is released as a stand-alone Jar file which contains all that it needs. For more information on how to use MiEx, please visit [our wiki!](https://github.com/BramStoutProductions/MiEx/wiki)

# Forum
Talk about MiEx, ask for help, help others, and share your creations on our [GitHub Discussions page!](https://github.com/BramStoutProductions/MiEx/discussions)

