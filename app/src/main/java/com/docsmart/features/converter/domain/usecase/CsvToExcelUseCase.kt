package com.docsmart.features.converter.domain.usecase

import android.content.Context
import android.net.Uri
import com.docsmart.R
import com.docsmart.features.converter.domain.model.ConversionResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * CSV a Excel (paridad con la web): detecta el separador y la codificacion, guarda los numeros como numeros de Excel
 * (con formato de moneda, porcentaje o miles) y deja como texto los ceros a la izquierda y los telefonos. Una sola
 * hoja; la primera fila va en negrita si parece un encabezado.
 */
class CsvToExcelUseCase
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        suspend operator fun invoke(
            csvUri: Uri,
            fileName: String? = null,
        ): ConversionResult =
            withContext(Dispatchers.IO) {
                var outputFile: File? = null
                try {
                    val bytes = readBytes(csvUri)
                    val rows = bytes?.let { CsvTable.parse(CsvDecoder.decode(it, Locale.getDefault().language)) }
                    when {
                        bytes == null -> error(R.string.converter_error_read_csv)
                        bytes.size > MAX_BYTES ->
                            error(R.string.converter_error_csv_too_large, MAX_BYTES / BYTES_PER_MB)
                        rows.isNullOrEmpty() -> error(R.string.converter_error_empty_csv)
                        rows.size > MAX_ROWS -> error(R.string.converter_error_csv_too_many_rows, MAX_ROWS)
                        else -> {
                            val sheetName = context.getString(R.string.converter_excel_sheet_default)
                            val file = File(outputDir(), "${fileName ?: generateTimestamp()}.xlsx")
                            outputFile = file
                            file.outputStream().use { XlsxWriter.write(listOf(CsvTable.toSheet(rows, sheetName)), it) }
                            Timber.d("CsvToExcelUseCase: xlsx creado — ${file.length() / 1024} KB")
                            ConversionResult.Success(file, pageCount = 1, fileSizeKb = (file.length() / 1024).toInt())
                        }
                    }
                } catch (e: CancellationException) {
                    outputFile?.delete()
                    throw e
                } catch (e: IOException) {
                    Timber.e("CsvToExcelUseCase: error: ${e.javaClass.simpleName}")
                    outputFile?.delete()
                    errorResult(context.getString(R.string.converter_error_read_csv))
                } catch (e: SecurityException) {
                    Timber.e("CsvToExcelUseCase: error: ${e.javaClass.simpleName}")
                    outputFile?.delete()
                    errorResult(context.getString(R.string.converter_error_read_csv))
                } catch (e: OutOfMemoryError) {
                    Timber.e("CsvToExcelUseCase: sin memoria: ${e.javaClass.simpleName}")
                    outputFile?.delete()
                    errorResult(context.getString(R.string.converter_error_unknown))
                }
            }

        private fun outputDir(): File = File(context.filesDir, "converted").apply { mkdirs() }

        private fun error(
            messageRes: Int,
            vararg args: Any,
        ): ConversionResult.Error = ConversionResult.Error(context.getString(messageRes, *args))

        private fun errorResult(reason: String): ConversionResult.Error =
            ConversionResult.Error(String.format(context.getString(R.string.converter_error_generic_format), reason))

        /** Lee el archivo hasta un byte mas del maximo: asi se sabe que es muy grande sin cargarlo entero. */
        private fun readBytes(uri: Uri): ByteArray? =
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(BUFFER_SIZE)
                while (out.size() <= MAX_BYTES) {
                    val read = input.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - out.size()))
                    if (read < 0) break
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }

        private fun generateTimestamp(): String {
            val format = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            return format.format(Date())
        }

        private companion object {
            const val BYTES_PER_MB = 1024 * 1024
            const val BUFFER_SIZE = 64 * 1024
            const val MAX_BYTES = 8 * BYTES_PER_MB

            /** Limite de filas de una hoja de Excel (1.048.576), con margen para el encabezado. */
            const val MAX_ROWS = 1_048_000
        }
    }
