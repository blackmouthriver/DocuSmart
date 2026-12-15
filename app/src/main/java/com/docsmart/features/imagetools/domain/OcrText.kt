package com.docsmart.features.imagetools.domain

/** Arma el texto final a partir de los bloques que reconoce el OCR (un bloque = un párrafo visual de la imagen). */
object OcrText {
    private const val PARAGRAPH_GAP = "\n\n"

    /**
     * Un bloque: con [joinLines] las líneas de un mismo párrafo se unen con un espacio y una palabra cortada con guion
     * al final de la línea ("informa-" + "ción") se vuelve a pegar; sin él se respetan los saltos de línea.
     */
    fun paragraph(
        block: String,
        joinLines: Boolean,
        spacedWords: Boolean = true,
    ): String {
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (!joinLines) return lines.joinToString("\n")
        val out = StringBuilder()
        for (line in lines) {
            if (out.isEmpty()) {
                out.append(line)
                continue
            }
            val hyphenated = out.endsWith('-') && out.length > 1 && out[out.length - 2].isLetter()
            when {
                !hyphenated -> out.append(if (spacedWords) " " else "").append(line)
                line.first().isLowerCase() -> {
                    out.setLength(out.length - 1)
                    out.append(line)
                }
                else -> out.append(line)
            }
        }
        return out.toString()
    }

    /** Texto de varias imágenes: los párrafos de cada una separados por una línea en blanco. */
    fun render(
        pages: List<List<String>>,
        joinLines: Boolean,
        spacedWords: Boolean = true,
    ): String =
        pages
            .map { blocks -> blocks.map { paragraph(it, joinLines, spacedWords) }.filter { it.isNotEmpty() } }
            .filter { it.isNotEmpty() }
            .joinToString(PARAGRAPH_GAP) { it.joinToString(PARAGRAPH_GAP) }
}
