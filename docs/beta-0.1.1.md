## MiEx – Horizon Edition · Beta 0.1.1

Versión experimental no oficial basada en MiEx de Bram Stout Productions. Requiere Java de escritorio de 64 bits, versión 21 o posterior. Se compila con Java 21. Guarda el JAR en una carpeta con permisos de escritura. En Windows también puedes abrir una terminal en esa carpeta y ejecutar el siguiente comando.

    java -jar MiEx-Horizon-Beta-0.1.1.jar

### Qué cambia

La 0.1.0 podía reconocer los recursos del mod y luego exportar el mundo solo con el paquete base. Eso producía el aviso de blockstates ausentes para midnight_demo:lamp y midnight_demo:tile. El botón **Apply to MiEx** conecta los estados, modelos y texturas PNG estáticos compatibles con el lector Java de MiEx. Conserva los paquetes normales y vuelve a cargar los recursos del visor y del exportador. No ejecuta código del mod.

La plantilla UsdPreviewSurface incluida en MiEx se aplica a los espacios de nombres con texturas importadas. Así Blender recibe el PNG conectado al material de la muestra. La plantilla predeterminada de MaterialX dejaba ese material vacío en la prueba con Blender 5.0.1.

### Repetir la prueba

1. Cierra la beta anterior. Conserva tu carpeta resources. Si es la primera vez, deja que MiEx prepare su paquete base.
2. Abre **Horizon Mods → Import mods**. Elige el mismo midnight_demo.hmod de la beta anterior. La muestra adjunta es idéntica. Deja marcada la casilla Active.
3. Pulsa **Apply to MiEx** y espera el mensaje **Active pack**. En Resource Packs debe aparecer Horizon_ seguido de un código y también base_resource_pack. Check world solo analiza los metadatos.
4. Abre una copia del mundo Anvil donde colocaste ambos bloques. Selecciona una región que incluya sus alturas. Exporta con un nombre nuevo y conserva la carpeta de fragmentos y los archivos de materiales.
5. En una escena nueva de Blender usa **File → Import → Universal Scene Description** y elige el USD principal. En la prueba se usó escala 0,0625 para obtener una unidad por bloque. Activa la vista previa de material. Ambos tipos deben mostrar el patrón azul compartido. Si falla, revisa las líneas Missing blockstate, Missing model o Missing texture del log de esa ejecución.

Repite Apply to MiEx tras cambiar los mods. Si desmarcas todos, el botón pasa a llamarse Disable Horizon packs. La lista se conserva durante la sesión. Los archivos de recursos se guardan en resources/Horizon_… para que sigan funcionando los USD que los referencian. No borres esos archivos si dependes de ellos.

### Filtro de píxeles opcional en Blender 5

El importador USD nativo de Blender 5.0.1 usó Linear en la prueba. Si prefieres bordes nítidos, descarga **MiExHorizonClosest.py**. Antes de importar, abre **Edit → Preferences → Add-ons**, usa **Install from Disk** en el menú de la esquina y elige el archivo .py. Activa **MiEx Horizon Closest**. El complemento establece Closest en los nodos de imagen de la importación que apuntan a texturas dentro de los paquetes Horizon generados. También puedes ajustar el filtro manualmente en el nodo Image Texture. [Manual de complementos de Blender](https://docs.blender.org/manual/en/5.0/editors/preferences/addons.html).

### Límites conocidos

La prueba automática usa una región Anvil sintética, dos bloques separados y un modelo base mínimo. La importación automática en Blender 5.0.1 revisa 12 caras, escala, separación, UV y conexión del PNG de 16 × 16. Queda por comprobar tu guardado real y el resultado visual en Windows. Los dos bloques de la muestra usan la misma textura. Unique Materials, la emisión derivada de la luz del juego, entidades, modelos registrados por código y regiones nativas level.horizon.dat siguen pendientes. La ventana independiente --horizon-mods solo sirve para inspeccionar archivos.
