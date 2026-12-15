# MiEx – Horizon Edition

Exporta mundos de Minecraft Horizon a Blender en formato USD. Esta edición no oficial de [MiEx](https://github.com/BramStoutProductions/MiEx) admite bloques con modelos y texturas estáticos de mods `.hmod` en mundos Anvil.

## Canales de descarga

| Canal | Versión | Acceso |
| --- | --- | --- |
| **Beta Builds** | 0.1.1 · Para pruebas | **[⬇ Descargar MiEx (.jar)](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/download/v0.1.1-beta/MiEx-Horizon-Beta-0.1.1.jar)** |
| **Stable Releases** | Aún sin versión estable | [Ver publicaciones](https://github.com/Ignncc/MiEx-Horizon-Edition/releases) |

[Ver todas las betas y sus cambios](BETAS.md)

## Instalación y uso

1. Abre el `.jar` con **Java 21 o posterior de 64 bits**.
2. En **Horizon Mods → Import mods**, selecciona los `.hmod` de tu mundo. Pulsa **Apply to MiEx** y espera a que aparezca **Active pack**.
3. Abre una copia del mundo, selecciona la zona y expórtala a un archivo `.usd` nuevo.
4. En Blender, usa **File → Import → Universal Scene Description** y elige el USD principal.

## Extras opcionales

| Archivo | Para qué sirve |
| --- | --- |
| [⬇ midnight_demo.hmod](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/download/v0.1.1-beta/midnight_demo.hmod) | Prueba la exportación con dos bloques que comparten una textura. |
| [⬇ MiExHorizonClosest.py](https://github.com/Ignncc/MiEx-Horizon-Edition/releases/download/v0.1.1-beta/MiExHorizonClosest.py) | Mantiene los píxeles nítidos en Blender 5. [Cómo instalarlo](BETAS.md#filtro-para-blender-5) |

## Créditos

**[Bram Stout Productions](https://github.com/BramStoutProductions/MiEx)** creó MiEx. [Ignncc](https://github.com/Ignncc) mantiene esta adaptación para Horizon.

[Guía original de MiEx](docs/MiEx-original.md) · [Licencia BSD de 3 cláusulas](LICENSE) · [Código de Horizon Edition](https://github.com/Ignncc/MiEx-Horizon-Edition/tree/develop)
