package com.motohud.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.motohud.data.ManeuverType
import kotlin.math.cos
import kotlin.math.sin

val ArrowWhite = Color(0xFFFFFFFF)
val ArrowYellow = Color(0xFFF5C447)
val ArrowGreen = Color(0xFF1D9E75)
val ArrowDimmed = Color(0xFF2A2A2A)
private val Bg = Color(0xFF080808)

/**
 * Flechas estilo OsmAnd: paths cerrados rellenos sólidos.
 * El cuerpo es un rectángulo (a veces curvado) y la cabeza es un triángulo
 * más ancho que el cuerpo. Todo en un único path cerrado para que se vea
 * siempre como una sola figura sólida.
 */
@Composable
fun ManeuverArrow(
    maneuver: ManeuverType,
    color: Color = ArrowWhite,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    strokeWidthFraction: Float = 0.085f, // compatibilidad con HudScreen
    bodyFraction: Float = 0.20f
) {
    Canvas(modifier = modifier) {
        drawManeuver(maneuver, color, bodyFraction)
    }
}

private fun DrawScope.drawManeuver(type: ManeuverType, color: Color, bodyFraction: Float) {
    when (type) {
        ManeuverType.STRAIGHT        -> straight(color, bodyFraction)
        ManeuverType.TURN_RIGHT      -> turn90(color, bodyFraction, right = true)
        ManeuverType.TURN_LEFT       -> turn90(color, bodyFraction, right = false)
        ManeuverType.SLIGHT_RIGHT    -> turnSlight(color, bodyFraction, right = true)
        ManeuverType.SLIGHT_LEFT     -> turnSlight(color, bodyFraction, right = false)
        ManeuverType.SHARP_RIGHT     -> turnSharp(color, bodyFraction, right = true)
        ManeuverType.SHARP_LEFT      -> turnSharp(color, bodyFraction, right = false)
        ManeuverType.U_TURN          -> uTurn(color, bodyFraction)
        ManeuverType.ROUNDABOUT_1    -> roundabout(color, bodyFraction, 1)
        ManeuverType.ROUNDABOUT_2    -> roundabout(color, bodyFraction, 2)
        ManeuverType.ROUNDABOUT_3    -> roundabout(color, bodyFraction, 3)
        ManeuverType.ROUNDABOUT_4    -> roundabout(color, bodyFraction, 4)
        ManeuverType.EXIT_RAMP_RIGHT -> exitRamp(color, bodyFraction, right = true)
        ManeuverType.EXIT_RAMP_LEFT  -> exitRamp(color, bodyFraction, right = false)
        ManeuverType.ARRIVE          -> arrive(color, bodyFraction)
        ManeuverType.UNKNOWN         -> straight(color, bodyFraction)
    }
}

// ── Recta: hacia arriba ───────────────────────────────────────────────────────

private fun DrawScope.straight(c: Color, bf: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val bw = w * bf * 0.5f          // medio grosor del cuerpo
    val hw = w * bf * 1.05f          // medio ancho de la cabeza
    val headLen = h * 0.28f
    val top = h * 0.10f
    val bottom = h * 0.92f
    val headBaseY = top + headLen

    val path = Path().apply {
        moveTo(cx, top)                  // punta
        lineTo(cx + hw, headBaseY)       // esq. derecha cabeza
        lineTo(cx + bw, headBaseY)       // cuello derecho
        lineTo(cx + bw, bottom)          // base derecha cuerpo
        lineTo(cx - bw, bottom)          // base izq cuerpo
        lineTo(cx - bw, headBaseY)       // cuello izq
        lineTo(cx - hw, headBaseY)       // esq. izq cabeza
        close()
    }
    drawPath(path, c)
}

// ── Giro 90° (TURN_RIGHT / TURN_LEFT) ──────────────────────────────────────────
//
// Lo dibujamos siempre apuntando a la derecha y, si es izquierda, lo espejamos.
//
//      ┌──────────────────┐
//      │                  ╲
//      │                  ▶   tipX,turnY  (punta horizontal)
//      │                  ╱
//   ┌──┘
//   │
//   │     cuerpo vertical
//   │
//   └──   baseX, baseY

private fun DrawScope.turn90(c: Color, bf: Float, right: Boolean) {
    val w = size.width
    val h = size.height
    val bw = w * bf * 0.5f      // medio grosor del cuerpo
    val hw = w * bf * 1.05f      // medio anchura cabeza
    val headLen = w * bf * 1.30f // longitud cabeza

    // Si es derecha, x crece a la derecha; si es izquierda, espejamos
    val s: Float = if (right) 1f else -1f
    val baseX = w * (if (right) 0.30f else 0.70f)
    val baseY = h * 0.92f
    val turnY = h * 0.40f
    val tipX = w * (if (right) 0.88f else 0.12f)
    val neckX = tipX - s * headLen      // x del cuello (donde la cabeza se une al cuerpo)

    // Construir path en orden: empezamos abajo a la izquierda del cuerpo
    // y vamos en sentido horario (contornando exterior, luego cabeza, luego interior)
    val path = Path().apply {
        // Esquina inferior exterior del cuerpo
        moveTo(baseX - s * bw, baseY)
        // Subir lado exterior del cuerpo hasta arriba del giro
        lineTo(baseX - s * bw, turnY - bw)
        // Borde superior del horizontal: hasta el cuello (lado interior, top of head)
        lineTo(neckX, turnY - bw)
        // Subir a la base superior de la cabeza
        lineTo(neckX, turnY - hw)
        // Punta
        lineTo(tipX, turnY)
        // Bajar a la base inferior de la cabeza
        lineTo(neckX, turnY + hw)
        // Bajar al cuello inferior (top of body underside)
        lineTo(neckX, turnY + bw)
        // Borde inferior del horizontal hasta esquina interior del giro
        lineTo(baseX + s * bw, turnY + bw)
        // Bajar lado interior del cuerpo
        lineTo(baseX + s * bw, baseY)
        close()
    }
    drawPath(path, c)
}

// ── Giro ligero (SLIGHT_RIGHT / SLIGHT_LEFT) ──────────────────────────────────
//
// Cuerpo vertical desde abajo, gira ~45° y la cabeza sale en diagonal.

private fun DrawScope.turnSlight(c: Color, bf: Float, right: Boolean) {
    val w = size.width
    val h = size.height
    val bw = w * bf * 0.5f
    val hw = w * bf * 1.05f
    val headLen = w * bf * 1.30f

    val s: Float = if (right) 1f else -1f
    val baseX = w * 0.50f
    val baseY = h * 0.92f
    val turnY = h * 0.55f      // altura donde el cuerpo empieza a girar
    val tipX = w * (if (right) 0.82f else 0.18f)
    val tipY = h * 0.18f

    // Vector unitario del segmento diagonal (de turn → tip)
    val dx = tipX - baseX
    val dy = tipY - turnY
    val len = kotlin.math.sqrt(dx * dx + dy * dy)
    val ux = dx / len
    val uy = dy / len
    // Perpendicular (rotada 90° horario en pantalla)
    val px = -uy
    val py = ux

    // Cuello: punto en la diagonal donde empieza la cabeza
    val neckCx = tipX - ux * headLen
    val neckCy = tipY - uy * headLen

    // Punto donde el cuerpo vertical conecta con la diagonal
    // Es un punto interno entre baseX,turnY y la diagonal
    val transitionX = baseX
    val transitionY = turnY

    val path = Path().apply {
        // Empezamos en la esquina exterior inferior del cuerpo
        // Para giro derecha: exterior = izquierda; para izquierda: exterior = derecha
        moveTo(baseX - s * bw, baseY)
        // Subir lado exterior del cuerpo hasta donde inicia la transición
        lineTo(baseX - s * bw, transitionY)
        // Curva exterior del giro: del lado exterior vertical al lado exterior diagonal
        // Lado exterior diagonal del cuello: neckCx + s*px*bw, neckCy + s*py*bw
        lineTo(neckCx + s * px * bw, neckCy + s * py * bw)
        // Subir a la base exterior de la cabeza
        lineTo(neckCx + s * px * hw, neckCy + s * py * hw)
        // Punta
        lineTo(tipX, tipY)
        // Base interior de la cabeza
        lineTo(neckCx - s * px * hw, neckCy - s * py * hw)
        // Cuello interior
        lineTo(neckCx - s * px * bw, neckCy - s * py * bw)
        // Bajar al lado interior del cuerpo en la transición
        lineTo(baseX + s * bw, transitionY + bw)
        // Bajar lado interior del cuerpo
        lineTo(baseX + s * bw, baseY)
        close()
    }
    drawPath(path, c)
}

// ── Giro cerrado (SHARP_RIGHT / SHARP_LEFT) ───────────────────────────────────
//
// Sube, gira 90°, sigue horizontal un poco, gira otros 90° hacia abajo y
// la cabeza apunta hacia abajo.

private fun DrawScope.turnSharp(c: Color, bf: Float, right: Boolean) {
    val w = size.width
    val h = size.height
    val bw = w * bf * 0.5f
    val hw = w * bf * 1.05f
    val headLen = h * bf * 1.30f

    val s: Float = if (right) 1f else -1f
    val baseX = w * (if (right) 0.30f else 0.70f)
    val baseY = h * 0.92f
    val turnTopY = h * 0.20f                       // parte alta del giro
    val turnRightX = w * (if (right) 0.70f else 0.30f) // x del segundo giro
    val tipX = turnRightX
    val tipY = h * 0.78f                            // punta cerca del fondo

    val path = Path().apply {
        // Esquina inferior exterior del cuerpo
        moveTo(baseX - s * bw, baseY)
        // Subir lado exterior del cuerpo hasta arriba del primer giro
        lineTo(baseX - s * bw, turnTopY - bw)
        // Borde superior horizontal hasta esquina exterior superior del segundo giro
        lineTo(turnRightX + s * bw, turnTopY - bw)
        // Bajar lado exterior del segundo cuerpo hasta cuello superior de la cabeza
        lineTo(turnRightX + s * bw, tipY - headLen)
        // Esquina exterior de la cabeza
        lineTo(turnRightX + s * hw, tipY - headLen)
        // Punta
        lineTo(tipX, tipY)
        // Esquina interior de la cabeza
        lineTo(turnRightX - s * hw, tipY - headLen)
        // Cuello interior (subiendo lado interior del segundo cuerpo)
        lineTo(turnRightX - s * bw, tipY - headLen)
        // Subir lado interior del segundo cuerpo hasta esquina interior superior
        lineTo(turnRightX - s * bw, turnTopY + bw)
        // Borde inferior horizontal hasta esquina interior del primer giro
        lineTo(baseX + s * bw, turnTopY + bw)
        // Bajar lado interior del primer cuerpo
        lineTo(baseX + s * bw, baseY)
        close()
    }
    drawPath(path, c)
}

// ── Media vuelta (U-TURN) ─────────────────────────────────────────────────────
//
// Sube por la izquierda, gira 180° por arriba, baja por la derecha y la
// cabeza apunta hacia abajo.

private fun DrawScope.uTurn(c: Color, bf: Float) {
    val w = size.width
    val h = size.height
    val bw = w * bf * 0.5f
    val hw = w * bf * 1.05f
    val headLen = h * bf * 1.30f

    val leftBaseX = w * 0.30f
    val rightBaseX = w * 0.70f
    val baseY = h * 0.92f
    val turnTopY = h * 0.18f
    val tipY = h * 0.78f

    val path = Path().apply {
        // Esquina inferior izquierda del cuerpo izquierdo
        moveTo(leftBaseX - bw, baseY)
        // Subir lado exterior izquierdo
        lineTo(leftBaseX - bw, turnTopY - bw)
        // Borde superior atravesando hasta el lado exterior derecho
        lineTo(rightBaseX + bw, turnTopY - bw)
        // Bajar lado exterior derecho hasta la cabeza
        lineTo(rightBaseX + bw, tipY - headLen)
        // Esquina exterior cabeza (a la derecha)
        lineTo(rightBaseX + hw, tipY - headLen)
        // Punta (apunta hacia abajo)
        lineTo(rightBaseX, tipY)
        // Esquina interior cabeza
        lineTo(rightBaseX - hw, tipY - headLen)
        // Cuello interior
        lineTo(rightBaseX - bw, tipY - headLen)
        // Subir lado interior derecho
        lineTo(rightBaseX - bw, turnTopY + bw)
        // Borde inferior interior cruzando hasta el lado interior izquierdo
        lineTo(leftBaseX + bw, turnTopY + bw)
        // Bajar lado interior izquierdo
        lineTo(leftBaseX + bw, baseY)
        close()
    }
    drawPath(path, c)
}

// ── Rampa de salida ───────────────────────────────────────────────────────────
//
// Vía principal continúa recta arriba (línea discontinua tenue).
// Tu trayecto sale en diagonal hacia el lateral.

private fun DrawScope.exitRamp(c: Color, bf: Float, right: Boolean) {
    val w = size.width
    val h = size.height
    val bw = w * bf * 0.5f
    val hw = w * bf * 1.05f
    val headLen = w * bf * 1.30f

    val s: Float = if (right) 1f else -1f
    val baseX = w * (if (right) 0.30f else 0.70f)
    val baseY = h * 0.92f
    val turnY = h * 0.55f
    val tipX = w * (if (right) 0.85f else 0.15f)
    val tipY = h * 0.18f

    // Vía principal: línea discontinua arriba indicando que sigue recta
    drawLine(
        ArrowDimmed,
        Offset(baseX, h * 0.50f),
        Offset(baseX, h * 0.05f),
        bw * 0.8f,
        StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(bw * 1.4f, bw))
    )

    // Vector hacia la punta desde la transición
    val dx = tipX - baseX
    val dy = tipY - turnY
    val len = kotlin.math.sqrt(dx * dx + dy * dy)
    val ux = dx / len
    val uy = dy / len
    val px = -uy
    val py = ux

    val neckCx = tipX - ux * headLen
    val neckCy = tipY - uy * headLen

    val path = Path().apply {
        moveTo(baseX - s * bw, baseY)
        lineTo(baseX - s * bw, turnY)
        // Curva exterior hasta el cuello exterior de la cabeza
        lineTo(neckCx + s * px * bw, neckCy + s * py * bw)
        lineTo(neckCx + s * px * hw, neckCy + s * py * hw)
        lineTo(tipX, tipY)
        lineTo(neckCx - s * px * hw, neckCy - s * py * hw)
        lineTo(neckCx - s * px * bw, neckCy - s * py * bw)
        // Volver al cuerpo interior
        lineTo(baseX + s * bw, turnY + bw * 1.5f)
        lineTo(baseX + s * bw, baseY)
        close()
    }
    drawPath(path, c)
}

// ── Rotonda con N salidas ──────────────────────────────────────────────────────
//
// Convención conducción derecha (España):
//   Entrada por abajo. Salidas en orden contra-reloj:
//   Salida 1 = derecha (E),  2 = arriba (N),  3 = izquierda (O),  4 = abajo (S)

private fun DrawScope.roundabout(c: Color, bf: Float, exitN: Int) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.45f
    val r = w * 0.27f
    val ringThick = w * bf * 0.55f
    val bodyHalf = w * bf * 0.35f
    val hw = w * bf * 0.9f
    val headLen = w * bf * 1.0f

    // Anillo
    drawCircle(c, radius = r, center = Offset(cx, cy), style = Stroke(width = ringThick))
    // Hueco interior
    drawCircle(Bg, radius = r * 0.42f, center = Offset(cx, cy))
    drawCircle(c, radius = r * 0.42f, center = Offset(cx, cy),
        style = Stroke(width = ringThick * 0.5f))

    // Entrada (rectángulo grueso desde abajo hasta el anillo)
    val entryHalf = bodyHalf
    val entryPath = Path().apply {
        moveTo(cx - entryHalf, h * 0.96f)
        lineTo(cx - entryHalf, cy + r)
        lineTo(cx + entryHalf, cy + r)
        lineTo(cx + entryHalf, h * 0.96f)
        close()
    }
    drawPath(entryPath, c)

    // Ángulos de las 4 posibles salidas: 0 = arriba, 90 = derecha, etc.
    // (sentido horario en pantalla)
    val exitAnglesDeg = listOf(90f, 0f, -90f, 180f) // 1ª = derecha, 2ª = arriba, ...

    for (i in 0 until 4) {
        val isActive = (i == exitN - 1)
        // No dibujar la salida 4 (abajo) si no es activa porque chocaría con la entrada
        if (i == 3 && !isActive) continue

        val angleDeg = exitAnglesDeg[i]
        // Convertir a radianes con 0=arriba en convención pantalla
        val rad = Math.toRadians(angleDeg.toDouble() - 90.0)
        val dirX = cos(rad).toFloat()
        val dirY = sin(rad).toFloat()
        // Perpendicular (rotada 90° horario)
        val pdx = -dirY
        val pdy = dirX

        if (isActive) {
            // Salida sólida en color principal con cabeza al final
            val sx = cx + r * dirX
            val sy = cy + r * dirY
            val tipX = cx + (r + w * 0.18f) * dirX
            val tipY = cy + (r + w * 0.18f) * dirY
            val neckX = tipX - dirX * headLen
            val neckY = tipY - dirY * headLen

            val outPath = Path().apply {
                moveTo(sx + pdx * bodyHalf, sy + pdy * bodyHalf)
                lineTo(neckX + pdx * bodyHalf, neckY + pdy * bodyHalf)
                lineTo(neckX + pdx * hw, neckY + pdy * hw)
                lineTo(tipX, tipY)
                lineTo(neckX - pdx * hw, neckY - pdy * hw)
                lineTo(neckX - pdx * bodyHalf, neckY - pdy * bodyHalf)
                lineTo(sx - pdx * bodyHalf, sy - pdy * bodyHalf)
                close()
            }
            drawPath(outPath, c)
        } else {
            // Salida tenue en gris (línea más fina)
            val sx = cx + r * dirX
            val sy = cy + r * dirY
            val ex = cx + (r + w * 0.10f) * dirX
            val ey = cy + (r + w * 0.10f) * dirY
            drawLine(ArrowDimmed, Offset(sx, sy), Offset(ex, ey),
                ringThick * 0.6f, StrokeCap.Round)
        }
    }
}

// ── Llegada ───────────────────────────────────────────────────────────────────

private fun DrawScope.arrive(c: Color, bf: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.48f
    val boxHalf = w * 0.22f
    val sw = w * bf * 0.5f

    drawRoundRect(
        ArrowGreen,
        topLeft = Offset(cx - boxHalf, cy - boxHalf),
        size = Size(boxHalf * 2, boxHalf * 2),
        cornerRadius = CornerRadius(sw * 1.2f)
    )

    val checkStroke = Stroke(sw * 1.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val checkPath = Path().apply {
        moveTo(cx - boxHalf * 0.50f, cy)
        lineTo(cx - boxHalf * 0.10f, cy + boxHalf * 0.42f)
        lineTo(cx + boxHalf * 0.55f, cy - boxHalf * 0.42f)
    }
    drawPath(checkPath, Color.White, style = checkStroke)
}
