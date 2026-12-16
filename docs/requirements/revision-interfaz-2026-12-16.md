# Revisión de interfaz de todas las herramientas — 2026-12-16

Alcance: las 70 herramientas que se abren por enlace (`WebToolLinks`) más los menús principales (Inicio, Biblioteca, Convertir, PDF, Ajustes). Teléfono: Motorola Edge 30 Neo (Android 14), vertical, tema de la app «Sistema». Capturas de cada pantalla vacía (estado inicial), en claro, más una pasada de las representativas con el teléfono en modo oscuro y con la app en Oscuro, acento verde azulado y letra grande. El anuncio superior no se vio porque la instalación nueva tiene los 3 días de Premium.

## Corregido en esta revisión

| # | Hallazgo | Arreglo |
|---|---|---|
| 1 | **Herramientas con la web embebida (25):** el banner azul bajaba unos 30 dp más que en el resto (la barra de estado se reservaba dos veces) | Se quitó el `statusBarsPadding()` de `WebToolScreen`; mismos márgenes que `UtilityScaffold` |
| 2 | **Tema de la web ≠ tema de la app:** la web seguía el modo oscuro del teléfono, así que con la app en claro salía una tarjeta oscura dentro de una pantalla clara (y al revés con la app en Oscuro y el teléfono en claro). El acento y el tamaño de letra tampoco coincidían | La app escribe `ds-appearance` (tema, acento, letra y fondo animado de la app) antes de cargar la página (`WebHostScripts.appearance`); comprobado en el Edge: claro, y oscuro con acento verde azulado. 2 pruebas unitarias fijan el formato que la web lee (`src/app/appearance.ts`) |
| 3 | Convertidor: «Toca para seleccionar **Imagen**» con mayúscula a mitad de frase | «imagen» en minúscula (no en alemán, donde los sustantivos llevan mayúscula) |

Con eso y lo de la entrega anterior, las herramientas con la web embebida ya traen banner azul con «Volver» e «Inicio», anuncio (oculto a Premium) y reciben las fotos que elige el usuario.

## Unificado a pedido del propietario (2026-12-16, después de la revisión)

| Tema | Regla nueva |
|---|---|
| Encabezado | Menús = banner grande. **Toda herramienta abierta** (Utilidades, Imagen, Herramientas PDF con una herramienta elegida, Convertidor con una conversión elegida, Crear QR, Contraseña PDF y las 25 web) = banner **compacto** + fila «Volver / Inicio» + sello de privacidad si trabaja con archivos. «Volver a herramientas» se quitó: «Volver» del banner hace lo mismo |
| Elegir archivo | Un solo botón relleno (`FilePickButton`) en Utilidades, Imagen, PDF (estado sin archivo), Unir PDF, Convertidor y Contraseña PDF. Con el archivo ya elegido se conserva la tarjeta con miniatura y nombre. Las web mantienen su zona de arrastre (es de la web) |

## Qué es homogéneo

- Menús principales y pestañas: mismo banner grande «Docu Smart», tarjetas con borde de acento y barra inferior.
- Todas las herramientas abiertas (nativas y las 25 web): banner compacto con título y subtítulo, «Volver / Inicio», anuncio arriba y el mismo botón de elegir archivo (salvo la zona de arrastre propia de la web).
- Colores, bordes y fondo con formas: iguales en las 70 pantallas; el acento y el modo oscuro se aplican igual a nativas y web.

## Diferencias que se dejaron

| Tema | Detalle | Propuesta |
|---|---|---|
| Tarjeta con el título repetido (web) | La herramienta web trae su propio título y las etiquetas de formato (WORD → PDF) dentro de la tarjeta, y el banner ya dice lo mismo | Lo resuelve la web con su «modo app» (`peticion-web-modo-app.md`): no mostrar el título cuando entra por la app |
| Sello de privacidad en la web | Las nativas muestran «Tu archivo no sale de tu dispositivo»; en las web el subtítulo del banner dice «Se procesa en tu dispositivo» | Basta con el subtítulo; se puede añadir el sello si se prefiere igual |
| Sin anuncio superior | Menús de seguridad (Contraseña PDF, Seguridad) y Papelera no tienen anuncio | Revisar con la política de anuncios de esas pantallas |

## Pendiente de ver

- Anuncio superior real (requiere cuenta sin Premium).
- Letra «Muy grande» en las 70 pantallas (se vio «Grande» en 3).
