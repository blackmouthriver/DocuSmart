package com.docsmart.core.navegation

import android.net.Uri

sealed class NavRoutes(
    val route: String,
) {
    data object SplashMouthBlack : NavRoutes("splash_mouthblack")

    data object SplashDocuSmart : NavRoutes("splash_docusmart")

    data object Home : NavRoutes("home")

    data object Library : NavRoutes("library")

    data object Converter : NavRoutes(
        "converter?initialType={initialType}&initialFileUri={initialFileUri}" +
            "&initialFileCategory={initialFileCategory}",
    ) {
        // Acceso rápido "Img→PDF" de Home: abre el Convertidor con un tipo ya
        // preseleccionado (nombre de ConversionType, p.ej. "IMAGE_TO_PDF") en
        // vez del genérico -- evita que ese acceso termine siendo un segundo
        // botón "Convertir" idéntico al CTA principal, sin distinguirse en
        // nada. `initialType = null` (la entrada genérica) sigue funcionando
        // igual que antes.
        //
        // `initialFileUri`/`initialFileCategory` (backlog UX 2026-08-30,
        // HU-UX-02): atajo "Convertir" desde el menú "⋮" de un archivo ya
        // elegido -- a diferencia de `initialType`, acá no se fija un
        // `ConversionType` exacto (el archivo puede tener varios destinos
        // posibles, p.ej. un PDF puede ir a Imagen/TXT/Word/HTML), solo se
        // precarga el archivo para que quede adjunto en cuanto el usuario
        // elija cuál de esos destinos quiere, sin tener que volver a
        // buscarlo.
        fun createRoute(
            initialType: String? = null,
            initialFileUri: String? = null,
            initialFileCategory: String? = null,
        ): String {
            val params =
                buildList {
                    initialType?.let { add("initialType=$it") }
                    initialFileUri?.let { add("initialFileUri=${Uri.encode(it)}") }
                    initialFileCategory?.let { add("initialFileCategory=${Uri.encode(it)}") }
                }
            return if (params.isEmpty()) "converter" else "converter?${params.joinToString("&")}"
        }
    }

    /** Herramienta de la web embebida (features/webhost): `webtool/word-a-pdf`. */
    data object WebTool : NavRoutes("webtool/{tool}") {
        // La clave son letras minúsculas, números y guiones: no necesita codificarse (y esto corre en pruebas JVM).
        fun createRoute(tool: String): String = "webtool/$tool"
    }

    data object PdfTools : NavRoutes(
        "pdf_tools?initialTool={initialTool}&initialFileUri={initialFileUri}",
    ) {
        // Acceso directo a OCR/Firmar desde un archivo ya elegido (backlog
        // UX 2026-08-30/09-10, HU-42): salta el menú de herramientas y el
        // selector de PDF -- llega directo con la herramienta y el archivo
        // ya cargados. `initialTool` es el nombre del enum `PdfTool`
        // (p.ej. "OCR"/"SIGN"). `initialTool = null` (la entrada genérica
        // desde el menú principal) sigue funcionando igual que antes.
        fun createRoute(
            initialTool: String? = null,
            initialFileUri: String? = null,
        ): String {
            val params =
                buildList {
                    initialTool?.let { add("initialTool=$it") }
                    initialFileUri?.let { add("initialFileUri=${Uri.encode(it)}") }
                }
            return if (params.isEmpty()) "pdf_tools" else "pdf_tools?${params.joinToString("&")}"
        }
    }

    /** Botones de una categoria de herramientas (Organizar PDF, Imagen, QR...), como en la web. */
    data object ToolCategory : NavRoutes("category/{id}") {
        fun createRoute(id: String): String = "category/$id"
    }

    data object Settings : NavRoutes("settings")

    // Utilidades rápidas (paquete 3 del plan de actualización): menú y una pantalla por herramienta.
    data object Utilities : NavRoutes("utilities")

    data object UtilityHash : NavRoutes("util_hash")

    data object UtilityPassword : NavRoutes("util_password")

    data object UtilityCounter : NavRoutes("util_counter")

    data object UtilityRename : NavRoutes("util_rename")

    data object ImageCompress : NavRoutes("img_compress")

    data object ImageResize : NavRoutes("img_resize")

    data object ImageRotate : NavRoutes("img_rotate")

    data object ImageAdjust : NavRoutes("img_adjust")

    data object ImageRemoveBg : NavRoutes("img_remove_bg")

    data object ImageIdPhoto : NavRoutes("img_id_photo")

    data object ImageToText : NavRoutes("img_ocr")

    data object Summarize : NavRoutes("summarize")

    data object Archives : NavRoutes("archives")

    data object RotateVideo : NavRoutes("rotate-video")

    data object Premium : NavRoutes("premium")

    data object Scanner : NavRoutes("scanner")

    data object ScanResult : NavRoutes("scan_result")

    data object Security : NavRoutes("security")

    data object PdfPassword : NavRoutes("pdf_password") // ← NUEVA

    data object Study : NavRoutes("study?tab={tab}&openNoteId={openNoteId}") {
        // Acceso rápido a una pestaña específica de Estudio (Lectura=0,
        // Notas=1, Pomodoro=2) desde Home -- antes solo había un punto de
        // entrada genérico que siempre abría en Lectura.
        // `openNoteId` (backlog UX #52): abre directo la nota específica al
        // tocar su notificación de recordatorio de repaso, mismo mecanismo
        // que `Agenda.createRoute(openEventId)` (HU-65).
        fun createRoute(
            tab: Int = 0,
            openNoteId: String? = null,
        ): String {
            val base = "study?tab=$tab"
            return openNoteId?.let { "$base&openNoteId=${Uri.encode(it)}" } ?: base
        }
    }

    data object QrReader : NavRoutes("qr_reader")

    data object QrHistory : NavRoutes("qr_history") // HU-44

    data object QrCreator : NavRoutes(
        "qr_creator?initialFileUri={initialFileUri}&initialFileType={initialFileType}" +
            "&initialFileName={initialFileName}&initialText={initialText}",
    ) {
        // Acceso rápido "Crear QR" desde el menú "⋮" de un archivo ya elegido
        // (backlog UX 2026-08-30, HU-UX-01): salta el picker de contenido y
        // llega directo con el archivo adjunto. `initialFileType` es "image"
        // o "document" -- decide qué chip preseleccionar (Imagen/Documento),
        // ya que ambos comparten el mismo mecanismo de adjuntar un archivo.
        fun createRoute(
            initialFileUri: String? = null,
            initialFileType: String? = null,
            initialFileName: String? = null,
            initialText: String? = null,
        ): String {
            val params =
                buildList {
                    initialFileUri?.let { add("initialFileUri=${Uri.encode(it)}") }
                    initialFileType?.let { add("initialFileType=$it") }
                    initialFileName?.let { add("initialFileName=${Uri.encode(it)}") }
                    initialText?.let { add("initialText=${Uri.encode(it)}") }
                }
            return if (params.isEmpty()) "qr_creator" else "qr_creator?${params.joinToString("&")}"
        }
    }

    data object Onboarding : NavRoutes("onboarding")

    data object SecureFolder : NavRoutes("secure_folder?pendingFileUri={pendingFileUri}") {
        // Acceso directo "Mover a Carpeta Segura" desde un archivo ya
        // elegido (backlog UX 2026-08-30/09-10, HU-42): el archivo queda
        // pendiente y se mueve en cuanto el usuario desbloquea la Carpeta
        // Segura (PIN o biometría) -- no hay forma de saltarse ese
        // desbloqueo, es la protección misma de la función.
        // `pendingFileUri = null` (entrada normal desde Seguridad) sigue
        // funcionando igual que antes.
        fun createRoute(pendingFileUri: String? = null): String =
            pendingFileUri?.let { "secure_folder?pendingFileUri=${Uri.encode(it)}" } ?: "secure_folder"
    }

    data object Trash : NavRoutes("trash") // RF-VIS-07

    data object Agenda : NavRoutes("agenda?openEventId={openEventId}") {
        // HU-65: `openEventId` permite abrir directo el editor de un evento
        // puntual al tocar su notificación de recordatorio (AC3), en vez de
        // caer siempre en la lista genérica -- mismo mecanismo que
        // `Study.createRoute(tab)`.
        fun createRoute(openEventId: String? = null): String = openEventId?.let { "agenda?openEventId=${Uri.encode(it)}" } ?: "agenda"
    }

    data object Viewer : NavRoutes("viewer/{documentId}") {
        fun createRoute(documentId: String): String = "viewer/${Uri.encode(documentId)}"
    }
}
