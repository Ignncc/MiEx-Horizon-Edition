# Arquitectura y pruebas de la Beta 0.1.1

## Fuentes verificadas

La base es el [commit 631e9fc de MiEx](https://github.com/BramStoutProductions/MiEx/commit/631e9fc2fde8c749bf59d4c3495492e62a83ef6c), v2.0.0.experimental-34. El punto de entrada es nl.bramstout.mcworldexporter.MCWorldExporter. El proyecto incluye archivos de Eclipse y bibliotecas en libs. El nivel de lenguaje de Eclipse figura como 1.8. Para esta edición se eligió Java 21 de 64 bits. El proceso recompila todos los fuentes, copia los recursos internos y empaqueta las cuatro bibliotecas de ejecución. Se mantienen LICENSE, about.txt y los créditos del proyecto. No requiere un MiEx.jar previo.

El análisis de Horizon se basa en el [árbol de Rust 6a49824](https://github.com/horizon-rust/horizon/tree/6a498249efb5ff6489239d9f6daf645324b5762b). Las rutas enlazadas a continuación corresponden a esa revisión.

## Paquete y registro

El [manifiesto](https://github.com/horizon-rust/horizon/blob/6a498249efb5ff6489239d9f6daf645324b5762b/docs/modding/src/reference/manifest.md) está en la raíz del ZIP. La identidad procede de horizon-mod.toml. El [lector de contenido en Rust](https://github.com/horizon-rust/horizon/blob/6a498249efb5ff6489239d9f6daf645324b5762b/crates/horizon-mod-package/src/content.rs) deriva los nombres del espacio y la ruta. En la tabla, ns significa espacio de nombres y ruta puede incluir subcarpetas.

| Archivo en el paquete | Función | Clave del inventario |
| --- | --- | --- |
| data/ns/horizon/block/ruta.json | Declaración del bloque y plantilla | ns:ruta |
| data/ns/horizon/item/ruta.json | Objeto declarado explícitamente | ns:ruta |
| data/ns/horizon/entity_type/ruta.json | Tipo de entidad | ns:ruta |
| assets/ns/blockstates/ruta.json | Selección visual por estado | ns:ruta |
| assets/ns/models/block/ruta.json | Modelo de bloque en formato de recursos de Java | ns:block/ruta |
| assets/ns/textures/block/ruta.png | Imagen | ns:block/ruta |
| assets/ns/items/ruta.json | Definición visual de objeto | ns:ruta |

El lector de MiEx separa los registros. Un mismo nombre de bloque, estado e ítem es válido. Se señalan conflictos entre paquetes activos por espacio de nombres o por la misma clave del mismo registro. Las declaraciones en Rust o WASM y las referencias a JAR externos no se ejecutan ni se siguen. Un paquete que solo agrega comandos puede tener cero bloques. El manifiesto admite un subconjunto de TOML para metadatos. El inventario no sustituye al validador de Horizon ni acredita la firma del autor.

La vista previa usa el primer PNG pequeño que logra leer, con interpolación de vecino más cercano. Se eliminan metadatos auxiliares antes de decodificarlo. No se aplica la UV de un modelo a esa vista. Se limita el archivo a 128 MiB, el índice a 16.000 entradas, el contenido declarado a 384 MiB y la lectura de recursos a 96 MiB por mod. El manifiesto admite 128 KiB y cada JSON y PNG hasta 2 y 8 MiB respectivamente. Se validan rutas y CRC de los archivos procesados. La inspección inicial solo lee el archivo. Los archivos grandes o incompatibles pueden dar inventarios parciales. Se admiten 64 entradas de mods y 80.000 identificadores por sesión.

## Mundos y exportación

Los métodos setWorld, WorldAnvil, WorldBedrock y WorldHytale determinan el formato. El panel usa un lector acotado para comparar [registros de level.dat](https://github.com/horizon-rust/horizon/blob/6a498249efb5ff6489239d9f6daf645324b5762b/crates/horizon-client/src/save/level_mods.rs) antes de cargar regiones. En la raíz NBT lee horizon.ContentModList, horizon.BlockNamespaces, horizon.LastSavedCommit y fml.LoadingModList. Estos datos describen el conjunto de mods del guardado. No contienen el inventario de posiciones de cada bloque.

En Anvil, ChunkReader_2844_UP consulta sections, block_states y palette. Admite nombres en Name o id, propiedades en Properties o properties y entradas en forma de cadena. Los índices de la paleta local pasan por BlockRegistry. El identificador con su espacio de nombres y las propiedades se conservan para resolver blockstates y modelos. Los tipos de entidad del paquete se deben vincular por identificador con cada instancia guardada. Las transformaciones y poses solo se podrán exportar si hay datos suficientes para resolverlas.

El [almacenamiento nativo opcional](https://github.com/horizon-rust/horizon/blob/6a498249efb5ff6489239d9f6daf645324b5762b/crates/horizon-chunk-native/README.md) usa level.horizon.dat y un level.dat de protección. Su [códec](https://github.com/horizon-rust/horizon/blob/6a498249efb5ff6489239d9f6daf645324b5762b/crates/horizon-chunk-codec/format.md) requiere un lector específico. Se comprueban sus marcas antes de descargar el mundo abierto. No se convierte ni modifica el guardado.

ResourcePackJavaEdition ya implementa getBlockStateHandler, getModelHandler y getTexture. En la ventana principal, Apply to MiEx invoca HorizonPack en el hilo de tareas de MiEx. Se vuelve a leer cada paquete y se prepara una selección de recursos en un directorio temporal. Solo se copian JSON de blockstates y modelos, junto con PNG de hasta 4096 píxeles por lado. El conjunto admite hasta 256 MiB y 80.000 archivos. El lector ignora el código y los recursos de espacios no declarados. Se rechazan conflictos de espacio, rutas inseguras y cadenas de herencia cíclicas entre modelos del conjunto.

El nombre Horizon_ seguido de 20 dígitos hexadecimales proviene del SHA-256 del inventario de rutas y hashes. La caché se compara byte a byte al reutilizarla. Se guardan las texturas anteriores porque los USD pueden referenciarlas. El panel reemplaza la selección activa de paquetes administrados y conserva el orden de los demás. ResourcePacks.setActiveResourcePacks actualiza los registros, el visor y la selección del exportador. No hace falta editar la región Anvil. Un recurso faltante en un paquete externo sigue dependiendo de los diagnósticos de MiEx.

ChunkExporter.addFace recibe el nombre del bloque o el ID de la entidad y la textura resuelta. La identidad del futuro material debe conservar ambas cosas hasta el agrupamiento de mallas y la escritura USD. Mesh distingue texture de matTexture. Con Unique Materials activado habrá que incluir la identidad del recurso en la clave y mantener la reutilización entre instancias. El complemento de Blender en extras/Blender/BlenderAddon/MiExImport.py recorta las claves largas a 63 caracteres. Debe probarse el mapeo de nombres, incluidos dos puntos y colisiones, antes de prometer nombres idénticos. La validación de transparencias y emisión queda para pruebas con recursos reales.

### Blender

En Blender 5.0.1 se detectó una malla válida con un material vacío al importar el USD con la plantilla base MaterialX. La corrección usa la plantilla UsdPreviewSurface empaquetada en el JAR, con selección limitada a los espacios de nombres de las texturas del mod. Esta plantilla generada también forma parte del hash del paquete. El complemento opcional extras/Blender/MiExHorizonClosest.py utiliza [USDHook.on_import](https://docs.blender.org/api/5.0/bpy.types.USDHook.html) para recorrer los materiales de la importación y filtrar las rutas de PNG administradas. Las pruebas no utilizan el importador antiguo de MiEx.

## Interfaz

La interfaz usa Swing. MainWindow conserva ToolBar, ResourcePackManager, AdvancedSettingsPanel y la vista 2D. HorizonTheme instala una paleta Metal y devuelve el aspecto del sistema al escoger Original MiEx. La preferencia se guarda con java.util.prefs. El panel utiliza SwingWorker para procesar archivos fuera del hilo de eventos. Algunos controles pintados a mano y diálogos del sistema requieren pruebas visuales por plataforma.

## Compilación y ramas

Usa JDK 21 de 64 bits y Python 3.9 o superior desde la raíz del repositorio. Python solo interviene en la compilación y las herramientas de desarrollo. No hace falta instalar Gradle, Maven ni Rust. Se usan Gson 2.10.1, LevelDB 1.0.1 uber, BSON y aircompressor suministrados por la base.

    python3 tools/build.py
    java -jar dist/MiEx-Horizon-Beta-0.1.1.jar --horizon-version
    java -jar dist/MiEx-Horizon-Beta-0.1.1.jar --hmod-scan build/horizon/midnight_demo.hmod
    java -jar dist/MiEx-Horizon-Beta-0.1.1.jar --horizon-check CARPETA_DEL_MUNDO build/horizon/midnight_demo.hmod

El JAR y la suma se copian a dist después de las pruebas sin pantalla. La interfaz y el lector también se pueden abrir con --horizon-mods. Para los comandos de análisis, un fallo al leer un archivo retorna 2 y un conflicto entre paquetes retorna 1. Las advertencias y los informes de compatibilidad del mundo se imprimen y requieren interpretación.

La rama develop integra cambios revisados. main se reserva para versiones estables aprobadas. Usar feature/ y fix/ para cambios acotados. Revisar las nuevas versiones de upstream en ramas independientes. No hay fusiones automáticas. La rama de modelos y la de materiales se crearán cuando comience ese trabajo.

El flujo .github/workflows/horizon-beta.yml compila en Ubuntu y ejecuta una prueba de ventana con Xvfb. La compilación usa permiso de lectura y guarda artefactos 14 días. La publicación se activa al subir la etiqueta v0.1.1-beta en el fork, o cuando el propietario crea la rama release/v0.1.1-beta exactamente en la punta de develop. En el segundo caso, el flujo crea la etiqueta en el commit verificado. Las actualizaciones posteriores de esa rama no publican otra versión. Solo ese trabajo recibe escritura de contenidos y usa el token efímero de GitHub. La ejecución manual produce un artefacto de prueba. No publica versiones estables. El fork debe tener habilitadas las Actions y permitir esos permisos.

## Pruebas de regresión

PackTest comprueba la caché, los conflictos, la exclusión de WASM, la limpieza y el rechazo de referencias inválidas. En CI, tests/anvil_demo.py crea una región pequeña con los dos identificadores de la muestra y un padre cube_all mínimo. ExportTest importa el archivo por el panel Swing, acciona el botón, comprueba las dos posiciones, ejecuta Exporter.export y revisa las mallas, las UV, la ruta del PNG y la desactivación. Las instrucciones de ejecución en una carpeta aislada están en el workflow. En ramas de corrección y publicación y en la etiqueta beta, Actions comprueba el SHA-256 de Blender 5.0.1 para Linux y ejecuta tests/blender_demo.py con y sin el complemento. La prueba comprueba la cantidad de caras, las dimensiones del conjunto, los mapas UV, la imagen de 16 × 16 conectada y el filtrado opcional. Blender se descarga solo en CI.

## Evidencia local

| Comprobación | Resultado |
| --- | --- |
| JAR desde el código y ejecución de los comandos sin pantalla | 619 fuentes de aplicación, 5 fuentes de pruebas, 34 comprobaciones de HorizonTest y verificación adicional de recursos en PackTest |
| FinterEdit 0.2.0 y 0.4.0-beta.1 | Dos archivos reales. Se omitió el código y se informó el conflicto del espacio finteredit |
| [Soulbound RPG 2.2.1](https://github.com/Vlakolven/soulbound-rpg-horizon/tree/6c8fdaf92744f1d0576282fa8e318b32d01e3ad6/soulbound_rpg) | Se empaquetaron sus 228 archivos de contenido para la prueba. Se detectaron 8 bloques, 41 modelos y 41 texturas. No es una prueba de ejecución del juego |
| Muestra Midnight Demo | Dos identificadores de bloque, dos modelos y una textura compartida |
| [Región Java 1.21.1 de PrismarineJS](https://github.com/PrismarineJS/prismarine-provider-anvil/blob/0d45bd505788405293f52dc12306a78109faf260/test/fixtures/1.21.1/r.0.0.mca) | AnvilFixtureTest usa el lector NBT de MiEx. Se leyeron 225 chunks, 5400 secciones y 46 nombres de bloque. No se hizo una exportación completa |
| [Metadatos de prueba de MCA Selector](https://github.com/Querz/mcaselector/blob/ce8195bfeb0984a2a34b6ac6b560c76efc96e64c/src/main/resources/mapping/generator/level.dat) | Sin registros de mods, como se esperaba |
| Guardado con mods y marcas nativas | Casos sintéticos basados en los campos de Horizon. Falta una partida real |
| Swing | Panel renderizado sin pantalla y preferencia de tema comprobada. Falta validar la ventana completa, arrastrar archivos en Windows y el cambio en todos los diálogos |

La prueba externa de región se puede repetir con la muestra enlazada mediante el comando siguiente.

    java -cp dist/MiEx-Horizon-Beta-0.1.1.jar tests/AnvilFixtureTest.java RUTA_AL_ARCHIVO_MCA

Queda pendiente validar la exportación corregida con un guardado real de usuario y revisar manualmente el aspecto en Blender para Windows.
