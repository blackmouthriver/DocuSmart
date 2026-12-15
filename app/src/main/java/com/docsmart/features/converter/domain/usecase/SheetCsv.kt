package com.docsmart.features.converter.domain.usecase

import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DateUtil
import org.apache.poi.ss.usermodel.FormulaError
import org.apache.poi.ss.usermodel.FormulaEvaluator
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.ss.usermodel.Sheet
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import timber.log.Timber
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Una hoja de Excel como texto CSV, igual que la web (`core/csv.ts`): valores sin formato de
 * moneda ni separador de miles, fechas `aaaa-mm-dd`, cada celda en SU columna, sin filas ni
 * columnas vacías al final, con marca UTF-8 y `;` en los idiomas que usan coma decimal.
 */
internal object SheetCsv {
    private const val BOM = '\uFEFF'
    private const val LINE_END = "\r\n"
    private const val MAX_DECIMALS = 10
    private val date = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    fun delimiterFor(locale: Locale): Char {
        val symbols = DecimalFormatSymbols.getInstance(locale)
        return if (symbols.decimalSeparator == ',') ';' else ','
    }

    /** `null` si la hoja no tiene ningún dato. */
    fun text(
        sheet: Sheet,
        evaluator: FormulaEvaluator,
        delimiter: Char,
    ): String? {
        val decimalComma = delimiter == ';'
        val rows =
            sheet
                .associate { row -> row.rowNum to rowTexts(row, evaluator, decimalComma) }
                .filterValues { it.isNotEmpty() }
        if (rows.isEmpty()) return null
        val width = rows.values.maxOf { it.size }
        val lines =
            (0..rows.keys.maxOf { it }).map { index ->
                val cells = rows[index].orEmpty()
                (0 until width).joinToString(delimiter.toString()) { quote(cells.getOrElse(it) { "" }, delimiter) }
            }
        return BOM + lines.joinToString(LINE_END) + LINE_END
    }

    // Por índice de columna: POI no entrega las celdas vacías y, al unir solo las existentes,
    // los valores se corrían hacia la izquierda.
    private fun rowTexts(
        row: Row,
        evaluator: FormulaEvaluator,
        decimalComma: Boolean,
    ): List<String> {
        val cells =
            row
                .associate { it.columnIndex to cellText(it, evaluator, decimalComma) }
                .filterValues { it.isNotEmpty() }
        if (cells.isEmpty()) return emptyList()
        return (0..cells.keys.maxOf { it }).map { cells[it].orEmpty() }
    }

    private fun cellText(
        cell: Cell,
        evaluator: FormulaEvaluator,
        decimalComma: Boolean,
    ): String =
        when (cell.cellType) {
            CellType.NUMERIC -> numberText(cell, cell.numericCellValue, decimalComma)
            CellType.STRING -> cell.stringCellValue
            CellType.BOOLEAN -> cell.booleanCellValue.toString().uppercase(Locale.ROOT)
            CellType.ERROR -> FormulaError.forInt(cell.errorCellValue).string
            CellType.FORMULA -> formulaText(cell, evaluator, decimalComma)
            else -> ""
        }

    // evaluate() puede fallar en UNA celda (función que POI no tiene, referencia a otro libro):
    // en ese caso vale el último resultado que Excel dejó guardado.
    @Suppress("TooGenericExceptionCaught")
    private fun formulaText(
        cell: Cell,
        evaluator: FormulaEvaluator,
        decimalComma: Boolean,
    ): String =
        try {
            val value = evaluator.evaluate(cell)
            when (value?.cellType) {
                CellType.NUMERIC -> numberText(cell, value.numberValue, decimalComma)
                CellType.STRING -> value.stringValue
                CellType.BOOLEAN -> value.booleanValue.toString().uppercase(Locale.ROOT)
                CellType.ERROR -> FormulaError.forInt(value.errorValue).string
                else -> ""
            }
        } catch (e: RuntimeException) {
            Timber.w("SheetCsv: fórmula sin evaluar, se usa el resultado guardado: ${e.javaClass.simpleName}")
            cachedText(cell, decimalComma)
        }

    private fun cachedText(
        cell: Cell,
        decimalComma: Boolean,
    ): String =
        when (cell.cachedFormulaResultType) {
            CellType.NUMERIC -> numberText(cell, cell.numericCellValue, decimalComma)
            CellType.STRING -> cell.stringCellValue
            CellType.BOOLEAN -> cell.booleanCellValue.toString().uppercase(Locale.ROOT)
            else -> ""
        }

    private fun numberText(
        cell: Cell,
        number: Double,
        decimalComma: Boolean,
    ): String {
        val style = cell.cellStyle
        val isDate =
            DateUtil.isADateFormat(style.dataFormat.toInt(), style.dataFormatString) &&
                DateUtil.isValidExcelDate(number)
        if (isDate) return dateText(cell, number)
        val plain =
            BigDecimal
                .valueOf(number)
                .setScale(MAX_DECIMALS, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        return if (decimalComma) plain.replace('.', ',') else plain
    }

    private fun dateText(
        cell: Cell,
        number: Double,
    ): String {
        val uses1904 = (cell.sheet.workbook as? XSSFWorkbook)?.isDate1904 == true
        val value = DateUtil.getLocalDateTime(number, uses1904)
        if (number < 1) return time.format(value)
        val hasTime = value.hour != 0 || value.minute != 0
        return if (hasTime) "${date.format(value)} ${time.format(value)}" else date.format(value)
    }

    private fun quote(
        value: String,
        delimiter: Char,
    ): String {
        val needsQuotes =
            value.any { it == delimiter || it == '"' || it == '\r' || it == '\n' } ||
                value.firstOrNull()?.isWhitespace() == true ||
                value.lastOrNull()?.isWhitespace() == true
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}
