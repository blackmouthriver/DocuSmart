# Revisión de interfaz de todas las herramientas — 2026-12-16

Alcance: las 70 herramientas que se abren por enlace (`WebToolLinks`) más los menús principales (Inicio, Biblioteca, Convertir, PDF, Ajustes). Teléfono: Motorola Edge 30 Neo (Android 14), vertical, tema de la app «Sistema». Capturas de cada pantalla vacía (estado inicial), en claro, más una pasada de las representativas con el teléfono en modo oscuro y con la app en Oscuro, acento verde azulado y letra grande. El anuncio superior no se vio porque la instalación nueva tiene los 3 días de Premium.

## Corregido en esta revisión

| # | Hallazgo | Arreglo |
|---|---|---|
| 1 | **Herramientas con la web embebida (25):** el banner azul bajaba unos 30 dp más que en el resto (la barra de estado se reservaba dos veces) | Se quitó el `statusBarsPadding()` de `WebToolScreen`; mismos márgenes que `UtilityScaffold` |
| 2 | **Tema de la web ≠ tema de la app:** la web seguía el modo oscuro del teléfono, así que con la app en claro salía una tarjeta oscura dentro de una pantalla clara (y al revés con la app en Oscuro y el teléfono en claro). El acento y el tamaño de letra tampoco coincidían | La app escribe `ds-appearance` (tema, acento, letra y fondo animado de la app) antes de cargar la página (`WebHostScripts.appearance`); comprobado en el Edge: claro, y oscuro con acento verde azulado. 2 pruebas unitarias fijan el formato que la web lee (`src/app/appearance.ts`) |
| 3 | Convertidor: «Toca para seleccionar **Imagen**» con mayúscula a mitad de frase | «imagen» en minúscula (no en alemán, donde los sustantivos llevan mayúscula) |

Con eso y lo de la entrega anterior, las herramientas con la web embebida ya traen banner azul con «Volver» e «Inicio», anuncio (oculto a Premium) y reciben las fotos que elige el usuario.

## Qué es homogéneo

- Menús principales y pestañas: mismo banner grande «Docu Smart», tarjetas con borde de acento y barra inferior.
- Utilidades, herramientas de imagen y las 25 web: banner grande con título y subtítulo, «Volver / Inicio», anuncio arriba.
- Colores, bordes y fondo con formas: iguales en las 70 pantallas; el acento y el modo oscuro se aplican igual a nativas y web.

## Diferencias que se dejaron (decisión de diseño, no fallo)

| Tema | Detalle | Propuesta |
|---|---|---|
| Encabezado de 3 estilos | Herramientas PDF y Crear QR usan banner compacto y «Volver a herramientas» (sin «Inicio»); el Convertidor muestra el sello de privacidad antes de la fila «‹ Imagen → PDF»; Utilidades/Imagen/Web muestran «Volver / Inicio» y luego el sello | Unificar en un único orden (banner → Volver/Inicio → sello) en una pasada de diseño aparte; toca 4 pantallas grandes con pruebas instrumentadas |
| Botón de elegir archivo | Utilidades e imagen: botón azul relleno «Elegir archivos»; PDF: botón con borde «Seleccionar PDF»; Convertidor: tarjeta «Toca para seleccionar»; web: zona punteada | Misma propuesta: un solo componente de selección |
| Tarjeta con el título repetido (web) | La herramienta web trae su propio título y las etiquetas de formato (WORD → PDF) dentro de la tarjeta, y el banner ya dice lo mismo | Lo resuelve la web con su «modo app» (`peticion-web-modo-app.md`): no mostrar el título cuando entra por la app |
| Sello de privacidad en la web | Las nativas muestran «Tu archivo no sale de tu dispositivo»; en las web el subtítulo del banner dice «Se procesa en tu dispositivo» | Basta con el subtítulo; se puede añadir el sello si se prefiere igual |
| Sin anuncio superior | Menús de seguridad (Contraseña PDF, Seguridad) y Papelera no tienen anuncio | Revisar con la política de anuncios de esas pantallas |

## Pendiente de ver

- Anuncio superior real (requiere cuenta sin Premium).
- Letra «Muy grande» en las 70 pantallas (se vio «Grande» en 3).
