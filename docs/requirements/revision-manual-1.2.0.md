# Guía para la revisión manual general — DocuSmart 1.2.0 (código 13)

**Fecha:** 2026-12-16 · **Rama:** `claude/app-paridad` (último commit `322e04b`) · **Estado:** nada publicado; el AAB **no** se genera hasta que termines esta revisión.

Cómo usarla: marca cada casilla al revisar. Lo que falle, anótalo con la pantalla y el idioma y se corrige antes del AAB. Resumen de cierre y políticas: [release-1.2.0-resumen.md](release-1.2.0-resumen.md). Revisión de interfaz: [revision-interfaz-2026-12-16.md](revision-interfaz-2026-12-16.md). Smarthy: [smarthy-en-la-app.md](smarthy-en-la-app.md).

## 0. Preparación

- [ ] Compilación de depuración instalada en el teléfono (`app/build/outputs/apk/debug/app-debug.apk`). La instalación nueva muestra la bienvenida: «Saltar».
- [ ] **Anuncios:** la instalación nueva trae **3 días de Premium** y oculta los anuncios. Para ver el banner superior hace falta una cuenta sin Premium.
- [ ] Revisar además con **modo avión** (las 25 herramientas web y Smarthy deben funcionar sin red) y con el tema Oscuro.

## 1. Lo nuevo de esta etapa (lo más importante)

### 1.1 Smarthy, el asistente (nuevo hoy)

- [ ] Botón redondo con la mascota, abajo a la derecha, en Inicio, Biblioteca, Convertir, PDF, Ajustes y en las herramientas.
- [ ] **No** aparece en el Visor, el Escáner, el lector de QR, Premium ni en el arranque/bienvenida.
- [ ] Se puede arrastrar y recuerda la posición al cambiar de pantalla; no queda inalcanzable al girar el teléfono.
- [ ] Al tocarlo abre el panel a pantalla completa, también en modo avión.
- [ ] Preguntar «cómo comprimo un PDF» → botón «Abrir Comprimir PDF» → abre la pantalla de la app (no el navegador).
- [ ] Con el teclado abierto, el campo de texto queda justo encima (sin hueco ni tapado).
- [ ] La X y «Atrás» cierran el panel y vuelves a la pantalla donde estabas.
- [ ] Dentro de Word → PDF las sugerencias hablan de Word. En herramientas nativas el panel abre «general» (limitación conocida, ver 4).
- [ ] Otro idioma (p. ej. inglés y japonés): el panel responde en ese idioma.
- [ ] **Ajustes → Apariencia → «Asistente Smarthy»:** apagarlo hace desaparecer el botón en todas las pantallas al instante; encenderlo lo devuelve. Viene activado y «Restablecer» lo vuelve a activar. La opción se conserva al cerrar y abrir la app.

### 1.2 Encabezados y botón de elegir archivo unificados

- [ ] Menús (Inicio, Biblioteca, Convertir, PDF, Ajustes): banner grande «Docu Smart».
- [ ] Toda herramienta abierta: banner **compacto** + «Volver / Inicio» + sello «Tu archivo no sale de tu dispositivo» (donde hay archivos).
- [ ] «Volver» deshace un paso (de una herramienta de PDF/Convertidor vuelve al menú de herramientas) e «Inicio» va a Inicio.
- [ ] Mismo botón azul para elegir archivo: Utilidades, Imagen, PDF, Unir PDF, Convertidor, Contraseña PDF. Con archivo elegido se ve la tarjeta con miniatura.
- [ ] Nada desordenado: botones alineados, colores y tarjetas iguales en nativas y web.

### 1.3 Herramientas con la web embebida (25)

Word, Excel y PowerPoint a PDF, PDF a Word, 7-Zip/RAR, audio y video, audio a texto, reparar PDF, quitar metadatos, PDF/A, hoja de vida, cuenta de cobro, editor visual de PDF, firma con certificado y más.

- [ ] El banner azul y el anuncio superior (si no eres Premium) se ven igual que en las nativas.
- [ ] **Cargar archivos:** elegir una **foto** (marca de agua, comprimir imagen, quitar fondo…) sí llega a la herramienta; elegir un documento también.
- [ ] Tema, acento y letra de la web coinciden con los de la app (claro, oscuro, un acento distinto, letra Grande).
- [ ] Al terminar: «Guardar», «Compartir» y «Guardar en Drive, Dropbox u otra carpeta» funcionan.
- [ ] Audio a texto / separar voces: la primera vez descarga el modelo (necesita red); después funciona sin conexión.
- [ ] Probar al menos: Word→PDF, PDF→Word, comprimir video, editor visual de PDF, firmar con certificado.

## 2. Lo que se hizo antes en este paquete (revisar de nuevo en el teléfono)

- [ ] **Paridad:** abrir enlaces `docusmart.online/<herramienta>` (desde el navegador del teléfono) abre la herramienta correcta en la app.
- [ ] **Utilidades:** hash, contraseñas y frase, contador de palabras, nivel de lectura, renombrar, resumir PDF, imagen a texto (latino, chino, japonés, coreano, hindi), comprimir/redimensionar/girar/ajustar imagen, quitar fondo, foto tamaño documento, ZIP/TAR/TGZ/GZ, girar video.
- [ ] **Convertidor:** HEIC a JPG, imagen a GIF e ICO, CSV a Excel, PDF a Excel, Word/PowerPoint a texto, Excel a CSV.
- [ ] **Herramientas PDF:** lotes (3 gratis, 20 con Premium) en comprimir, rotar, numerar y marca de agua; «¿Y ahora?» al terminar; miniatura y nombre real al elegir.
- [ ] **PDF con otros alfabetos:** cirílico, griego, chino, japonés, coreano no se pierden; la marca de agua los acepta.
- [ ] **Compartir / guardar:** cualquier resultado ofrece Compartir y «Guardar en Drive, Dropbox u otra carpeta».
- [ ] **Crear código QR:** botón en contraseñas, hash, imagen a texto y resumen, con el texto ya cargado.
- [ ] **Escáner:** importar foto de la galería (esquinas y recorte de fondo); la miniatura muestra la hoja completa.
- [ ] **Aviso de calificación:** tras el 2.º uso de una herramienta sale el aviso; «Ya la califiqué» lo apaga; no se repite antes de 7 días y 3 usos.
- [ ] **Interruptores de Ajustes:** se activan tocando toda la fila.

## 3. Pasada general (de punta a punta)

- [ ] Recorrer Inicio → Biblioteca → Convertir → PDF → Ajustes y abrir 8–10 herramientas al azar (mezcla de nativas y web).
- [ ] Giro de pantalla en 2–3 herramientas (nada se pierde ni se superpone con el botón de Smarthy).
- [ ] Letra **Muy grande** (Ajustes) en menús y 5 herramientas: nada cortado.
- [ ] Tema Oscuro y un acento distinto: sin textos ilegibles ni tarjetas claras dentro de pantallas oscuras.
- [ ] Cambiar el idioma de la app a 2 idiomas: títulos, botones y el panel de Smarthy.
- [ ] Probar una herramienta con **Premium** y otra **sin Premium** (límites y anuncios).
- [ ] Abrir un PDF desde otra app (Visor) y volver sin que quede una copia de Inicio debajo.

## 4. Límites y pendientes conocidos (no son fallos nuevos)

| Tema | Detalle |
|---|---|
| Contexto de Smarthy en herramientas nativas | Abre el panel general; el contexto por herramienta lo habilita la web (`?contexto=<slug>`). Dentro de las 25 web sí lo tiene |
| Título repetido en las herramientas web | La tarjeta web repite el título que ya dice el banner; lo resuelve el «modo app» de la web |
| Sin anuncio superior | Contraseña PDF (menú), Seguridad y Papelera no tienen banner (por revisar con la política de anuncios) |
| Anuncio real y letra «Muy grande» | Pendientes de ver en el teléfono: precisamente lo de esta revisión |
| Moto E22 (poca RAM) | Prueba aplazada por ti: no se sabe aún cómo se comportan la IA y la web embebida con poca memoria |
| Visor en las pruebas automáticas | Cae de vez en cuando por errores internos de Compose y pasa al repetir (ya pasaba antes) |
| Peso del AAB | Medido el 2026-12-14: +14,1 MB (de unos 59 MB); Smarthy suma unos 7,6 MB sin comprimir. Se vuelve a medir al generar el AAB |
| Textos «en tu navegador» | En Smarthy y en audio/video de la web dicen «navegador»; la web debe decir «dispositivo» en la app |

## 5. Estado de calidad hoy

| Prueba | Resultado |
|---|---|
| ktlint, detekt, lint | Sin errores |
| Unitarias | 1.852, 0 fallos |
| Instrumentadas (Edge 30 Neo, Android 14) | 814 de 814 antes de los cambios de interfaz; después de la unificación 716 sin el visor (1 prueba del Convertidor adaptada y repetida: 15 de 15); después de Smarthy, web embebida + núcleo: 121 de 121. **No se repitió la suite completa ni el visor tras los últimos cambios**; se repite antes del AAB |

## 6. Después de tu revisión

1. Me dices qué corregir (o «todo bien»).
2. Repito la suite completa (incluido el visor) y, si quieres, la prueba en el Moto E22.
3. Genero el AAB y mido su peso.
4. Tú decides la fusión a `main` y la subida a la prueba cerrada (no se hace sin tu aprobación). Al publicar, avisar a la sesión de la web para marcar `si` las herramientas de `PENDING_IN_WEB` en `toolParity.json`, y actualizar la política de privacidad y «Seguridad de los datos» (modelo de audio, Smarthy en el dispositivo).
