package com.motohud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motohud.data.NavigationState
import com.motohud.data.formatAltitude
import com.motohud.data.formatDistance
import com.motohud.data.formatSlope
import com.motohud.ui.components.ArrowWhite
import com.motohud.ui.components.ArrowYellow
import com.motohud.ui.components.ManeuverArrow
import kotlin.math.abs

// Paleta
private val BgColor       = Color(0xFF080808)
private val SepColor      = Color(0xFF222222)
private val SpeedGreen    = Color(0xFF1D9E75)
private val SpeedRed      = Color(0xFFE24B4A)
private val LimitRed      = Color(0xFFE24B4A)
private val LimitRedDark  = Color(0xFF7A2020)
private val SlopeUp       = Color(0xFFE24B4A)
private val SlopeDown     = Color(0xFF1D9E75)
private val SlopeFlat     = Color(0xFF666666)
private val TextPrimary   = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFFAAAAAA)
private val TextMuted     = Color(0xFF888888)
private val YellowMuted   = Color(0xFFA07C20)

@Composable
fun HudScreen(viewModel: HudViewModel) {
    val state by viewModel.navState.collectAsStateWithLifecycle()
    var showRoutePlanner by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgColor)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            MainManeuverZone(modifier = Modifier.weight(1f), state = state)
            Separator()
            NextManeuverBand(state = state)
            Separator()
            SpeedBar(state = state)
        }

        GpsIndicator(
            fixed = state.gpsFixed,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        )

        // Botón flotante para abrir planificador
        FloatingActionButton(
            onClick = { showRoutePlanner = true },
            containerColor = Color(0xFF1D1D1D),
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(22.dp)
        ) {
            Text("R", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        if (showRoutePlanner) {
            RoutePlannerScreen(
                viewModel = viewModel,
                onClose = { showRoutePlanner = false }
            )
        }
    }
}

// ── Main maneuver zone ────────────────────────────────────────────────────────

@Composable
private fun MainManeuverZone(modifier: Modifier, state: NavigationState) {
    val (distVal, distUnit) = formatDistance(state.distanceToManeuverM)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = distVal,
                fontSize = 68.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
                letterSpacing = (-2).sp,
                lineHeight = 72.sp
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = distUnit,
                fontSize = 26.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        ManeuverArrow(
            maneuver = state.currentManeuver,
            color = ArrowWhite,
            modifier = Modifier.size(240.dp),
            strokeWidthFraction = 0.085f
        )
    }
}

// ── Next maneuver band ────────────────────────────────────────────────────────

@Composable
private fun NextManeuverBand(state: NavigationState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NextArrowHalf(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            state = state
        )
        Box(
            modifier = Modifier
                .width(0.5.dp)
                .fillMaxHeight()
                .background(SepColor)
        )
        AltitudeSlopeHalf(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            state = state
        )
    }
}

@Composable
private fun NextArrowHalf(modifier: Modifier, state: NavigationState) {
    val (distVal, distUnit) = formatDistance(state.distanceToNextManeuverM)

    Row(
        modifier = modifier.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = distVal,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                color = ArrowYellow,
                lineHeight = 24.sp
            )
            Text(
                text = distUnit,
                fontSize = 12.sp,
                color = YellowMuted,
                modifier = Modifier.padding(top = 3.dp)
            )
        }

        Spacer(Modifier.width(10.dp))

        ManeuverArrow(
            maneuver = state.nextManeuver,
            color = ArrowYellow,
            modifier = Modifier.size(80.dp),
            strokeWidthFraction = 0.10f
        )
    }
}

@Composable
private fun AltitudeSlopeHalf(modifier: Modifier, state: NavigationState) {
    val slopeColor = when {
        abs(state.slopePercent) < 1f -> SlopeFlat
        state.slopePercent > 0f      -> SlopeUp
        else                         -> SlopeDown
    }

    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = formatAltitude(state.altitudeMeters),
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary,
            lineHeight = 28.sp,
            letterSpacing = (-1).sp
        )
        Text(
            text = "m altitud",
            fontSize = 11.sp,
            color = TextMuted,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 2.dp)
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = formatSlope(state.slopePercent),
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            color = slopeColor,
            lineHeight = 26.sp
        )
        Text(
            text = "desnivel",
            fontSize = 11.sp,
            color = Color(0xFF555555),
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

// ── Speed bar ─────────────────────────────────────────────────────────────────

@Composable
private fun SpeedBar(state: NavigationState) {
    val overLimit = state.speedLimitKmh > 0 && state.speedKmh > state.speedLimitKmh
    val speedColor = if (overLimit) SpeedRed else SpeedGreen

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 16.dp)
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Velocidad
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = state.speedKmh.toString(),
                fontSize = 86.sp,
                fontWeight = FontWeight.Medium,
                color = speedColor,
                lineHeight = 90.sp,
                letterSpacing = (-4).sp
            )
            Text(
                text = "km/h",
                fontSize = 13.sp,
                color = TextMuted,
                letterSpacing = 2.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // Límite — círculo rojo con número en rojo (estilo señal vial)
        SpeedLimitCircle(limit = state.speedLimitKmh)
    }
}

@Composable
private fun SpeedLimitCircle(limit: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(72.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val sw = 4.dp.toPx()
                drawCircle(
                    color = LimitRed,
                    radius = (size.minDimension - sw) / 2f,
                    style = Stroke(width = sw)
                )
            }
            Text(
                text = if (limit > 0) limit.toString() else "–",
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium,
                color = LimitRed,
                textAlign = TextAlign.Center
            )
        }
        Text(
            text = "límite",
            fontSize = 11.sp,
            color = LimitRedDark,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 5.dp)
        )
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

@Composable
private fun Separator() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .padding(horizontal = 16.dp)
            .background(SepColor)
    )
}

@Composable
private fun GpsIndicator(fixed: Boolean, modifier: Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (fixed) SpeedGreen else SpeedRed)
        )
        Text(
            text = if (fixed) "GPS" else "NO GPS",
            fontSize = 11.sp,
            color = if (fixed) SpeedGreen else SpeedRed,
            letterSpacing = 1.sp
        )
    }
}
