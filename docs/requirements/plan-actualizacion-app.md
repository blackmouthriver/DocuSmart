# Plan de actualización de la app (paridad con la web)

Documento vivo. Empezado el 2026-11-26. La web se trabaja en **otro chat** y la app **aquí**, en paralelo. Complementa `plan-paridad-app-web-desktop.md` (auditoría, opciones y plan de lanzamiento conjunto), `revision-politicas-hibrido.md` (políticas) y `herramientas-matriz.json` (71 herramientas, una fila cada una).

## 1. Reglas de trabajo

1. **Todo se sube primero a la rama `claude/app-paridad`** (basada en `main`). Nada va a `main` sin aprobación explícita del propietario.
2. **No se crea una versión nueva** (`versionCode` 12, `versionName` 1.1.6) **hasta que todo funcione**: la versión se sube en el último paquete de trabajo, con la suite completa en verde en los dos teléfonos.
3. **Antes de cada sesión** se corre el informe de sincronización con la web (sección 3) y se anota en el registro (sección 6).
4. Cada herramienta nueva sale con pruebas unitarias, prueba en el Edge y el E22, App Link y su fila del contrato en `si` (cambio que se pasa al chat de la web).
5. Orden vigente: lo pequeño nativo primero, el anfitrión web solo si el spike pasa, y **políticas actualizadas antes de desplegar**.

## 2. Estado de la rama `claude/app-paridad`

| Contenido | Estado |
|---|---|
| Contrato de paridad (F1): `web-tool-parity.json` y `ToolParityContractTest` | En la rama, pruebas verdes |
| HEIC a JPG, imagen a GIF, imagen a ICO (codificadores propios) | En la rama, 206 pruebas verdes; **sin probar en teléfono** |
| PDF a Excel local | En la rama; pruebas verdes (la que fallaba era un error de la prueba, corregido); **sin probar en teléfono** |
| `screen.portrait` opcional (advertencia de Play de la 1.1.6) | En la rama |
| `scripts/generate_web_links.py` (regenera App Links desde la web) | En la rama |
| `scripts/web_sync_report.py`, `herramientas-matriz.json`, `web-sync-state.json` | En la rama |
| Versión | **1.1.6 (código 12), sin cambios** |

## 3. Cómo sincronizar con la web (cada sesión)

```bash
python -X utf8 scripts/web_sync_report.py            # informa
python -X utf8 scripts/web_sync_report.py --update   # informa y guarda la nueva base
```

El informe lee la rama `preproduccion` del repo `docusmart-web` (público) y dice: commits nuevos, herramientas nuevas o quitadas del catálogo, cambios del contrato de paridad, filas del backlog que pasaron a hechas y **herramientas sin clasificar** en la matriz de la app. Qué hacer con cada cosa:

| Aparece en el informe | Qué se hace aquí |
|---|---|
| Herramienta nueva en el catálogo | Agregar su fila a `herramientas-matriz.json` y decidir: nativa, embebida o solo web |
| Cambio de una herramienta que la app ya tiene | Revisar si la app debe replicarlo (p. ej. nuevos formatos, mejor fidelidad) |
| Cambio en la política de privacidad o en textos comunes | Copiar a `legal/` y a `strings.xml` |
| Cambio de límites, Premium o cuenta | Avisar al propietario: toca la decisión de límites |

## 4. Paquetes de trabajo

Estado: ⬜ pendiente · 🔄 en curso · ✅ hecho.

| # | Paquete | Qué incluye | Estado |
|---|---|---|---|
| **0** | **Estabilizar la rama** | Prueba de PDF a Excel corregida; convertidor + navegación: 226 pruebas verdes, ktlint y detekt en verde. Suite unitaria completa verde (1.748 pruebas, 2026-12-10), ktlint y detekt en verde. Falta: revisar el manifiesto fusionado | 🔄 |
| **1** | **Cumplimiento (políticas)** | Revisión hecha (`revision-politicas-hibrido.md`). Falta: pasar el texto de la política al chat de la web, revisar «Seguridad de los datos» y releer las políticas el día del envío | 🔄 |
| **2** | **Spike del anfitrión web** | Un WebView en una pantalla de prueba que sirva un build de la web empaquetado. Primera ronda en el Edge hecha (carga, selector de archivos, Comprimir PDF, OCR, descarga): **funciona**. Resultados y hallazgos en `spike-anfitrion-web.md`. Falta: E22, 7-Zip, modelos de IA, modo avión, peso del AAB. Decisión preliminar: ir, condicionada | 🔄 |
| **3** | **Rápidas nativas (S)** | Hecho: hash, generador de contraseñas, contador de palabras, renombrar archivos (`78e6970`), comprimir, redimensionar, girar/voltear y ajustar imagen (pantalla común `ImageToolScreen`, lógica pura en `features/imagetools`). También hecho en código: frase de contraseña y nivel de lectura (`b28e562`), imagen a texto (`f0795c8`), CSV a Excel (Convertidor, `CsvToExcelUseCase`) y resumir PDF (`features/summarizer`, port de `summarize.ts`). y comprimir ZIP y extraer ZIP/TAR/TGZ/GZ (`features/archives`, Utilidades). También girar video (`features/videotools`, Media3). Todo probado en el Edge el 2026-12-14. Enlaces de la web hechos en la app (42 herramientas; comprimir y extraer no se enlazan hasta tener 7Z, RAR y contraseña). Falta: comprobar que girar video conserva el audio | 🔄 |
| **4** | **Mostrar las conversiones ocultas** | Revisar la calidad de PDF a Word, Word, Excel y PowerPoint frente a la web (fuentes Unicode, fidelidad) y mostrarlas. Decisión del propietario pendiente (los App Links `word-a-pdf`, `excel-a-pdf` y `pdf-a-word` se quitaron en la rama porque en 1.1.6 abrían esas conversiones ocultas; al mostrarlas, volver a enlazarlas) **Revisión 2026-12-14 (Edge, documentos de ejemplo):** aptas Word a texto y PowerPoint a texto; Excel a CSV tras corregir que las celdas vacías corren las columnas (solo exporta la primera hoja). No aptas: Word a PDF (pierde en silencio cirílico, griego, chino y símbolos, además de formato e imágenes), Excel y PowerPoint a PDF (solo texto, sin tablas ni diseño), Excel a HTML (pierde todo el texto), Word a HTML y PDF a Word (sin tablas ni imágenes). `.ppt` y `.xls`→HTML dan error claro; `.doc` sin probar. La web tiene conversores propios más completos (`src/features/convert/core`), sin ejecutar en esta revisión. **Comprobado 2026-12-14 (test en el PC con el código real, igual al de producción):** la misma fuente borra en silencio cirílico, griego, chino, japonés, coreano, parte del polaco y símbolos en los apuntes de Estudio en PDF, el informe de Comparar PDF (en ruso desaparecen hasta los títulos), Numerar páginas (la plantilla en ruso, japonés, chino o coreano queda en números sueltos) y Editar texto (quita el original, no escribe el reemplazo y dice que funcionó). Marca de agua ya avisa. **Corregido 2026-12-15** con `PdfFontChain` (Inter de la app para latino, cirílico y griego; fuentes CJK y de símbolos del sistema Android para el resto; un carácter sin glifo sale como "?"). Probado en el PC y en el Edge. Al copiar texto de esos PDF, `ι` griega y algunos ideogramas salen como su variante equivalente (se ven bien). La marca de agua también usa ya la cadena (acepta cirílico, griego, chino, japonés y coreano; solo rechaza lo que ninguna fuente tiene, como los emoji). **Hecho 2026-12-14:** Excel a CSV corregido (columnas en su sitio, un CSV por hoja visible, fechas ISO, números sin formato y `;` donde la coma es decimal, como la web); visibles Word a texto, PowerPoint a texto y Excel a CSV, con enlace `/excel-a-csv`; probado en el Edge. Siguen ocultas las otras. **Hecho 2026-12-15 (paquete 5):** Word a PDF, Excel a PDF, PowerPoint a PDF y PDF a Word se muestran y se hacen con la herramienta de la web embebida (`features/webhost`), no con el conversor nativo; enlaces `/word-a-pdf`, `/excel-a-pdf`, `/powerpoint-a-pdf` y `/pdf-a-word` vueltos a poner. Probado en el Edge con documentos de ejemplo (tabla, listas, imagen, ruso, griego y chino conservados en Word a PDF). Word a HTML y Excel a HTML siguen ocultas (la web no los tiene) | ✅ |
| **5** | **Anfitrión web de producción** | Si el spike pasa: build web empaquetado, puente mínimo, lista de navegación permitida, sin AdSense ni pagos, manifiesto `herramientas.json` y banderas de Remote Config. **Hecho 2026-12-15 (primera parte):** pantalla `WebToolScreen` (`features/webhost`) que sirve el `dist` de la web desde los assets con `WebViewAssetLoader`; la tarea Gradle `syncWebAssets` copia solo lo que usan las 4 herramientas listadas en `app/webhost-tools.json` (23 MB sin comprimir, calculados sobre el `dist` local); puente `DocuSmartHost` que imita `window.Capacitor` (guardar y compartir) con el contrato que la web ya detecta; red externa bloqueada; estilo provisional que oculta cabecera, portada, SEO, pie, consentimiento, asistente, compartir la app, «¿Y ahora?», Drive y Dropbox. **Peso del AAB medido 2026-12-15** (`bundleRelease` con R8, mismo código, con y sin web empaquetada): 60,9 MB sin web y 75,0 MB con web, es decir **+14,1 MB** (la web son 582 archivos, 35,6 MB sin comprimir y 13,9 MB comprimidos: fuentes de PDF 5,5, scripts y estilos 3,8, pdfjs 1,8, páginas HTML de 12 idiomas 1,2, AVIF 1,1, qpdf 0,4). El objetivo del plan era ~25 MB, así que queda margen de unos 11 MB para el resto del paquete 6. Palanca más grande si hace falta recortar: las fuentes de PDF (`pdf-fonts`). **Sin conexión probado 2026-12-15** en el Edge 30 Neo con Wi-Fi y datos apagados (`ping` responde «Network is unreachable»; `cmd connectivity airplane-mode` solo cambia la bandera y no corta la red en este equipo): Word, Excel y PowerPoint a PDF, PDF a Word, PDF a PDF/A e imagen a AVIF convierten y guardan igual, sin registros de peticiones bloqueadas. **Memoria (Edge, 8 GB):** una conversión normal deja la app en ~335 MB de PSS; PDF a PowerPoint con un PDF de 60 páginas y 36 MB tardó ~3,5 min, sumó ~1,2 a 1,26 GB de RSS entre la app y los procesos del WebView y dio un .pptx de 103 MB. En un equipo de 4 GB eso es un riesgo real. **Si el proceso del WebView muere** (simulado con `Page.crash` por devtools) la app sigue viva y muestra «La herramienta se cerró por falta de memoria». Falta: **probar en el E22** (no estaba conectado), petición a la web de un «modo app» real (`peticion-web-modo-app.md`), manifiesto remoto y banderas, y las demás herramientas del paquete 6 | 🔄 |
| **6** | **Herramientas medianas y grandes** | Las que el reparto asignó a «embebido» (quitar fondo, foto tamaño documento, reparar PDF, quitar metadatos, hoja de vida, cuenta de cobro, PDF/A, 7Z/RAR, TIFF, AVIF, audio y video, audio a texto…), una por una. **Primer lote hecho 2026-12-15** (web embebida, tarjetas en Utilidades, App Links; probadas de punta a punta en el Edge con archivos de ejemplo): reparar PDF, quitar metadatos, PDF a PDF/A (el resultado lleva `pdfaid`), cuenta de cobro, hoja de vida, PDF a PowerPoint, TIFF a JPG, SVG a PNG, recortar imagen, marca de agua en imágenes (con texto en chino) y comparar textos. Se añaden editando `app/webhost-tools.json` y corriendo `scripts/generate_webhost_routes.py` (rutas y títulos en 12 idiomas desde el `dist` de la web), más una entrada en `WebToolCatalog` y en `WebToolLinks.ROUTES`; solo suman unos 4 MB sin comprimir. **AVIF hecho 2026-12-15:** `webhost-tools.json` admite una sección `engines` (por herramienta, fragmentos de `assets` permitidos y carpetas `dirs` completas) para motores que el empaquetado excluye por defecto; AVIF suma `avif_enc.wasm` (+4 MB, total 33 MB sin comprimir) y el archivo generado es un AVIF válido. **Selector de archivos:** `WebFileChooser` abre el selector de documentos cuando la página acepta SVG, TIFF o documentos (el de fotos de Android no los muestra) y deja la galería en las herramientas de imágenes. **Quitar fondo hecho 2026-12-15 (nativo, no embebido):** el modelo de la web pesa 90,6 MB (los ~12 MB eran el motor ONNX), así que se hizo con la segmentación de sujetos de ML Kit (`play-services-mlkit-subject-segmentation:16.0.0-beta1`, variante de Google Play Services: el modelo no viaja en el AAB, ~0 MB). Herramienta de imagen `ImageTool.REMOVE_BG` (tarjeta en Utilidades, enlace `/quitar-fondo`): fondo transparente (PNG), blanco, azul claro o gris claro (con formato a elegir); se procesa a 2048 px como máximo; `MlKitForegroundExtractor` instala el módulo con `ModuleInstall` la primera vez (sin eso fallaba con «modelo no disponible»; hace falta conexión una vez, luego va sin conexión) y los errores de modelo o de imagen sin sujeto tienen mensaje propio en 12 idiomas. Probado en el Edge: recorte limpio de una persona (sin bordes semitransparentes), fondo de color y error en una imagen lisa. Dependencia añadida a `gradle.lockfile` y `verification-metadata.xml`. Falta de este paquete: foto tamaño documento (puede reutilizar este recorte), 7-Zip/RAR, audio y video (ffmpeg), audio a texto (Whisper) y los límites de memoria en el E22 | 🔄 |
| **7** | **Mejoras de las existentes** | Sello de privacidad, «¿Y ahora?», lotes, OCR en más idiomas, editar texto existente, firma con certificado | ⬜ |
| **8** | **Pruebas completas** | Suite unitaria e instrumentada completa en el Edge y el E22, más recorrido manual de lo nuevo | ⬜ |
| **9** | **Cierre y lanzamiento** | **Aquí sí** subir `versionCode` y `versionName`; notas de versión; **al publicar**, pedir a la web que marque `si` en `toolParity.json` las herramientas de `PENDING_IN_WEB` (`ToolParityContractTest`) y recopiar el archivo; política y «Seguridad de los datos» publicadas; AAB firmado; prueba cerrada y despliegue gradual | ⬜ |

### Orden recomendado

`0` → `2` (en cuanto haya un teléfono conectado) → `3` en paralelo con `1` → `4` → si el spike pasó `5` y `6`, si no `6` en nativo → `7` → `8` → `9`.

El paquete 2 va temprano a propósito: es el que decide si el plan híbrido sigue en pie, y es mejor saberlo antes de construir el resto.

## 5. Decisiones abiertas

1. ~~Mostrar las 5 conversiones ocultas~~ Resuelta 2026-12-15: 4 con la web embebida; las 2 en HTML siguen ocultas.
2. **Audio y video en la app** (nativo, embebido o solo web).
3. **Manifiesto de herramientas, banderas de Remote Config y tren de versiones** cada 2 semanas.
4. Textos y reglas de **límites** y de **Premium compartido**: se deciden cuando la web los vaya a adoptar (decisión del 2026-11-26: la web adoptará los de la app al final).

## 6. Registro de sincronización con la web

| Fecha | Web (`preproduccion`) | Qué se vio | Qué se hizo aquí |
|---|---|---|---|
| 2026-11-26 | `5cbf8e81` | Base inicial: 71 herramientas en el catálogo, la matriz de la app las cubre todas | Se creó la matriz y el informe |
| 2026-11-26 (tarde) | `5cbf8e81` | Sin cambios en la web | Se corrigió la prueba de PDF a Excel (`55a6823`); spike del WebView en el Edge |
| 2026-12-09 | `21517c0a` | 71 herramientas en el catálogo; el informe no pudo comparar con la base `5cbf8e81` (GitHub responde 422: la base ya no está en la rama) | Imagen: comprimir, redimensionar, girar y ajustar; frase de contraseña y nivel de lectura; imagen a texto; CSV a Excel; resumir PDF. Se descartaron los cambios sin confirmar del 27-nov (respaldo fuera del repo) |
