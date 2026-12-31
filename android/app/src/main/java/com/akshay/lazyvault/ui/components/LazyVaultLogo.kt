package com.akshay.lazyvault.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val LAZYVAULT_BRACKETS_PATH =
    "M2.00 4.33 L5.80 8.13 V16.40 A1.80 1.80 0 0 0 7.60 18.20 H15.87 L19.67 22.00 H7.40 " +
        "C4.42 22.00 2.00 19.58 2.00 16.60 Z " +
        "M22.00 19.67 L18.20 15.87 V7.60 A1.80 1.80 0 0 0 16.40 5.80 H8.13 L4.33 2.00 H16.60 " +
        "C19.58 2.00 22.00 4.42 22.00 7.40 Z"

private const val LAZYVAULT_NODE_PATH =
    "M12.00 9.00 A3.00 3.00 0 1 0 12.00 15.00 A3.00 3.00 0 1 0 12.00 9.00 Z"

private val LazyVaultLogoVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "LazyVaultLogo",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(LAZYVAULT_BRACKETS_PATH).toNodes(),
            fill = SolidColor(Color.White),
        )
        addPath(
            pathData = PathParser().parsePathString(LAZYVAULT_NODE_PATH).toNodes(),
            fill = SolidColor(Color.White),
        )
    }.build()
}

/**
 * Canonical LazyVault "Split-Vault Bridge" mark (`viewBox="0 0 24 24"`).
 * Renders in pure Jetpack Compose using the active [LocalContentColor] by default.
 */
@Composable
fun LazyVaultLogo(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    Icon(
        imageVector = LazyVaultLogoVector,
        contentDescription = contentDescription,
        tint = color,
        modifier = modifier.size(size),
    )
}
