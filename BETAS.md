# Beta Builds

[← Volver a MiEx – Horizon Edition](README.md)

## Beta 0.1.1 · Bloques de Horizon en Blender

**[⬇ Descargar MiEx-Horizon-Beta-0.1.1.jar](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/download/v0.1.1-beta/MiEx-Horizon-Beta-0.1.1.jar)** · [Notas de la versión](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/tag/v0.1.1-beta) · [SHA-256](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/download/v0.1.1-beta/MiEx-Horizon-Beta-0.1.1.jar.sha256)

Requiere Java 21 o posterior de 64 bits. Si vienes de la 0.1.0, conserva la carpeta `resources` y vuelve a exportar el mundo. Los archivos USD anteriores no se actualizan solos.

### Qué cambia

- **Apply to MiEx** carga los estados de bloque, modelos y texturas PNG compatibles del mod.
- La exportación conecta la textura al material de Blender mediante USD Preview Surface.
- Puedes desactivar los recursos de Horizon y mantener tus otros paquetes activos.

### Prueba rápida

1. Usa [midnight_demo.hmod](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/download/v0.1.1-beta/midnight_demo.hmod) en un mundo Anvil de prueba de Horizon. Coloca `midnight_demo:lamp` y `midnight_demo:tile` separados. Guarda y cierra el mundo.
2. Abre el JAR. En **Horizon Mods → Import mods**, elige el mismo archivo, marca **Active** y pulsa **Apply to MiEx**.
3. Cuando veas **Active pack**, abre una copia del mundo y exporta la zona que contiene ambos bloques. Conserva los archivos de materiales y la carpeta de fragmentos junto al USD.
4. Importa el USD principal en Blender y activa la vista previa de materiales. Ambos bloques deberían mostrar el mismo patrón azul.

Si faltan bloques, comprueba que en **Resource Packs** aparecen `Horizon_…` y `base_resource_pack`. **Check world** solo revisa los metadatos. Vuelve a pulsar **Apply to MiEx** después de cambiar la lista de mods.

### Filtro para Blender 5

Descarga [MiExHorizonClosest.py](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/download/v0.1.1-beta/MiExHorizonClosest.py). En **Edit → Preferences → Add-ons**, abre el menú, elige **Install from Disk** y selecciona el archivo. Activa **MiEx Horizon Closest** antes de importar el USD para aplicar el filtro `Closest` a las texturas del paquete de Horizon.

### Compatibilidad

[La prueba automática](https://github.com/Ignncc/MiEx-Horizon-Edition/actions/runs/49653189263) verificó ambos bloques en un mundo Anvil sintético y comprobó geometría, escala, separación, UV y textura en Blender 5.0.1. Falta validar más mundos reales.

Siguen pendientes los materiales independientes, la emisión de la lámpara, las entidades personalizadas, los modelos registrados por código y los mundos nativos con `level.horizon.dat`.

## Betas anteriores

| Versión | Alcance | Descarga |
| --- | --- | --- |
| [0.1.0](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/tag/v0.1.0-beta) | Tema Midnight Blue e inventario de mods. Los bloques personalizados quedan fuera del USD. | [⬇ JAR 0.1.0](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/download/v0.1.0-beta/MiEx-Horizon-Beta-0.1.jar) |

[Historial de cambios](https://github.com/Ignncc/MiEx-Horizon-Edition/blob/develop/CHANGELOG.md) · [Guía de compilación](https://github.com/Ignncc/MiEx-Horizon-Edition/blob/develop/docs/arquitectura.md)
