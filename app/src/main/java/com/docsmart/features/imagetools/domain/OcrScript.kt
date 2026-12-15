package com.docsmart.features.imagetools.domain

/**
 * Sistemas de escritura que reconoce el OCR de ML Kit. El latino va dentro de la app; los demás los entrega Google
 * Play Services la primera vez (el modelo se instala solo y queda en el teléfono).
 */
enum class OcrScript(
    /** Si las palabras se separan con espacios: al unir las líneas de un párrafo se pone un espacio entre ellas. */
    val spacedWords: Boolean,
    /** Si hay que instalar su modelo desde Google Play Services antes de usarlo. */
    val needsModuleInstall: Boolean,
) {
    LATIN(spacedWords = true, needsModuleInstall = false),
    CHINESE(spacedWords = false, needsModuleInstall = true),
    JAPANESE(spacedWords = false, needsModuleInstall = true),
    KOREAN(spacedWords = true, needsModuleInstall = true),
    DEVANAGARI(spacedWords = true, needsModuleInstall = true),
}
