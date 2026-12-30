package ro.solarcasa.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ro.solarcasa.R
import ro.solarcasa.data.EnergyMath
import ro.solarcasa.ui.theme.LocalReduceMotion

private val NODE = 48.dp
private const val VISIBLE_KW = 0.05

/**
 * "Balanța acum" as a picture (Etapa 5, 2.2): Soare → Casă / Baterie / Rețea. Dots move in the direction of the
 * energy; thicker lines mean more power. With reduced motion, arrows replace the moving dots.
 */
@Composable
fun FlowDiagram(paths: EnergyMath.Paths, color: Color, description: String, modifier: Modifier = Modifier) {
    val still = LocalReduceMotion.current
    val moving by rememberInfiniteTransition(label = "flow")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1_400, easing = LinearEasing)), label = "flowPhase")
    val phase = if (still) 0.5f else moving
    val idle = MaterialTheme.colorScheme.outlineVariant

    Box(modifier.fillMaxWidth().height(148.dp).semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxSize()) {
            val r = NODE.toPx() / 2
            val sun = Offset(size.width / 2, r)
            val house = Offset(size.width / 2, size.height - r)
            val battery = Offset(size.width * 0.14f, size.height - r)
            val grid = Offset(size.width * 0.86f, size.height - r)
            path(sun, house, paths.solarToHouse, color, idle, phase)
            path(sun, battery, paths.solarToBattery, color, idle, phase)
            path(sun, grid, paths.solarToGrid, color, idle, phase)
            path(battery, house, paths.batteryToHouse, color, idle, phase)
            path(grid, house, paths.gridToHouse, color, idle, phase)
        }
        Node(R.drawable.ic_sunny, color, Modifier.align(Alignment.TopCenter))
        Node(R.drawable.ic_house, color, Modifier.align(Alignment.BottomCenter))
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(0.28f), contentAlignment = Alignment.Center) { Node(R.drawable.ic_battery_5_bar, color) }
        Box(Modifier.align(Alignment.BottomEnd).fillMaxWidth(0.28f), contentAlignment = Alignment.Center) { Node(R.drawable.ic_power, color) }
    }
}

@Composable
private fun Node(@DrawableRes icon: Int, color: Color, modifier: Modifier = Modifier, size: Dp = NODE) {
    Box(
        modifier.size(size).background(MaterialTheme.colorScheme.surface, CircleShape).border(2.dp, color, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.padding(8.dp)) }
}

private fun DrawScope.path(from: Offset, to: Offset, kw: Double, color: Color, idle: Color, phase: Float) {
    val r = NODE.toPx() / 2
    val length = (to - from).getDistance()
    val unit = (to - from) / length
    val start = from + unit * r
    val end = to - unit * r
    if (kw < VISIBLE_KW) {
        drawLine(idle, start, end, 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 10f)))
        return
    }
    drawLine(color.copy(alpha = 0.35f), start, end, (2 + kw.coerceAtMost(5.0) * 1.4).dp.toPx(), cap = StrokeCap.Round)
    listOf(phase, (phase + 0.5f) % 1f).forEach { p -> drawCircle(color, 4.dp.toPx(), start + (end - start) * p) }
    // The arrow head shows the direction without the animation.
    val side = Offset(-unit.y, unit.x)
    val back = end - unit * 9.dp.toPx()
    drawLine(color, end, back + side * 5.dp.toPx(), 2.5.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, end, back - side * 5.dp.toPx(), 2.5.dp.toPx(), cap = StrokeCap.Round)
}
