package com.docsmart.features.webhost.presentation

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** El selector de fotos de Android 14 devuelve la imagen en `clipData`; la herramienta web debe recibirla. */
class PickedUrisTest {
    private val first = Uri.parse("content://media/picker_get_content/0/1")
    private val second = Uri.parse("content://media/picker_get_content/0/2")

    @Test
    fun unaImagenEnClipData_sePasaALaHerramienta() {
        val data = Intent().apply { clipData = ClipData.newRawUri("", first) }

        assertArrayEquals(arrayOf(first), pickedUris(Activity.RESULT_OK, data))
    }

    @Test
    fun variasImagenesEnClipData_llegan_todas_enOrden() {
        val clip = ClipData.newRawUri("", first).apply { addItem(ClipData.Item(second)) }

        val result = pickedUris(Activity.RESULT_OK, Intent().apply { clipData = clip })

        assertEquals(listOf(first, second), result?.toList())
    }

    @Test
    fun unSoloArchivoEnData_sePasaALaHerramienta() {
        val result = pickedUris(Activity.RESULT_OK, Intent().apply { data = first })

        assertArrayEquals(arrayOf(first), result)
    }

    @Test
    fun cancelarOSinDatos_devuelveNulo() {
        assertNull(pickedUris(Activity.RESULT_CANCELED, Intent().apply { data = first }))
        assertNull(pickedUris(Activity.RESULT_OK, null))
        assertNull(pickedUris(Activity.RESULT_OK, Intent()))
    }
}
