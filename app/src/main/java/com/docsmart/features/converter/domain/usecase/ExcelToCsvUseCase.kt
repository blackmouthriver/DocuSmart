package com.docsmart.features.converter.domain.usecase

import android.content.Context
import android.net.Uri
import com.docsmart.R
import com.docsmart.features.converter.domain.model.ConversionResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.EncryptedDocumentException
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.ss.usermodel.WorkbookFactory
import timber.log.Timber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

private val UNSAFE_NAME_CHARS = Regex("[^\\p{L}\\p{N} _-]+")

class ExcelToCsvUseCase
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        // Cualquier fallo leyendo/parseando el .xlsx debe verse igual para quien
        // llama: un mensaje de error, no un crash de la conversión completa.
        @Suppress("TooGenericExceptionCaught")
        suspend operator fun invoke(
            excelUri: Uri,
            fileName: String? = null,
        ): ConversionResult =
            withContext(Dispatchers.IO) {
                try {
                    val delimiter = SheetCsv.delimiterFor(Locale.getDefault())
                    val sheets =
                        context.contentResolver.openInputStream(excelUri)?.use { input ->
                            // .use{}: el libro se cierra aunque falle la lectura de una hoja (H4).
                            WorkbookFactory.create(input).use { workbook -> visibleSheets(workbook, delimiter) }
                        } ?: return@withContext ConversionResult.Error(context.getString(R.string.converter_error_read_excel))

                    if (sheets.isEmpty()) {
                        return@withContext ConversionResult.Error(context.getString(R.string.converter_error_empty_spreadsheet))
                    }

                    val files = writeFiles(sheets, fileName ?: generateTimestamp())
                    ConversionResult.Success(
                        outputFile = files.first(),
                        // Un CSV no tiene páginas: la pantalla de resultado muestra solo el peso.
                        pageCount = 0,
                        fileSizeKb = (files.first().length() / 1024).toInt(),
                        extraFiles = files.drop(1),
                    )
                } catch (e: EncryptedDocumentException) {
                    // Hallazgo real de la auditoría general 2026-09-17/18 (décima
                    // ronda, Alta -- C1): a diferencia de Excel→HTML/PPT→PDF/TXT
                    // (que confunden un .xlsx cifrado con formato legado, ver
                    // ExcelToHtmlUseCase.kt), acá WorkbookFactory.create() sí
                    // distingue el cifrado y lanza esta excepción específica de
                    // POI -- pero antes caía en el catch genérico de abajo y
                    // mostraba texto técnico crudo sin traducir en vez de un
                    // mensaje claro sobre la contraseña.
                    Timber.w("ExcelToCsvUseCase: archivo protegido con contraseña: ${e.javaClass.simpleName}")
                    ConversionResult.Error(context.getString(R.string.converter_error_password_protected))
                } catch (e: CancellationException) {
                    // Hallazgo 1 (auditoría del Convertidor): ver el mismo hallazgo
                    // en ConvertImageToPdfUseCase.kt.
                    throw e
                } catch (e: Exception) {
                    Timber.e("Error convirtiendo Excel a CSV: ${e.javaClass.simpleName}")
                    ConversionResult.Error(
                        String.format(context.getString(R.string.converter_error_generic_format), e.message ?: ""),
                    )
                } catch (e: OutOfMemoryError) {
                    // Hallazgo real de la auditoría general 2026-09-17 (quinta
                    // pasada): OutOfMemoryError no hereda de Exception, así que el
                    // catch de arriba nunca la atrapaba con un .xlsx grande.
                    Timber.e(e, "ExcelToCsvUseCase: sin memoria convirtiendo el documento")
                    ConversionResult.Error(
                        String.format(
                            context.getString(R.string.converter_error_generic_format),
                            context.getString(R.string.converter_error_unknown),
                        ),
                    )
                }
            }

        // Nombre de hoja -> CSV, de cada hoja visible y con datos (igual que la web).
        private fun visibleSheets(
            workbook: Workbook,
            delimiter: Char,
        ): List<Pair<String, String>> {
            val evaluator = workbook.creationHelper.createFormulaEvaluator()
            return (0 until workbook.numberOfSheets)
                .filterNot { workbook.isSheetHidden(it) || workbook.isSheetVeryHidden(it) }
                .mapNotNull { index ->
                    val text = SheetCsv.text(workbook.getSheetAt(index), evaluator, delimiter)
                    text?.let { workbook.getSheetName(index) to it }
                }
        }

        // Un archivo por hoja; con una sola, sin el nombre de la hoja.
        private fun writeFiles(
            sheets: List<Pair<String, String>>,
            baseName: String,
        ): List<File> {
            val outputDir = File(context.filesDir, "converted").apply { mkdirs() }
            val used = mutableSetOf<String>()
            return sheets.map { (sheet, text) ->
                val name =
                    if (sheets.size == 1) baseName else "$baseName - ${sheet.replace(UNSAFE_NAME_CHARS, "-")}"
                var unique = name
                var copy = 2
                while (!used.add(unique.lowercase(Locale.ROOT))) unique = "$name ${copy++}"
                File(outputDir, "$unique.csv").apply { writeText(text) }
            }
        }

        private fun generateTimestamp() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    }
