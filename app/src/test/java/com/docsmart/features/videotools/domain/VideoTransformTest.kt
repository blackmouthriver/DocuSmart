package com.docsmart.features.videotools.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VideoTransformTest {
    @Test
    fun `girar a la derecha es sentido horario y a la izquierda antihorario`() {
        assertEquals(-90f, VideoTransform.ROTATE_RIGHT.counterClockwiseDegrees)
        assertEquals(90f, VideoTransform.ROTATE_LEFT.counterClockwiseDegrees)
        assertEquals(180f, VideoTransform.ROTATE_180.counterClockwiseDegrees)
    }

    @Test
    fun `los giros de un cuarto de vuelta intercambian ancho y alto`() {
        assertTrue(VideoTransform.ROTATE_RIGHT.swapsDimensions)
        assertTrue(VideoTransform.ROTATE_LEFT.swapsDimensions)
        assertFalse(VideoTransform.ROTATE_180.swapsDimensions)
        assertFalse(VideoTransform.FLIP_HORIZONTAL.swapsDimensions)
        assertFalse(VideoTransform.FLIP_VERTICAL.swapsDimensions)
    }

    @Test
    fun `los espejos invierten solo un eje y no giran`() {
        with(VideoTransform.FLIP_HORIZONTAL) {
            assertEquals(-1f, scaleX)
            assertEquals(1f, scaleY)
            assertEquals(0f, counterClockwiseDegrees)
        }
        with(VideoTransform.FLIP_VERTICAL) {
            assertEquals(1f, scaleX)
            assertEquals(-1f, scaleY)
            assertEquals(0f, counterClockwiseDegrees)
        }
    }

    @Test
    fun `los giros no cambian la escala`() {
        listOf(VideoTransform.ROTATE_RIGHT, VideoTransform.ROTATE_LEFT, VideoTransform.ROTATE_180).forEach {
            assertEquals(1f, it.scaleX)
            assertEquals(1f, it.scaleY)
        }
    }

    @Test
    fun `cada transformacion tiene un sufijo distinto`() {
        val suffixes = VideoTransform.entries.map { it.suffix }
        assertEquals(suffixes.size, suffixes.toSet().size)
    }

    @Test
    fun `el nombre de salida quita la extension y agrega el sufijo`() {
        val right = VideoTransform.ROTATE_RIGHT
        assertEquals("vacaciones_rotate-right.mp4", VideoTransform.outputName("vacaciones.mov", right))
        assertEquals("clip_final_rotate-right.mp4", VideoTransform.outputName("clip.final.mp4", right))
    }

    @Test
    fun `el nombre de salida es seguro y nunca queda vacio`() {
        assertEquals("video_rotate-180.mp4", VideoTransform.outputName("", VideoTransform.ROTATE_180))
        assertEquals("video_rotate-180.mp4", VideoTransform.outputName(".mp4", VideoTransform.ROTATE_180))
        val name = VideoTransform.outputName("../../etc/pasaporte?.mp4", VideoTransform.ROTATE_LEFT)
        assertFalse(name.contains("/"))
        assertFalse(name.contains(".."))
        assertTrue(name.endsWith("_rotate-left.mp4"))
    }

    @Test
    fun `el nombre de salida respeta el largo maximo`() {
        val name = VideoTransform.outputName("a".repeat(500) + ".mp4", VideoTransform.ROTATE_RIGHT)
        assertEquals(80 + "_rotate-right.mp4".length, name.length)
    }
}
