package com.docsmart.features.converter.domain.usecase

/**
 * CSV a hoja de Excel (paridad con `csv.ts` de la web): lee comillas, saltos de linea dentro de los campos y
 * cualquier separador (coma, punto y coma, tabulacion o barra). Los numeros se guardan como numeros, salvo los que
 * se danarian al hacerlo (ceros a la izquierda, telefonos, mas de 15 cifras).
 */
internal object CsvTable {
    val DELIMITERS = listOf(',', ';', '\t', '|')

    private const val BOM = '\uFEFF'
    private const val SAMPLE_CHARS = 20_000
    private const val SAMPLE_LINES = 10
    private const val MAX_EXACT_DIGITS = 15
    private val INNER_SPACE = Regex("""\d\s+\d""")
    private val LEADING_ZERO = Regex("""^[-−(]?\s*0\d""")
    private val CURRENCY_LEAD = Regex("""^[^\d-]{0,4}""")

    // Miles con espacio y, ademas, decimales o moneda: "1 234,56", "1 500 $".
    private val SPACED_AMOUNT =
        Regex("""^[^\d]{0,4}\d{1,3}(?:\s\d{3})+(?:[.,]\d{1,2}\s?[^\d]{0,4}|\s?[^\d\s]{1,4})$""")

    private fun stripBom(text: String): String = if (text.startsWith(BOM)) text.substring(1) else text

    /** Las primeras lineas con datos, fuera de las comillas. */
    private fun sampleLines(text: String): List<String> {
        val lines = ArrayList<String>()
        val current = StringBuilder()
        var quoted = false
        for (ch in stripBom(text).take(SAMPLE_CHARS)) {
            if (ch == '"') quoted = !quoted
            if (ch == '\n' && !quoted) {
                if (current.isNotBlank()) lines.add(current.toString())
                current.setLength(0)
                if (lines.size >= SAMPLE_LINES) return lines
            } else if (!quoted) {
                current.append(ch)
            }
        }
        if (current.isNotBlank()) lines.add(current.toString())
        return lines
    }

    /** Separador mas probable: el que aparece el mismo numero de veces (y mas) en las primeras lineas. */
    fun detectDelimiter(text: String): Char {
        val lines = sampleLines(text).take(SAMPLE_LINES)
        var best = ','
        var bestScore = 0.0
        for (d in DELIMITERS) {
            val counts = lines.map { line -> line.count { it == d } }
            if (counts.isEmpty() || counts[0] == 0) continue
            val consistent = counts.count { it == counts[0] }.toDouble() / counts.size
            val score = counts[0] * consistent * consistent
            if (score > bestScore) {
                best = d
                bestScore = score
            }
        }
        return best
    }

    /** Filas de un CSV (RFC 4180): comillas dobles, "" como comilla y saltos de linea dentro de comillas. */
    fun parse(
        text: String,
        delimiter: Char = detectDelimiter(text),
    ): List<List<String>> = CsvReader(stripBom(text), delimiter).read()

    /**
     * ¿Se puede guardar como numero sin perder nada? No si tiene ceros a la izquierda (cedulas, codigos), espacios
     * internos (telefonos) o mas de 15 cifras (Excel las redondea). El espacio si vale como separador de miles
     * cuando se ve que es un monto y no un telefono.
     */
    fun asNumber(raw: String): Pair<Double, NumFormat>? {
        val t = raw.trim().replace(' ', ' ').replace(' ', ' ')
        val risky = t.isEmpty() || isRisky(t)
        return if (risky) null else NumberParser.parse(t)
    }

    private fun isRisky(t: String): Boolean {
        val spaced = INNER_SPACE.containsMatchIn(t) && !SPACED_AMOUNT.matches(t)
        val tooLong = t.count { it.isDigit() } > MAX_EXACT_DIGITS
        return spaced || tooLong || LEADING_ZERO.containsMatchIn(t.replace(CURRENCY_LEAD, ""))
    }

    /** Hoja a partir de las filas; la primera va en negrita si parece un encabezado (sin numeros). */
    fun toSheet(
        rows: List<List<String>>,
        name: String,
    ): SheetData {
        val header = rows.size > 1 && rows[0].all { it.isBlank() || asNumber(it) == null }
        val cells =
            rows.mapIndexed { index, row ->
                row.map { raw ->
                    val number = if (index == 0 && header) null else asNumber(raw)
                    when {
                        index == 0 && header -> SheetCell(text = raw.trim(), bold = true)
                        number != null -> SheetCell(number = number.first, format = number.second)
                        else -> SheetCell(text = raw)
                    }
                }
            }
        return SheetData(XlsxWriter.sheetName(name).ifBlank { "Sheet1" }, cells)
    }
}

/** Lector de CSV por caracteres: un campo puede estar entre comillas y contener separadores y saltos de linea. */
private class CsvReader(
    private val s: String,
    private val delimiter: Char,
) {
    private val rows = ArrayList<List<String>>()
    private var row = ArrayList<String>()
    private val field = StringBuilder()
    private var quoted = false
    private var i = 0

    fun read(): List<List<String>> {
        while (i < s.length) {
            val ch = s[i]
            if (quoted) inQuotes(ch) else outsideQuotes(ch)
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        // Sin filas vacias al final.
        while (rows.isNotEmpty() && rows.last().all { it.isEmpty() }) rows.removeAt(rows.lastIndex)
        return rows
    }

    private fun inQuotes(ch: Char) {
        when {
            ch != '"' -> field.append(ch)
            s.getOrNull(i + 1) == '"' -> {
                field.append('"')
                i++
            }
            else -> quoted = false
        }
    }

    private fun outsideQuotes(ch: Char) {
        when {
            ch == '"' && field.isEmpty() -> quoted = true
            ch == delimiter -> endField()
            ch == '\n' || ch == '\r' -> {
                if (ch == '\r' && s.getOrNull(i + 1) == '\n') i++
                endRow()
            }
            else -> field.append(ch)
        }
    }

    private fun endField() {
        row.add(field.toString())
        field.setLength(0)
    }

    private fun endRow() {
        endField()
        rows.add(row)
        row = ArrayList()
    }
}
