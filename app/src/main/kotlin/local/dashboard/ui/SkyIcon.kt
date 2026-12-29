package local.dashboard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import local.dashboard.domain.SkyIcon

private val CLOUD = PathParser().parsePathString("M17 45a10 10 0 0 1 0-20 15 15 0 0 1 28-3 11.5 11.5 0 0 1 3 23z").toPath()
private val BOLT = PathParser().parsePathString("M34 42l-10 14h7l-3 10 12-15h-8z").toPath()

/** Drawn on a 64 x 64 grid. */
@Composable
fun SkyImage(icon: SkyIcon, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val colors = SkyColors(sun = scheme.primary, cloud = scheme.secondary, rain = scheme.tertiary, snow = scheme.onSurface)
    Canvas(modifier) { with(colors) { draw(icon) } }
}

private class SkyColors(val sun: Color, val cloud: Color, val rain: Color, val snow: Color) {
    fun DrawScope.draw(icon: SkyIcon) {
        scale(size.minDimension / 64f, Offset.Zero) {
            when (icon) {
                SkyIcon.SUN -> sun()
                SkyIcon.PARTLY -> {
                    translate(20f, -6f) { scale(.72f, Offset.Zero) { sun() } }
                    translate(-2f, 8f) { cloud() }
                }
                SkyIcon.CLOUD -> translate(0f, -2f) { cloud() }
                SkyIcon.RAIN -> translate(0f, -4f) { cloud(); for (x in listOf(21f, 33f, 45f)) line(rain, 3.5f, x, 50f, x - 3, 58f) }
                SkyIcon.SNOW -> translate(0f, -4f) { cloud(); for ((x, y) in listOf(20f to 53f, 32f to 58f, 44f to 53f)) drawCircle(snow, 3f, Offset(x, y)) }
                SkyIcon.BOLT -> translate(0f, -4f) { cloud(); drawPath(BOLT, sun) }
                SkyIcon.FOG -> { line(cloud, 4f, 12f, 22f, 52f, 22f); line(cloud, 4f, 18f, 32f, 52f, 32f); line(cloud, 4f, 12f, 42f, 46f, 42f) }
            }
        }
    }

    private fun DrawScope.cloud() = drawPath(CLOUD, cloud)

    private fun DrawScope.sun() {
        drawCircle(sun, 12.75f, Offset(32f, 32f))
        val rays = listOf(32f to 8f to (32f to 13f), 32f to 51f to (32f to 56f), 8f to 32f to (13f to 32f), 51f to 32f to (56f to 32f),
            15f to 15f to (18.5f to 18.5f), 45.5f to 45.5f to (49f to 49f), 49f to 15f to (45.5f to 18.5f), 18.5f to 45.5f to (15f to 49f))
        for ((a, b) in rays) line(sun, 3.5f, a.first, a.second, b.first, b.second)
    }
}

private fun DrawScope.line(color: Color, width: Float, x1: Float, y1: Float, x2: Float, y2: Float) =
    drawLine(color, Offset(x1, y1), Offset(x2, y2), width, StrokeCap.Round)
