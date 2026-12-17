# Release 1.2.0 (versionCode 13) — resumen y lista de cierre

**Para tu revisión manual usa la guía [revision-manual-1.2.0.md](revision-manual-1.2.0.md).** Documento del paquete 9 del [plan de actualización](plan-actualizacion-app.md). Rama `claude/app-paridad` (44 commits sobre `main`, que sigue en 1.1.6 código 12). Fecha de preparación: 2026-12-16 (actualizado 2026-12-17). **Nada de esto está publicado**: falta la **revisión manual general del propietario**: hasta entonces **no se genera el AAB** ni se fusiona a `main`.

## 1. Qué cambia para el usuario

| Área | Cambio |
|---|---|
| Paridad con la web | 70 de las 71 herramientas de la web se abren desde la app: 45 nativas y 25 con la web embebida (sin conexión). Solo «Imagen a BMP» no tiene enlace propio (el Convertidor ya la hace) |
| Utilidades nuevas | Hash, generador de contraseñas y frase, contador de palabras, nivel de lectura, renombrar archivos, resumir PDF, imagen a texto (latino, chino, japonés, coreano y hindi), comprimir/redimensionar/girar/ajustar imagen, quitar fondo y foto tamaño documento, ZIP y extracción de ZIP, TAR, TGZ y GZ, girar video |
| Con la web embebida | Word, Excel y PowerPoint a PDF, PDF a Word, 7-Zip y RAR, audio y video (comprimir, convertir, recortar, unir, GIF, MP3), audio a texto, reparar PDF, quitar metadatos, PDF/A, hoja de vida, cuenta de cobro, editor visual de PDF y firma con certificado digital (.p12/.pfx) |
| Convertidor | HEIC a JPG, imagen a GIF e ICO, CSV a Excel, PDF a Excel, Word y PowerPoint a texto, Excel a CSV |
| Herramientas PDF | Lotes (hasta 3 gratis y 20 con Premium) en comprimir, rotar, numerar y marca de agua; «¿Y ahora?» al terminar; miniatura de la primera página y nombre real al elegir un PDF |
| PDF generados | Conservan cirílico, griego, chino, japonés, coreano y símbolos (antes los borraban en silencio); la marca de agua los acepta |
| Resultados de cualquier herramienta | «Compartir» y «Guardar en Drive, Dropbox u otra carpeta» (selector de archivos del sistema, sin conectarse a ninguna nube) |
| Crear código QR | Botón en contraseñas, hash, imagen a texto y resumen, con el texto ya cargado |
| Cargar archivos | Corregido: las herramientas con la web embebida que eligen fotos (marca de agua, comprimir imagen, etc.) no recibían la imagen elegida porque `FileChooserParams.parseResult` devolvía `null` con el selector de fotos de Android 14; ahora la app lee el resultado por sí misma |
| Escáner | Importar una foto desde la galería (mismas esquinas y recorte de fondo del escáner de Google); la miniatura muestra la hoja completa |
| Interfaz | Sello «Tu archivo no sale de tu dispositivo»; banner azul y anuncio superior (ocultos a Premium) también en las herramientas con la web embebida; los interruptores se activan tocando toda la fila |
| Interfaz unificada | Toda herramienta abierta lleva banner compacto con «Volver / Inicio» y un mismo botón de elegir archivo; los menús siguen con el banner grande (`revision-interfaz-2026-12-16.md`) |
| Smarthy | Asistente de la web en toda la app: botón flotante arrastrable animado (burbuja de presentación, flotación y guiños; quieto si el sistema apaga las animaciones), se puede apagar en Ajustes, y panel sin conexión; las herramientas que propone se abren como pantallas de la app (`smarthy-en-la-app.md`) |
| Inicio y navegación | «Todas las herramientas» en Inicio son 12 botones de categoría (como en la web) que abren sus herramientas; la barra inferior se ve en categorías y en todas las herramientas; banner de anuncio también en Contraseña PDF, Papelera y Carpeta Segura (solo con archivos) |
| Antes / Después y miniaturas | Como en la web: vista previa del archivo elegido y «Antes / Después» lado a lado con navegación de páginas en herramientas PDF, Convertidor (también lotes), Imagen, Imagen a texto, Resumir, Archivos y Girar video; miniaturas y nombres reales en Unir, Comparar, Hash, Renombrar y Papelera; candado en Contraseña PDF |
| Calificación | Aviso para calificar y comentar en Google Play tras usar una herramienta: a partir del 2.º uso, hasta 3 veces, con 7 días y 3 usos entre avisos; «Ya la califiqué» lo apaga |
| Manifiesto | `screen.portrait` pasa a opcional (aviso de Play Console de la 1.1.6) |

## 2. Calidad (Edge 30 Neo, Android 14)

| Prueba | Resultado |
|---|---|
| Unitarias | 1.874, 0 fallos |
| ktlint, detekt, lint | Sin errores |
| Instrumentadas | 814 de 814 (2026-12-16, con las 4 nuevas de `PickedUrisTest`). Hallazgo: el visor (`ViewerDocumentTypesTest`, `ViewerUseCasesTest`) cae de vez en cuando por errores internos de Compose (`SlotTable`, `performMeasureAndLayout`), 1 de cada 3 pasadas también con el código de antes; pasa al repetir |
| Instrumentadas tras inicio por categorías, barra inferior, Antes/Después y miniaturas (2026-12-17) | Suite completa en dos tandas: la primera (421) se cortó por el error interno de Compose ya conocido (`SlotWriter`) y las clases pendientes se repitieron aparte: 426 de 426. Se verificó en el teléfono: Unir PDFs (miniaturas y nombres reales), Contraseña PDF (candado), Comparar, Hash y Renombrar. **El visor se repite antes del AAB** |
| Moto E22 (poca RAM) | **Aplazada por el propietario**: sin probar la memoria de las herramientas de IA ni de la web embebida en ese teléfono |
| Peso del AAB | Medido el 2026-12-14 con la web embebida: +14,1 MB (de unos 59 MB). **Se vuelve a medir cuando se genere el AAB, tras tu revisión manual** |

## 3. Políticas y «Seguridad de los datos» (revisar el día del envío)

Comparado con 1.1.6, lo nuevo **no recolecta datos del usuario** ni pide permisos nuevos (el manifiesto solo cambia `screen.portrait`).

1. **Permisos:** ninguno nuevo. Los archivos se eligen con el selector del sistema y se guardan con el selector de «crear documento» o «elegir carpeta» (Drive y Dropbox salen como ubicaciones si están instalados).
2. **Datos recopilados:** el aviso de calificar guarda en el teléfono un contador y si ya calificó; no se envía a ningún servidor.
3. **Red:** las herramientas embebidas no hacen ninguna petición externa (el anfitrión bloquea todo lo que no sea su origen propio). **Excepción:** «Audio a texto» y la separación de voces descargan el modelo la primera vez desde `docusmart-modelos.pages.dev` (servidor propio en Cloudflare Pages): solo se baja el modelo y no se sube ningún archivo; el servidor ve la dirección IP como cualquier descarga. Mencionarlo en la política de privacidad.
4. **Código descargado:** los modelos son datos, no código ejecutable.
5. **Anuncios:** las herramientas embebidas muestran el banner nativo de la app (unidad `BANNER_TOOLS_ID`), no AdSense ni anuncios dentro del WebView.
6. **Ficha de Play:** actualizar descripción y capturas solo cuando se publique, y que lo anunciado coincida con lo que hace la app.
7. **Pendiente de los otros paquetes:** pasar el texto de la política de privacidad al chat de la web, revisar «Seguridad de los datos» y releer las políticas vigentes el día del envío.

## 4. Pasos del propietario para publicar

1. Revisar y aprobar la fusión de `claude/app-paridad` a `main` (no se hace sin tu aprobación explícita).
2. Cuando termines tu revisión manual, pídeme el AAB. Después etiquetar `v1.2.0` (el workflow `release.yml` construye el AAB firmado) o generarlo con `bundleRelease` en esta máquina (usa `keystore.properties`).
3. Subir el AAB a la prueba cerrada, actualizar «Seguridad de los datos» y la política de privacidad, y luego despliegue gradual.
4. **Al publicar,** avisar a la sesión de la web para que marque `si` en `toolParity.json` las herramientas de `PENDING_IN_WEB` y recopie el archivo; después quitarlas de la lista en `ToolParityContractTest`.
5. Crear en AdMob las unidades por pantalla si se quieren métricas separadas del banner de herramientas (hoy se reutilizan `BANNER_TOOLS_ID` y `BANNER_SECURITY_ID`, también en Papelera y Carpeta Segura).
6. **Backlog (no antes de publicar):** evitar que reinstalar la app renueve los 3 días de Premium (opciones y límites en la guía de revisión, sección 4).

## 5. Novedades para Play Console (borrador, español, ≤ 500 caracteres)

> • Herramientas nuevas: editor visual de PDF, firma con certificado, quitar fondo, foto tamaño documento, audio y video, 7-Zip y RAR.
> • Procesa varios PDF a la vez y guarda o comparte el resultado en Drive, Dropbox u otra carpeta.
> • Crea un código QR desde contraseñas, resúmenes y textos.
> • Importa fotos al escáner para recortar el fondo.
> • Los PDF conservan cirílico, griego, chino, japonés y coreano.
> • Nuevo asistente Smarthy: pregúntale cómo usar una herramienta y la abre por ti.

Para los demás idiomas, traducir este texto (la ficha de Play pide una versión por idioma).
