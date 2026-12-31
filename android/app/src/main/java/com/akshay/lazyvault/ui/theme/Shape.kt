package com.akshay.lazyvault.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive (M3E) corner & organic shape system for LazyVault.
 * Mirrors the web app's Shapes.tsx curves in normalized [0, 1] x [0, 1] space.
 */
val PillShape = RoundedCornerShape(9999.dp)
val SectionCardShape = RoundedCornerShape(28.dp)
val BentoTileShape = RoundedCornerShape(24.dp)
val DialogShape = RoundedCornerShape(32.dp)
val BottomSheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
val MenuPopoverShape = RoundedCornerShape(22.dp)
val MenuItemShape = RoundedCornerShape(16.dp)
val ConnectedInnerCorner: Dp = 6.dp
val ConnectedGap: Dp = 2.dp

val LazyVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Expressive organic shape catalog matching the web design system.
 */
enum class M3OrganicShape {
    Clover,
    Cookie7,
    Cookie9,
    Cookie12,
    Flower,
    Arch,
    Gem,
    Squircle,
    Pill,
    Circle,
}

/**
 * Maps an [M3OrganicShape] enum entry to its Compose [Shape] implementation.
 */
fun shapeFor(shape: M3OrganicShape): Shape = when (shape) {
    M3OrganicShape.Clover -> CloverShape
    M3OrganicShape.Cookie7 -> CookieShape7
    M3OrganicShape.Cookie9 -> CookieShape9
    M3OrganicShape.Cookie12 -> CookieShape12
    M3OrganicShape.Flower -> FlowerShape
    M3OrganicShape.Arch -> ArchShape
    M3OrganicShape.Gem -> GemShape
    M3OrganicShape.Squircle -> SquircleShape
    M3OrganicShape.Pill -> PillShape
    M3OrganicShape.Circle -> CircleShape
}

/**
 * Computes the corner shape for an item in an M3E connected button group:
 * outer edges are pill-rounded; inner shared edges tighten to [innerRadius];
 * the active/selected item morphs all corners to full pill.
 */
fun connectedSegmentShape(
    index: Int,
    count: Int,
    selected: Boolean,
    innerRadius: Dp = ConnectedInnerCorner,
    outerRadius: Dp = 9999.dp,
): RoundedCornerShape = when {
    selected || count <= 1 -> RoundedCornerShape(outerRadius)
    index == 0 -> RoundedCornerShape(
        topStart = outerRadius,
        bottomStart = outerRadius,
        topEnd = innerRadius,
        bottomEnd = innerRadius,
    )
    index == count - 1 -> RoundedCornerShape(
        topStart = innerRadius,
        bottomStart = innerRadius,
        topEnd = outerRadius,
        bottomEnd = outerRadius,
    )
    else -> RoundedCornerShape(innerRadius)
}

/**
 * Smooth closed Catmull-Rom spline -> cubic Bezier converter for organic polar shapes.
 */
private fun buildClosedSmoothPath(points: List<Offset>, tension: Float = 1f): Path {
    val path = Path()
    if (points.isEmpty()) return path
    val n = points.size
    path.moveTo(points[0].x, points[0].y)
    val factor = tension / 6f
    for (i in 0 until n) {
        val p0 = points[(i - 1 + n) % n]
        val p1 = points[i]
        val p2 = points[(i + 1) % n]
        val p3 = points[(i + 2) % n]
        val c1x = p1.x + (p2.x - p0.x) * factor
        val c1y = p1.y + (p2.y - p0.y) * factor
        val c2x = p2.x - (p3.x - p1.x) * factor
        val c2y = p2.y - (p3.y - p1.y) * factor
        path.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
    }
    path.close()
    return path
}

/**
 * 4-leaf clover shape scaled to the composable's bounding box.
 */
@Immutable
object CloverShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0.8702f * w, 0.5f * h)
            cubicTo(0.8702f * w, 0.5402f * h, 0.9312f * w, 0.574f * h, 0.9504f * w, 0.6207f * h)
            cubicTo(0.9695f * w, 0.6673f * h, 0.9897f * w, 0.7298f * h, 0.985f * w, 0.78f * h)
            cubicTo(0.9803f * w, 0.8303f * h, 0.9564f * w, 0.888f * h, 0.9222f * w, 0.9222f * h)
            cubicTo(0.888f * w, 0.9564f * h, 0.8303f * w, 0.9803f * h, 0.78f * w, 0.985f * h)
            cubicTo(0.7298f * w, 0.9897f * h, 0.6673f * w, 0.9695f * h, 0.6207f * w, 0.9504f * h)
            cubicTo(0.574f * w, 0.9312f * h, 0.5402f * w, 0.8702f * h, 0.5f * w, 0.8702f * h)
            cubicTo(0.4598f * w, 0.8702f * h, 0.426f * w, 0.9312f * h, 0.3793f * w, 0.9504f * h)
            cubicTo(0.3327f * w, 0.9695f * h, 0.2702f * w, 0.9897f * h, 0.22f * w, 0.985f * h)
            cubicTo(0.1697f * w, 0.9803f * h, 0.112f * w, 0.9564f * h, 0.0778f * w, 0.9222f * h)
            cubicTo(0.0436f * w, 0.888f * h, 0.0197f * w, 0.8303f * h, 0.015f * w, 0.78f * h)
            cubicTo(0.0103f * w, 0.7298f * h, 0.0305f * w, 0.6673f * h, 0.0496f * w, 0.6207f * h)
            cubicTo(0.0688f * w, 0.574f * h, 0.1298f * w, 0.5402f * h, 0.1298f * w, 0.5f * h)
            cubicTo(0.1298f * w, 0.4598f * h, 0.0688f * w, 0.426f * h, 0.0496f * w, 0.3793f * h)
            cubicTo(0.0305f * w, 0.3327f * h, 0.0103f * w, 0.2702f * h, 0.015f * w, 0.22f * h)
            cubicTo(0.0197f * w, 0.1697f * h, 0.0436f * w, 0.112f * h, 0.0778f * w, 0.0778f * h)
            cubicTo(0.112f * w, 0.0436f * h, 0.1697f * w, 0.0197f * h, 0.22f * w, 0.015f * h)
            cubicTo(0.2702f * w, 0.0103f * h, 0.3327f * w, 0.0305f * h, 0.3793f * w, 0.0496f * h)
            cubicTo(0.426f * w, 0.0688f * h, 0.4598f * w, 0.1298f * h, 0.5f * w, 0.1298f * h)
            cubicTo(0.5402f * w, 0.1298f * h, 0.574f * w, 0.0688f * h, 0.6207f * w, 0.0496f * h)
            cubicTo(0.6673f * w, 0.0305f * h, 0.7298f * w, 0.0103f * h, 0.78f * w, 0.015f * h)
            cubicTo(0.8303f * w, 0.0197f * h, 0.888f * w, 0.0436f * h, 0.9222f * w, 0.0778f * h)
            cubicTo(0.9564f * w, 0.112f * h, 0.9803f * w, 0.1697f * h, 0.985f * w, 0.22f * h)
            cubicTo(0.9897f * w, 0.2702f * h, 0.9695f * w, 0.3327f * h, 0.9504f * w, 0.3793f * h)
            cubicTo(0.9312f * w, 0.426f * h, 0.8702f * w, 0.4598f * h, 0.8702f * w, 0.5f * h)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Smooth scalloped cookie shape supporting arbitrary lobe counts (7, 9, 12, ...).
 */
@Immutable
data class CookieShape(val sides: Int = 9) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val safeSides = sides.coerceAtLeast(3)
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rx = size.width * 0.485f
        val ry = size.height * 0.485f
        val waveDepth = when {
            safeSides <= 7 -> 0.105f
            safeSides <= 9 -> 0.088f
            else -> 0.07f
        }
        val samples = safeSides * 2
        val points = List(samples) { i ->
            val angle = -PI / 2.0 + (2.0 * PI * i) / samples
            val scale = if (i % 2 == 0) 1f else (1f - waveDepth)
            Offset(
                x = cx + (rx * scale * cos(angle)).toFloat(),
                y = cy + (ry * scale * sin(angle)).toFloat(),
            )
        }
        return Outline.Generic(buildClosedSmoothPath(points, tension = 1.0f))
    }
}

private val CookieShape7 = CookieShape(7)
private val CookieShape9 = CookieShape(9)
private val CookieShape12 = CookieShape(12)

/**
 * 8-petal starburst/flower shape scaled to the composable's bounding box.
 */
@Immutable
object FlowerShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0.5f * w, 0.015f * h)
            cubicTo(0.5281f * w, 0.015f * h, 0.5627f * w, 0.0475f * h, 0.5843f * w, 0.0761f * h)
            cubicTo(0.606f * w, 0.1046f * h, 0.604f * w, 0.1756f * h, 0.6299f * w, 0.1863f * h)
            cubicTo(0.6559f * w, 0.1971f * h, 0.7046f * w, 0.1455f * h, 0.7401f * w, 0.1406f * h)
            cubicTo(0.7756f * w, 0.1357f * h, 0.8231f * w, 0.1372f * h, 0.8429f * w, 0.1571f * h)
            cubicTo(0.8628f * w, 0.1769f * h, 0.8643f * w, 0.2244f * h, 0.8594f * w, 0.2599f * h)
            cubicTo(0.8545f * w, 0.2954f * h, 0.8029f * w, 0.3441f * h, 0.8137f * w, 0.3701f * h)
            cubicTo(0.8244f * w, 0.396f * h, 0.8954f * w, 0.394f * h, 0.9239f * w, 0.4157f * h)
            cubicTo(0.9525f * w, 0.4373f * h, 0.985f * w, 0.4719f * h, 0.985f * w, 0.5f * h)
            cubicTo(0.985f * w, 0.5281f * h, 0.9525f * w, 0.5627f * h, 0.9239f * w, 0.5843f * h)
            cubicTo(0.8954f * w, 0.606f * h, 0.8244f * w, 0.604f * h, 0.8137f * w, 0.6299f * h)
            cubicTo(0.8029f * w, 0.6559f * h, 0.8545f * w, 0.7046f * h, 0.8594f * w, 0.7401f * h)
            cubicTo(0.8643f * w, 0.7756f * h, 0.8628f * w, 0.8231f * h, 0.8429f * w, 0.8429f * h)
            cubicTo(0.8231f * w, 0.8628f * h, 0.7756f * w, 0.8643f * h, 0.7401f * w, 0.8594f * h)
            cubicTo(0.7046f * w, 0.8545f * h, 0.6559f * w, 0.8029f * h, 0.6299f * w, 0.8137f * h)
            cubicTo(0.604f * w, 0.8244f * h, 0.606f * w, 0.8954f * h, 0.5843f * w, 0.9239f * h)
            cubicTo(0.5627f * w, 0.9525f * h, 0.5281f * w, 0.985f * h, 0.5f * w, 0.985f * h)
            cubicTo(0.4719f * w, 0.985f * h, 0.4373f * w, 0.9525f * h, 0.4157f * w, 0.9239f * h)
            cubicTo(0.394f * w, 0.8954f * h, 0.396f * w, 0.8244f * h, 0.3701f * w, 0.8137f * h)
            cubicTo(0.3441f * w, 0.8029f * h, 0.2954f * w, 0.8545f * h, 0.2599f * w, 0.8594f * h)
            cubicTo(0.2244f * w, 0.8643f * h, 0.1769f * w, 0.8628f * h, 0.1571f * w, 0.8429f * h)
            cubicTo(0.1372f * w, 0.8231f * h, 0.1357f * w, 0.7756f * h, 0.1406f * w, 0.7401f * h)
            cubicTo(0.1455f * w, 0.7046f * h, 0.1971f * w, 0.6559f * h, 0.1863f * w, 0.6299f * h)
            cubicTo(0.1756f * w, 0.604f * h, 0.1046f * w, 0.606f * h, 0.0761f * w, 0.5843f * h)
            cubicTo(0.0475f * w, 0.5627f * h, 0.015f * w, 0.5281f * h, 0.015f * w, 0.5f * h)
            cubicTo(0.015f * w, 0.4719f * h, 0.0475f * w, 0.4373f * h, 0.0761f * w, 0.4157f * h)
            cubicTo(0.1046f * w, 0.394f * h, 0.1756f * w, 0.396f * h, 0.1863f * w, 0.3701f * h)
            cubicTo(0.1971f * w, 0.3441f * h, 0.1455f * w, 0.2954f * h, 0.1406f * w, 0.2599f * h)
            cubicTo(0.1357f * w, 0.2244f * h, 0.1372f * w, 0.1769f * h, 0.1571f * w, 0.1571f * h)
            cubicTo(0.1769f * w, 0.1372f * h, 0.2244f * w, 0.1357f * h, 0.2599f * w, 0.1406f * h)
            cubicTo(0.2954f * w, 0.1455f * h, 0.3441f * w, 0.1971f * h, 0.3701f * w, 0.1863f * h)
            cubicTo(0.396f * w, 0.1756f * h, 0.394f * w, 0.1046f * h, 0.4157f * w, 0.0761f * h)
            cubicTo(0.4373f * w, 0.0475f * h, 0.4719f * w, 0.015f * h, 0.5f * w, 0.015f * h)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Architectural rounded arch shape.
 */
@Immutable
object ArchShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0.5f * w, 0.02f * h)
            cubicTo(0.76f * w, 0.02f * h, 0.96f * w, 0.22f * h, 0.96f * w, 0.48f * h)
            lineTo(0.96f * w, 0.80f * h)
            cubicTo(0.96f * w, 0.90f * h, 0.88f * w, 0.98f * h, 0.78f * w, 0.98f * h)
            lineTo(0.22f * w, 0.98f * h)
            cubicTo(0.12f * w, 0.98f * h, 0.04f * w, 0.90f * h, 0.04f * w, 0.80f * h)
            lineTo(0.04f * w, 0.48f * h)
            cubicTo(0.04f * w, 0.22f * h, 0.24f * w, 0.02f * h, 0.5f * w, 0.02f * h)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Soft faceted diamond/gem shape.
 */
@Immutable
object GemShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0.5f * w, 0.015f * h)
            cubicTo(0.5892f * w, 0.015f * h, 0.6867f * w, 0.1517f * h, 0.7675f * w, 0.2325f * h)
            cubicTo(0.8483f * w, 0.3133f * h, 0.985f * w, 0.4108f * h, 0.985f * w, 0.5f * h)
            cubicTo(0.985f * w, 0.5892f * h, 0.8483f * w, 0.6867f * h, 0.7675f * w, 0.7675f * h)
            cubicTo(0.6867f * w, 0.8483f * h, 0.5892f * w, 0.985f * h, 0.5f * w, 0.985f * h)
            cubicTo(0.4108f * w, 0.985f * h, 0.3133f * w, 0.8483f * h, 0.2325f * w, 0.7675f * h)
            cubicTo(0.1517f * w, 0.6867f * h, 0.015f * w, 0.5892f * h, 0.015f * w, 0.5f * h)
            cubicTo(0.015f * w, 0.4108f * h, 0.1517f * w, 0.3133f * h, 0.2325f * w, 0.2325f * h)
            cubicTo(0.3133f * w, 0.1517f * h, 0.4108f * w, 0.015f * h, 0.5f * w, 0.015f * h)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Smooth superellipse / squircle shape.
 */
@Immutable
object SquircleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0.99f * w, 0.5f * h)
            cubicTo(0.99f * w, 0.5858f * h, 0.9874f * w, 0.6987f * h, 0.982f * w, 0.7574f * h)
            cubicTo(0.9766f * w, 0.8161f * h, 0.9686f * w, 0.8259f * h, 0.9576f * w, 0.8522f * h)
            cubicTo(0.9465f * w, 0.8786f * h, 0.933f * w, 0.8979f * h, 0.9155f * w, 0.9155f * h)
            cubicTo(0.8979f * w, 0.933f * h, 0.8786f * w, 0.9465f * h, 0.8522f * w, 0.9576f * h)
            cubicTo(0.8259f * w, 0.9686f * h, 0.8161f * w, 0.9766f * h, 0.7574f * w, 0.982f * h)
            cubicTo(0.6987f * w, 0.9874f * h, 0.5858f * w, 0.99f * h, 0.5f * w, 0.99f * h)
            cubicTo(0.4142f * w, 0.99f * h, 0.3013f * w, 0.9874f * h, 0.2426f * w, 0.982f * h)
            cubicTo(0.1839f * w, 0.9766f * h, 0.1741f * w, 0.9686f * h, 0.1478f * w, 0.9576f * h)
            cubicTo(0.1214f * w, 0.9465f * h, 0.1021f * w, 0.933f * h, 0.0845f * w, 0.9155f * h)
            cubicTo(0.067f * w, 0.8979f * h, 0.0535f * w, 0.8786f * h, 0.0424f * w, 0.8522f * h)
            cubicTo(0.0314f * w, 0.8259f * h, 0.0234f * w, 0.8161f * h, 0.018f * w, 0.7574f * h)
            cubicTo(0.0126f * w, 0.6987f * h, 0.01f * w, 0.5858f * h, 0.01f * w, 0.5f * h)
            cubicTo(0.01f * w, 0.4142f * h, 0.0126f * w, 0.3013f * h, 0.018f * w, 0.2426f * h)
            cubicTo(0.0234f * w, 0.1839f * h, 0.0314f * w, 0.1741f * h, 0.0424f * w, 0.1478f * h)
            cubicTo(0.0535f * w, 0.1214f * h, 0.067f * w, 0.1021f * h, 0.0845f * w, 0.0845f * h)
            cubicTo(0.1021f * w, 0.067f * h, 0.1214f * w, 0.0535f * h, 0.1478f * w, 0.0424f * h)
            cubicTo(0.1741f * w, 0.0314f * h, 0.1839f * w, 0.0234f * h, 0.2426f * w, 0.018f * h)
            cubicTo(0.3013f * w, 0.0126f * h, 0.4142f * w, 0.01f * h, 0.5f * w, 0.01f * h)
            cubicTo(0.5858f * w, 0.01f * h, 0.6987f * w, 0.0126f * h, 0.7574f * w, 0.018f * h)
            cubicTo(0.8161f * w, 0.0234f * h, 0.8259f * w, 0.0314f * h, 0.8522f * w, 0.0424f * h)
            cubicTo(0.8786f * w, 0.0535f * h, 0.8979f * w, 0.067f * h, 0.9155f * w, 0.0845f * h)
            cubicTo(0.933f * w, 0.1021f * h, 0.9465f * w, 0.1214f * h, 0.9576f * w, 0.1478f * h)
            cubicTo(0.9686f * w, 0.1741f * h, 0.9766f * w, 0.1839f * h, 0.982f * w, 0.2426f * h)
            cubicTo(0.9874f * w, 0.3013f * h, 0.99f * w, 0.4142f * h, 0.99f * w, 0.5f * h)
            close()
        }
        return Outline.Generic(path)
    }
}
