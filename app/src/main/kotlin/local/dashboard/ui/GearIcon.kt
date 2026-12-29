package local.dashboard.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TEETH = 8

val GEAR: ImageVector = ImageVector.Builder("Gear", 24.dp, 24.dp, 24f, 24f).path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
    fun point(radius: Float, degrees: Float, add: (Float, Float) -> Unit) = (degrees * PI / 180).let { add(12 + radius * cos(it).toFloat(), 12 + radius * sin(it).toFloat()) }
    repeat(TEETH) { i ->
        val middle = i * 360f / TEETH
        point(7.2f, middle - 14) { x, y -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
        point(10f, middle - 9, ::lineTo); point(10f, middle + 9, ::lineTo); point(7.2f, middle + 14, ::lineTo)
    }
    close()
    moveTo(15.2f, 12f); arcToRelative(3.2f, 3.2f, 0f, true, true, -6.4f, 0f); arcToRelative(3.2f, 3.2f, 0f, true, true, 6.4f, 0f); close()
}.build()
