# Historial de MiEx – Horizon Edition

## 0.1.1-beta · Recursos estáticos en Anvil

- Se corrigió el paso del inventario de Horizon Mods al exportador. **Apply to MiEx** registra los estados de bloque, modelos y PNG de la selección y recarga los paquetes.
- Se preservan los paquetes normales y las texturas usadas por exportaciones anteriores. Se comprueban rutas, referencias cíclicas y conflictos antes de activar la selección.
- Plantilla UsdPreviewSurface para las texturas importadas y complemento opcional MiExHorizonClosest.py para mantener los píxeles nítidos.
- Prueba de regresión en GitHub Actions desde el panel de Swing hasta la importación USD en Blender 5.0.1 con los dos bloques de Midnight Demo.
- [Instalación y pasos para repetir la prueba](docs/beta-0.1.1.md).

## 0.1.0-beta · Inventario inicial

- Base de MiEx experimental-34. Se completaron las capacidades de LauncherSaveDir de acuerdo con LauncherSavesDirectory.
- Lector estático de paquetes .hmod, comprobación de referencias locales, límites de lectura y diagnóstico de conflictos.
- Comparación opcional con registros de level.dat. Aviso antes de abrir una carpeta nativa o en conversión.
- Panel Horizon Mods con importación múltiple, filtros, recarga, desactivación, retirada de la lista y vista previa PNG.
- Primer tema Midnight Blue para Swing con selector persistente. Barra superior desplazable en pantallas estrechas.
- Empaquetado del JAR, pruebas sin pantalla, prueba de ventana para CI, muestra de dos bloques y publicación beta condicionada a una etiqueta.

Las limitaciones y las instrucciones de uso se encuentran en [las notas de la beta](docs/beta-0.1.md).
