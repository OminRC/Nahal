package com.ominrc.scrlock.ui.lock

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import com.ominrc.scrlock.ui.theme.BarkBrown
import com.ominrc.scrlock.ui.theme.SaplingGreen
import com.ominrc.scrlock.ui.theme.SaplingGreenLight
import kotlin.math.cos
import kotlin.math.sin

private data class BranchSpec(
    val bandStart: Float,
    val bandEnd: Float,
    val angleDeg: Float,
    val lengthFrac: Float,
    val heightFrac: Float,
)

private val BRANCHES = listOf(
    BranchSpec(0.15f, 0.35f, -40f, 0.35f, 0.35f),
    BranchSpec(0.20f, 0.40f, 35f, 0.32f, 0.45f),
    BranchSpec(0.35f, 0.55f, -25f, 0.40f, 0.65f),
    BranchSpec(0.40f, 0.60f, 30f, 0.38f, 0.75f),
    BranchSpec(0.55f, 0.75f, -15f, 0.42f, 0.90f),
    BranchSpec(0.60f, 0.80f, 20f, 0.40f, 0.95f),
)

/** Remaps [global] from the [start]..[end] band onto a smooth 0..1 fraction. */
private fun bandProgress(global: Float, start: Float, end: Float): Float =
    ((global - start) / (end - start)).coerceIn(0f, 1f)

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Procedural, continuously-interpolated tree growth: every dimension
 * (trunk height, branch length, canopy radius, leaf color) is a smooth
 * function of [progress], so the sapling visibly grows frame by frame
 * instead of jumping between discrete illustrations.
 */
@Composable
fun TreeCanvas(progress: Float, modifier: Modifier = Modifier) {
    val clamped = progress.coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val groundY = h * 0.85f
        val centerX = w / 2f

        drawLine(
            color = BarkBrown.copy(alpha = 0.6f),
            start = Offset(0f, groundY),
            end = Offset(w, groundY),
            strokeWidth = h * 0.01f,
        )

        val maxTrunkHeight = h * 0.55f
        val minTrunkHeight = h * 0.08f
        val trunkHeight = lerpF(minTrunkHeight, maxTrunkHeight, clamped)
        val trunkBaseWidth = lerpF(w * 0.03f, w * 0.09f, clamped)
        val trunkTopY = groundY - trunkHeight

        val trunkPath = Path().apply {
            moveTo(centerX - trunkBaseWidth / 2f, groundY)
            lineTo(centerX - trunkBaseWidth * 0.2f, trunkTopY)
            lineTo(centerX + trunkBaseWidth * 0.2f, trunkTopY)
            lineTo(centerX + trunkBaseWidth / 2f, groundY)
            close()
        }
        drawPath(trunkPath, color = BarkBrown)

        for (branch in BRANCHES) {
            val local = bandProgress(clamped, branch.bandStart, branch.bandEnd)
            if (local <= 0f) continue

            val attachY = groundY - trunkHeight * branch.heightFrac
            val length = (w * 0.35f) * branch.lengthFrac * local
            val angleRad = Math.toRadians(branch.angleDeg.toDouble())
            val endX = centerX + length * sin(angleRad).toFloat()
            val endY = attachY - length * cos(angleRad).toFloat()

            drawLine(
                color = BarkBrown.copy(alpha = 0.9f),
                start = Offset(centerX, attachY),
                end = Offset(endX, endY),
                strokeWidth = lerpF(w * 0.008f, w * 0.02f, local),
            )
        }

        val canopyProgress = bandProgress(clamped, 0.08f, 1f)
        if (canopyProgress > 0f) {
            val canopyCenter = Offset(centerX, trunkTopY - h * 0.02f)
            val maxRadius = w * 0.3f
            val baseRadius = w * 0.05f
            val radius = lerpF(baseRadius, maxRadius, canopyProgress)
            val leafColor = lerp(SaplingGreenLight, SaplingGreen, canopyProgress)

            drawCircle(color = leafColor.copy(alpha = 0.95f), radius = radius, center = canopyCenter)

            if (canopyProgress > 0.3f) {
                val sideProgress = bandProgress(canopyProgress, 0.3f, 1f)
                val sideRadius = radius * 0.6f * sideProgress
                drawCircle(
                    color = leafColor.copy(alpha = 0.9f),
                    radius = sideRadius,
                    center = canopyCenter + Offset(-radius * 0.7f, radius * 0.2f),
                )
                drawCircle(
                    color = leafColor.copy(alpha = 0.9f),
                    radius = sideRadius,
                    center = canopyCenter + Offset(radius * 0.7f, radius * 0.2f),
                )
            }
        }
    }
}
