package com.docsmart.features.imagetools.domain

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private typealias Grid = List<List<Int>>

class ImageMathTest {
    @Test
    fun `porcentaje reduce ambos lados`() {
        val size = ImageMath.resizedSize(4000, 3000, ResizeOptions(ResizeMode.PERCENT, percent = 50))
        assertEquals(2000 to 1500, size)
    }

    @Test
    fun `lado maximo respeta la proporcion`() {
        val size = ImageMath.resizedSize(4000, 3000, ResizeOptions(ResizeMode.MAX_SIDE, maxSide = 1000))
        assertEquals(1000 to 750, size)
        val tall = ImageMath.resizedSize(3000, 4000, ResizeOptions(ResizeMode.MAX_SIDE, maxSide = 1000))
        assertEquals(750 to 1000, tall)
    }

    @Test
    fun `lado maximo tambien agranda`() {
        val size = ImageMath.resizedSize(500, 250, ResizeOptions(ResizeMode.MAX_SIDE, maxSide = 1000))
        assertEquals(1000 to 500, size)
    }

    @Test
    fun `medidas exactas con proporcion caben en el recuadro`() {
        val options = ResizeOptions(ResizeMode.EXACT, width = 800, height = 800, keepRatio = true)
        assertEquals(800 to 600, ImageMath.resizedSize(4000, 3000, options))
    }

    @Test
    fun `medidas exactas sin proporcion deforman`() {
        val options = ResizeOptions(ResizeMode.EXACT, width = 300, height = 100, keepRatio = false)
        assertEquals(300 to 100, ImageMath.resizedSize(4000, 3000, options))
    }

    @Test
    fun `nunca baja de un pixel ni pasa del tope`() {
        assertEquals(1 to 1, ImageMath.resizedSize(10, 10, ResizeOptions(ResizeMode.PERCENT, percent = 1)))
        val huge = ImageMath.resizedSize(10_000, 10_000, ResizeOptions(ResizeMode.PERCENT, percent = 400))
        assertEquals(ImageMath.MAX_SIDE to ImageMath.MAX_SIDE, huge)
    }

    @Test
    fun `detecta resultados demasiado grandes`() {
        assertFalse(ImageMath.exceedsPixelLimit(5000, 5000))
        assertTrue(ImageMath.exceedsPixelLimit(5001, 5000))
        assertTrue(ImageMath.exceedsPixelLimit(16_000, 16_000))
    }

    @Test
    fun `nombre de salida cambia sufijo y extension`() {
        assertEquals("foto-resized.jpg", ImageMath.outputName("foto.png", "resized", ImageFormat.JPEG))
        assertEquals("a.b-min.webp", ImageMath.outputName("a.b.png", "min", ImageFormat.WEBP))
        assertEquals("image-x.png", ImageMath.outputName("", "x", ImageFormat.PNG))
        assertEquals("sin-x.png", ImageMath.outputName("sin", "x", ImageFormat.PNG))
    }

    @Test
    fun `formato original se deduce de la extension`() {
        assertEquals(ImageFormat.PNG, ImageFormat.fromName("a.PNG", hasAlpha = false))
        assertEquals(ImageFormat.JPEG, ImageFormat.fromName("a.jpeg", hasAlpha = true))
        assertEquals(ImageFormat.WEBP, ImageFormat.fromName("a.webp", hasAlpha = false))
        assertEquals(ImageFormat.PNG, ImageFormat.fromName("a.bmp", hasAlpha = true))
        assertEquals(ImageFormat.JPEG, ImageFormat.fromName("a.bmp", hasAlpha = false))
    }

    @Test
    fun `sin ajustes la matriz es la identidad`() {
        val identity =
            floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        assertArrayEquals(identity, ImageMath.colorMatrix(AdjustOptions()), 1e-4f)
        assertTrue(AdjustOptions().isIdentity)
    }

    @Test
    fun `brillo suma el mismo desplazamiento a los tres canales`() {
        val m = ImageMath.colorMatrix(AdjustOptions(brightness = 50))
        assertEquals(127.5f, m[4], 1e-3f)
        assertEquals(127.5f, m[9], 1e-3f)
        assertEquals(127.5f, m[14], 1e-3f)
        assertEquals(0f, m[19], 1e-6f)
    }

    @Test
    fun `contraste mantiene fijo el gris medio`() {
        val m = ImageMath.colorMatrix(AdjustOptions(contrast = 50))
        val mid = applyTo(m, 128f, 128f, 128f)
        assertEquals(128f, mid[0], 1e-2f)
        val dark = applyTo(m, 64f, 64f, 64f)
        assertTrue(dark[0] < 64f)
    }

    @Test
    fun `blanco y negro iguala los tres canales`() {
        val m = ImageMath.colorMatrix(AdjustOptions(grayscale = true))
        val out = applyTo(m, 200f, 100f, 50f)
        assertEquals(out[0], out[1], 1e-3f)
        assertEquals(out[1], out[2], 1e-3f)
        assertEquals(0.213f * 200 + 0.715f * 100 + 0.072f * 50, out[0], 1e-2f)
    }

    @Test
    fun `saturacion al minimo equivale a blanco y negro`() {
        val low = ImageMath.colorMatrix(AdjustOptions(saturation = -100))
        val gray = ImageMath.colorMatrix(AdjustOptions(grayscale = true))
        assertArrayEquals(gray, low, 1e-4f)
        assertFalse(AdjustOptions(grayscale = true).isIdentity)
    }

    // --- giro y espejo: se compara contra transformar una cuadricula de verdad ---

    private fun Grid.rotateRight(): Grid {
        val columns = first().size
        return (0 until columns).map { c -> indices.reversed().map { r -> this[r][c] } }
    }

    private fun Grid.flipH(): Grid = map { it.reversed() }

    private fun Grid.flipV(): Grid = reversed()

    private fun Grid.withOrientation(o: Orientation): Grid {
        var g = if (o.flipped) flipH() else this
        repeat(o.quarterTurns) { g = g.rotateRight() }
        return g
    }

    private val base: Grid = listOf(listOf(1, 2, 3), listOf(4, 5, 6))

    @Test
    fun `girar cuatro veces vuelve al origen`() {
        var o = Orientation()
        repeat(4) { o = o.rotateRight() }
        assertTrue(o.isIdentity)
        assertTrue(Orientation().rotateLeft().rotateRight().isIdentity)
    }

    @Test
    fun `espejos dobles se anulan`() {
        assertTrue(Orientation().flipHorizontal().flipHorizontal().isIdentity)
        assertTrue(Orientation().flipVertical().flipVertical().isIdentity)
    }

    @Test
    fun `cualquier secuencia de operaciones coincide con la cuadricula`() {
        data class Op(
            val apply: (Orientation) -> Orientation,
            val grid: (Grid) -> Grid,
        )
        val ops =
            listOf(
                Op({ it.rotateRight() }, { it.rotateRight() }),
                Op({ it.rotateLeft() }, { it.rotateRight().rotateRight().rotateRight() }),
                Op({ it.flipHorizontal() }, { it.flipH() }),
                Op({ it.flipVertical() }, { it.flipV() }),
            )

        fun check(
            depth: Int,
            o: Orientation,
            g: Grid,
        ) {
            assertEquals(g, base.withOrientation(o))
            if (depth == 0) return
            ops.forEach { check(depth - 1, it.apply(o), it.grid(g)) }
        }
        check(4, Orientation(), base)
    }

    @Test
    fun `girar un cuarto intercambia los ejes`() {
        assertTrue(Orientation().rotateRight().swapsAxes)
        assertFalse(Orientation().rotateRight().rotateRight().swapsAxes)
        assertEquals(90f, Orientation().rotateRight().rotationDegrees)
    }

    private fun applyTo(
        m: FloatArray,
        r: Float,
        g: Float,
        b: Float,
    ): FloatArray =
        FloatArray(3) { row ->
            m[row * 5] * r + m[row * 5 + 1] * g + m[row * 5 + 2] * b + m[row * 5 + 4]
        }
}
