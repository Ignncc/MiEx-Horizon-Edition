# MiEx – Horizon Edition · Beta 0.1

Edición experimental y no oficial basada en MiEx v2.0.0.experimental-34 de Bram Stout Productions. Se distribuye bajo la licencia BSD de tres cláusulas de MiEx. Los avisos de las dependencias están incluidos en el JAR.

## Qué puedes probar

- Iniciar MiEx con Midnight Blue, cambiar a Original MiEx y comprobar que la selección se conserva al reiniciar.
- Importar varios archivos .hmod en Horizon Mods, arrastrarlos al panel, filtrar identificadores y ver la primera textura PNG pequeña que se pueda decodificar.
- Activar y desactivar entradas para revisar conflictos. Remove solo quita la entrada de la lista. Reload vuelve a leer los archivos.
- Usar Check world con una carpeta de mundo para comparar mods y espacios de nombres guardados con los activos. El análisis es de solo lectura. Si el mundo usa almacenamiento nativo, el programa muestra un aviso.
- Se completaron los métodos que faltaban en LauncherSaveDir para compilar la base de MiEx.

## Instalación y prueba en Windows

1. Usa Java 21 de 64 bits con soporte de escritorio. Guarda el JAR en una carpeta independiente con permisos de escritura. Conserva tu instalación de MiEx anterior.
2. Haz doble clic en el JAR o abre una terminal en esa carpeta y ejecuta el comando siguiente.

       java -jar MiEx-Horizon-Beta-0.1.jar

3. El primer inicio de MiEx puede requerir acceso a la instalación de Minecraft o descargar recursos base. Para probar únicamente el panel de mods, puedes omitir ese inicio.

       java -jar MiEx-Horizon-Beta-0.1.jar --horizon-mods

4. En Horizon Mods elige Import mods y selecciona midnight_demo.hmod. Deben aparecer dos bloques, dos modelos, una textura y cero entidades. Busca “lamp” para localizar midnight_demo:lamp. La muestra se diseñó para probar el lector. Su funcionamiento dentro del juego está pendiente de verificación.
5. Importa dos copias del mod con nombres de archivo distintos. Debe aparecer un conflicto. Desactiva una para resolverlo.
6. Con Check world selecciona la carpeta que contiene level.dat. Prueba con una copia cerrada de un mundo y comprueba la lista de recursos faltantes.

Para verificar el archivo con PowerShell, compara el resultado de este comando con la suma SHA-256 de la misma compilación.

    Get-FileHash .\MiEx-Horizon-Beta-0.1.jar -Algorithm SHA256

## Límites conocidos

- El panel analiza declaraciones estáticas. No ejecuta Rust, WASM ni JAR de terceros. Las declaraciones que solo existen al ejecutar un mod quedan fuera del inventario.
- Se detectan modelos y texturas. Esta beta todavía no conecta el inventario a la geometría ni a los materiales de la exportación. Unique Materials, variantes, entidades exportables y PBR siguen pendientes.
- La lista de mods dura una sesión. Los contadores reflejan archivos reconocidos, no instancias colocadas en el mundo. La vista previa corresponde a una textura, no al modelo renderizado.
- Los mundos nativos de Horizon y las conversiones incompletas se bloquean al abrirlos. La presencia de metadatos compatibles no garantiza que todas las regiones sean legibles.
- Quedan por comprobar la aplicación completa en Windows, las ventanas específicas de cada plataforma, el juego, un mundo modificado real y Blender. El verificador de actualizaciones original sigue apuntando a MiEx.
