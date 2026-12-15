package com.docsmart.features.webhost.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WebModelRemoteTest {
    @Test
    fun `los archivos de Whisper y de hablantes salen del servidor de modelos`() {
        assertEquals(
            "https://docusmart-modelos.pages.dev/models/whisper-base/encoder.v1.bin",
            WebModelRemote.urlFor("/models/whisper-base/encoder.v1.bin"),
        )
        assertEquals(
            "https://docusmart-modelos.pages.dev/models/diarization/embedding.v1.bin",
            WebModelRemote.urlFor("models/diarization/embedding.v1.bin?x=1"),
        )
    }

    @Test
    fun `cualquier otra ruta no se pide a ningun servidor`() {
        assertNull(WebModelRemote.urlFor("/models/isnet/model.part0.bin"))
        assertNull(WebModelRemote.urlFor("/models/whisper-small/encoder.v1.bin"))
        assertNull(WebModelRemote.urlFor("/models/whisper-base/"))
        assertNull(WebModelRemote.urlFor("/assets/app.js"))
        assertNull(WebModelRemote.urlFor("/ort/ort-wasm-simd-threaded.wasm"))
    }

    @Test
    fun `no se admiten subcarpetas ni rutas que escapen`() {
        assertNull(WebModelRemote.urlFor("/models/whisper-base/../isnet/x.bin"))
        assertNull(WebModelRemote.urlFor("/models/whisper-base/sub/x.bin"))
        assertNull(WebModelRemote.urlFor("/models/whisper-base//evil.example/x.bin"))
        assertNull(WebModelRemote.urlFor("//evil.example/models/whisper-base/x.bin"))
    }
}
