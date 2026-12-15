package com.docsmart.features.converter.domain.usecase

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.docsmart.features.converter.domain.model.ConversionResult
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.Locale

/**
 * Cubre el bug real encontrado en Conversión (docs/requirements/conversion.md):
 * "Excel → CSV" estaba enrutado a `ExcelToPdfUseCase` — seleccionar esa
 * opción entregaba un PDF, no un .csv. Este use case reemplaza ese hueco.
 */
class ExcelToCsvUseCaseTest {
    private lateinit var filesDir: File
    private lateinit var context: Context
    private lateinit var useCase: ExcelToCsvUseCase
    private lateinit var previousLocale: Locale

    @BeforeEach
    fun setUp() {
        filesDir = Files.createTempDirectory("docsmart_exceltocsv_").toFile()
        context = mockk()
        every { context.filesDir } returns filesDir
        // Los mensajes de error ahora vienen de context.getString() (i18n,
        // repaso general 2026-09-14) -- estos tests solo verifican el tipo
        // de resultado, no el texto exacto.
        every { context.getString(any()) } returns "error"
        useCase = ExcelToCsvUseCase(context)
        // El separador depende del idioma: se fija para que la prueba no dependa del equipo.
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @AfterEach
    fun tearDown() {
        Locale.setDefault(previousLocale)
        filesDir.deleteRecursively()
    }

    @Test
    fun `convierte filas y columnas a CSV separado por comas`() =
        runTest {
            stubResolver(createTestXlsx(listOf(listOf("Nombre", "Edad"), listOf("Ana", "30"))))

            val result = useCase(mockk<Uri>(), "salida")

            assertTrue(result is ConversionResult.Success)
            val outputFile = (result as ConversionResult.Success).outputFile
            assertEquals("csv", outputFile.extension)
            val lines = outputFile.readLines()
            assertEquals("\uFEFFNombre,Edad", lines[0])
            assertEquals("Ana,30", lines[1])
        }

    @Test
    fun `escapa valores con comas y comillas segun el estandar CSV`() =
        runTest {
            stubResolver(createTestXlsx(listOf(listOf("Empresa, S.A.", "dijo \"hola\""))))

            val result = useCase(mockk<Uri>(), "salida")

            val outputFile = (result as ConversionResult.Success).outputFile
            assertEquals("\uFEFF\"Empresa, S.A.\",\"dijo \"\"hola\"\"\"", outputFile.readLines()[0])
        }

    @Test
    fun `hoja vacia devuelve Error`() =
        runTest {
            stubResolver(createTestXlsx(emptyList()))

            val result = useCase(mockk<Uri>(), "salida")

            assertTrue(result is ConversionResult.Error)
        }

    @Test
    fun `cada valor queda en su columna aunque haya celdas y filas vacias`() =
        runTest {
            stubResolver(
                workbook { book ->
                    val sheet = book.createSheet("Ventas")
                    val header = sheet.createRow(0)
                    listOf("Fecha", "Cant", "Total").forEachIndexed { i, v -> header.createCell(i).setCellValue(v) }
                    sheet.createRow(2).apply {
                        createCell(1).setCellValue("Suma")
                        createCell(2).cellFormula = "1000*6+0.5"
                        createCell(7).cellStyle = book.createCellStyle()
                    }
                },
            )

            val result = useCase(mockk<Uri>(), "salida") as ConversionResult.Success

            assertEquals("\uFEFFFecha,Cant,Total\r\n,,\r\n,Suma,6000.5\r\n", result.outputFile.readText())
            assertEquals(0, result.pageCount)
        }

    @Test
    fun `fechas en formato ISO, numeros sin formato y punto y coma con coma decimal`() =
        runTest {
            Locale.setDefault(Locale.GERMANY)
            stubResolver(
                workbook { book ->
                    val day = book.createCellStyle().apply { dataFormat = 14 }
                    val money = book.createCellStyle()
                    money.dataFormat = book.createDataFormat().getFormat("\"$\" #,##0.00")
                    book.createSheet("Hoja1").createRow(0).apply {
                        createCell(0).apply {
                            setCellValue(LocalDate.of(2026, 10, 4))
                            cellStyle = day
                        }
                        createCell(1).apply {
                            setCellValue(1234567.25)
                            cellStyle = money
                        }
                        createCell(2).setCellValue(true)
                        createCell(3).setCellValue("a;b")
                    }
                },
            )

            val result = useCase(mockk<Uri>(), "salida") as ConversionResult.Success

            assertEquals("\uFEFF2026-10-04;1234567,25;TRUE;\"a;b\"\r\n", result.outputFile.readText())
        }

    @Test
    fun `un CSV por cada hoja visible con datos`() =
        runTest {
            stubResolver(
                workbook { book ->
                    listOf("Enero", "Oculta", "Vacía", "Año (2)").forEach { book.createSheet(it) }
                    listOf(0, 1, 3).forEach { book.getSheetAt(it).createRow(0).createCell(0).setCellValue("x$it") }
                    book.setSheetHidden(1, true)
                },
            )

            val result = useCase(mockk<Uri>(), "salida") as ConversionResult.Success

            assertEquals("salida - Enero.csv", result.outputFile.name)
            assertEquals(listOf("salida - Año -2-.csv"), result.extraFiles.map { it.name })
        }

    // ── helpers ────────────────────────────────────────────────────────────

    private fun stubResolver(bytes: ByteArray) {
        val resolver = mockk<ContentResolver>()
        every { resolver.openInputStream(any()) } answers { ByteArrayInputStream(bytes) }
        every { context.contentResolver } returns resolver
    }

    private fun workbook(fill: (XSSFWorkbook) -> Unit): ByteArray {
        val out = ByteArrayOutputStream()
        XSSFWorkbook().use { book ->
            fill(book)
            book.write(out)
        }
        return out.toByteArray()
    }

    private fun createTestXlsx(rows: List<List<String>>): ByteArray {
        val out = ByteArrayOutputStream()
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet("Hoja1")
            rows.forEachIndexed { rowIndex, cells ->
                val row = sheet.createRow(rowIndex)
                cells.forEachIndexed { cellIndex, value ->
                    row.createCell(cellIndex).setCellValue(value)
                }
            }
            workbook.write(out)
        }
        return out.toByteArray()
    }
}
