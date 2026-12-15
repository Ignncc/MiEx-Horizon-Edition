## MiEx – Horizon Edition · Beta 0.1.1

Versión experimental no oficial basada en MiEx de Bram Stout Productions. Requiere Java de escritorio de 64 bits, versión 21 o posterior. Se compila con Java 21. Guarda el JAR en una carpeta con permisos de escritura. En Windows también puedes abrir una terminal en esa carpeta y ejecutar el siguiente comando.

    java -jar MiEx-Horizon-Beta-0.1.1.jar

### Qué cambia

La 0.1.0 podía reconocer los recursos del mod y luego exportar el mundo solo con el paquete base. Eso producía el aviso de blockstates ausentes para midnight_demo:lamp y midnight_demo:tile. El botón **Apply to MiEx** conecta los estados, modelos y texturas PNG estáticos compatibles con el lector Java de MiEx. Conserva los paquetes normales y vuelve a cargar los recursos del visor y del exportador. No ejecuta código del mod.

### Repetir la prueba

1. Cierra la beta anterior. Conserva tu carpeta resources. Si es la primera vez, deja que MiEx prepare su paquete base.
2. Abre **Horizon Mods → Import mods**. Elige el mismo midnight_demo.hmod de la beta anterior. La muestra adjunta es idéntica. Deja marcada la casilla Active.
3. Pulsa **Apply to MiEx** y espera el mensaje **Active pack**. En Resource Packs debe aparecer Horizon_ seguido de un código y también base_resource_pack. Check world solo analiza los metadatos.
4. Abre una copia del mundo Anvil donde colocaste ambos bloques. Selecciona una región que incluya sus alturas. Exporta con un nombre nuevo y conserva la carpeta de fragmentos y los archivos de materiales.
5. Importa ese USD en una escena nueva de Blender y activa la vista previa de material. Ambos tipos deben mostrar el patrón azul compartido. Si falla, revisa las líneas Missing blockstate, Missing model o Missing texture del log de esa ejecución.

Repite Apply to MiEx tras cambiar los mods. Si desmarcas todos, el botón pasa a llamarse Disable Horizon packs. La lista se conserva durante la sesión. Los archivos de recursos se guardan en resources/Horizon_… para que sigan funcionando los USD que los referencian. No borres esos archivos si dependes de ellos.

### Límites conocidos

La prueba automática usa una región Anvil sintética, dos bloques separados y un modelo base mínimo. Queda por comprobar el resultado en mundos reales y en Blender. Los dos bloques de la muestra usan la misma textura. Unique Materials, la emisión derivada de la luz del juego, entidades, modelos registrados por código y regiones nativas level.horizon.dat siguen pendientes. La ventana independiente --horizon-mods solo sirve para inspeccionar archivos.
