package com.akshay.lazyvault.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akshay.lazyvault.ui.theme.BentoTileShape
import com.akshay.lazyvault.ui.theme.ConnectedGap
import com.akshay.lazyvault.ui.theme.ConnectedInnerCorner
import com.akshay.lazyvault.ui.theme.M3Motion
import com.akshay.lazyvault.ui.theme.M3OrganicShape
import com.akshay.lazyvault.ui.theme.MenuItemShape
import com.akshay.lazyvault.ui.theme.MenuPopoverShape
import com.akshay.lazyvault.ui.theme.PillShape
import com.akshay.lazyvault.ui.theme.SectionCardShape
import com.akshay.lazyvault.ui.theme.extendedColors
import com.akshay.lazyvault.ui.theme.rememberAmbientDriftProgress
import com.akshay.lazyvault.ui.theme.rememberAmbientPulseScale
import com.akshay.lazyvault.ui.theme.rememberAmbientSpinAngle
import com.akshay.lazyvault.ui.theme.rememberLiveDotAlpha
import com.akshay.lazyvault.ui.theme.shapeFor
import com.akshay.lazyvault.ui.theme.tabularNums

/**
 * Tonal semantic roles for M3E badges, tiles, and organic containers.
 */
enum class M3BadgeTone {
    Primary,
    Secondary,
    Tertiary,
    Success,
    Warning,
    Info,
    Error,
    Surface,
    SurfaceHigh,
}

enum class M3ShapeAnimation {
    None,
    Drift,
    SpinSlow,
    Pulse,
}

@Composable
fun resolveBadgeColors(
    tone: M3BadgeTone,
    solid: Boolean = false,
): Pair<Color, Color> {
    val cs = MaterialTheme.colorScheme
    val ext = MaterialTheme.extendedColors
    return when (tone) {
        M3BadgeTone.Primary -> if (solid) cs.primary to cs.onPrimary else cs.primaryContainer to cs.onPrimaryContainer
        M3BadgeTone.Secondary -> if (solid) cs.secondary to cs.onSecondary else cs.secondaryContainer to cs.onSecondaryContainer
        M3BadgeTone.Tertiary -> if (solid) cs.tertiary to cs.onTertiary else cs.tertiaryContainer to cs.onTertiaryContainer
        M3BadgeTone.Success -> if (solid) ext.success to ext.onSuccess else ext.successContainer to ext.onSuccessContainer
        M3BadgeTone.Warning -> if (solid) ext.warning to ext.onWarning else ext.warningContainer to ext.onWarningContainer
        M3BadgeTone.Info -> if (solid) ext.info to ext.onInfo else ext.infoContainer to ext.onInfoContainer
        M3BadgeTone.Error -> if (solid) cs.error to cs.onError else cs.errorContainer to cs.onErrorContainer
        M3BadgeTone.Surface -> if (solid) cs.inverseSurface to cs.inverseOnSurface else cs.surfaceContainer to cs.onSurface
        M3BadgeTone.SurfaceHigh -> if (solid) cs.surfaceContainerHighest to cs.onSurface else cs.surfaceContainerHigh to cs.onSurface
    }
}

/**
 * Expressive M3E organic shape badge with smooth spring morphing between [shape] and [morphTo]
 * on press or active state, plus optional subtle ambient motion.
 * Enforces >= 48dp touch target when interactive ([onClick] != null).
 */
@Composable
fun M3ShapeBadge(
    shape: M3OrganicShape,
    modifier: Modifier = Modifier,
    morphTo: M3OrganicShape? = null,
    size: Dp = 44.dp,
    tone: M3BadgeTone = M3BadgeTone.Primary,
    solid: Boolean = false,
    active: Boolean = false,
    animate: M3ShapeAnimation = M3ShapeAnimation.None,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val (bgColor, fgColor) = resolveBadgeColors(tone = tone, solid = solid)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val showMorphed = morphTo != null && (active || pressed)

    val primaryAlpha by animateFloatAsState(
        targetValue = if (showMorphed) 0f else 1f,
        animationSpec = M3Motion.EffectsDefault,
        label = "shapePrimaryAlpha",
    )
    val primaryScale by animateFloatAsState(
        targetValue = if (showMorphed) 0.88f else if (pressed) 0.94f else 1f,
        animationSpec = M3Motion.SpatialDefault,
        label = "shapePrimaryScale",
    )
    val primaryRotation by animateFloatAsState(
        targetValue = if (showMorphed) 12f else 0f,
        animationSpec = M3Motion.SpatialDefault,
        label = "shapePrimaryRot",
    )
    val targetAlpha by animateFloatAsState(
        targetValue = if (showMorphed) 1f else 0f,
        animationSpec = M3Motion.EffectsDefault,
        label = "shapeMorphAlpha",
    )
    val targetScale by animateFloatAsState(
        targetValue = if (showMorphed) (if (pressed) 0.96f else 1f) else 1.1f,
        animationSpec = M3Motion.SpatialDefault,
        label = "shapeMorphScale",
    )
    val targetRotation by animateFloatAsState(
        targetValue = if (showMorphed) 0f else -12f,
        animationSpec = M3Motion.SpatialDefault,
        label = "shapeMorphRot",
    )

    val spinAngle = if (animate == M3ShapeAnimation.SpinSlow) {
        rememberAmbientSpinAngle().value
    } else 0f
    val pulseScale = if (animate == M3ShapeAnimation.Pulse) {
        rememberAmbientPulseScale().value
    } else 1f
    val driftProgress = if (animate == M3ShapeAnimation.Drift) {
        rememberAmbientDriftProgress().value
    } else 0f

    val ambientMod = Modifier.graphicsLayer {
        when (animate) {
            M3ShapeAnimation.SpinSlow -> rotationZ = spinAngle
            M3ShapeAnimation.Pulse -> {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            M3ShapeAnimation.Drift -> {
                translationY = (driftProgress - 0.5f) * 8f
                rotationZ = (driftProgress - 0.5f) * 8f
            }
            M3ShapeAnimation.None -> Unit
        }
    }

    val interactiveMod = if (onClick != null) {
        Modifier
            .size(maxOf(size, 48.dp))
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else Modifier
            )
    } else {
        Modifier.size(size)
    }

    Box(
        modifier = modifier.then(interactiveMod),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .then(ambientMod),
            contentAlignment = Alignment.Center,
        ) {
            // Base organic layer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = primaryAlpha
                        scaleX = primaryScale
                        scaleY = primaryScale
                        rotationZ = primaryRotation
                    }
                    .clip(shapeFor(shape))
                    .background(bgColor),
            )

            // Morphed target organic layer
            if (morphTo != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = targetAlpha
                            scaleX = targetScale
                            scaleY = targetScale
                            rotationZ = targetRotation
                        }
                        .clip(shapeFor(morphTo))
                        .background(bgColor),
                )
            }
        }

        CompositionLocalProvider(LocalContentColor provides fgColor) {
            Box(
                modifier = Modifier.graphicsLayer {
                    val fgScale = if (pressed) 0.94f else if (showMorphed) 1.04f else 1f
                    scaleX = fgScale
                    scaleY = fgScale
                },
                contentAlignment = Alignment.Center,
                content = content,
            )
        }
    }
}

/**
 * Subtle living organic background shapes floating behind hero sections and sheets.
 * Uses pure tonal containers with gentle drift & slow rotation.
 */
@Composable
fun M3AmbientBackground(
    modifier: Modifier = Modifier,
    primaryShape: M3OrganicShape = M3OrganicShape.Clover,
    secondaryShape: M3OrganicShape = M3OrganicShape.Cookie9,
    tertiaryShape: M3OrganicShape = M3OrganicShape.Flower,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val drift = rememberAmbientDriftProgress(durationMillis = 12000).value
    val slowSpin = rememberAmbientSpinAngle(durationMillis = 48000).value

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 68.dp, y = (-52).dp)
                .size(220.dp)
                .graphicsLayer {
                    alpha = 0.34f
                    translationX = (drift - 0.5f) * 20f
                    translationY = (drift - 0.5f) * -18f
                    rotationZ = slowSpin * 0.4f
                }
                .clip(shapeFor(primaryShape))
                .background(cs.primaryContainer),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-76).dp, y = 40.dp)
                .size(180.dp)
                .graphicsLayer {
                    alpha = 0.28f
                    translationX = (0.5f - drift) * 16f
                    translationY = (drift - 0.5f) * 22f
                    rotationZ = -slowSpin * 0.35f
                }
                .clip(shapeFor(secondaryShape))
                .background(cs.secondaryContainer),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 48.dp, y = 56.dp)
                .size(150.dp)
                .graphicsLayer {
                    alpha = 0.26f
                    translationY = (0.5f - drift) * 14f
                    rotationZ = slowSpin * 0.6f
                }
                .clip(shapeFor(tertiaryShape))
                .background(cs.tertiaryContainer),
        )
        content()
    }
}

/**
 * Menu entry definition for [M3SplitButton].
 */
data class M3SplitMenuItem(
    val id: String,
    val label: String,
    val description: String? = null,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Material 3 Expressive Split Button:
 * - Outer ends are full pill (9999dp); inner connected edges tighten to 6dp with a 2dp gap.
 * - Trailing dropdown trigger morphs to a full pill when the menu is open.
 * - [primaryDisabled] disables only the primary action while keeping secondary menu items reachable.
 */
@Composable
fun M3SplitButton(
    label: String,
    onClick: () -> Unit,
    items: List<M3SplitMenuItem>,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    primaryDisabled: Boolean = false,
    tonal: Boolean = false,
    menuContentDescription: String = "More actions",
) {
    var expanded by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val containerColor = if (tonal) cs.secondaryContainer else cs.primary
    val contentColor = if (tonal) cs.onSecondaryContainer else cs.onPrimary

    val trailingInnerCorner by animateDpAsState(
        targetValue = if (expanded) 24.dp else ConnectedInnerCorner,
        animationSpec = M3Motion.SpatialFastDp,
        label = "splitTrailingInner",
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = M3Motion.SpatialFast,
        label = "splitChevronRot",
    )

    val isPrimaryEnabled = enabled && !primaryDisabled

    Box(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(ConnectedGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Primary pill segment (left pill, right 6dp inner edge)
            Surface(
                onClick = onClick,
                enabled = isPrimaryEnabled,
                shape = RoundedCornerShape(
                    topStart = 9999.dp,
                    bottomStart = 9999.dp,
                    topEnd = ConnectedInnerCorner,
                    bottomEnd = ConnectedInnerCorner,
                ),
                color = if (isPrimaryEnabled) containerColor else cs.onSurface.copy(alpha = 0.12f),
                contentColor = if (isPrimaryEnabled) contentColor else cs.onSurface.copy(alpha = 0.38f),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Row(
                    modifier = Modifier.padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Attached dropdown trigger (left 6dp inner edge -> full pill when open)
            Surface(
                onClick = { expanded = !expanded },
                enabled = enabled,
                shape = RoundedCornerShape(
                    topStart = trailingInnerCorner,
                    bottomStart = trailingInnerCorner,
                    topEnd = 9999.dp,
                    bottomEnd = 9999.dp,
                ),
                color = if (enabled) containerColor else cs.onSurface.copy(alpha = 0.12f),
                contentColor = if (enabled) contentColor else cs.onSurface.copy(alpha = 0.38f),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 48.dp)
                    .semantics { contentDescription = menuContentDescription },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronRotation },
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MenuPopoverShape,
            containerColor = cs.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
        ) {
            items.forEach { item ->
                val itemColor = if (item.destructive) cs.error else cs.onSurface
                DropdownMenuItem(
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (item.enabled) itemColor else cs.onSurface.copy(alpha = 0.38f),
                            )
                            if (item.description != null) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    leadingIcon = if (item.icon != null) {
                        {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (item.enabled) itemColor else cs.onSurface.copy(alpha = 0.38f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else null,
                    enabled = item.enabled,
                    onClick = {
                        expanded = false
                        item.onClick()
                    },
                    colors = MenuDefaults.itemColors(
                        textColor = itemColor,
                        leadingIconColor = itemColor,
                    ),
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clip(MenuItemShape)
                        .heightIn(min = 48.dp),
                )
            }
        }
    }
}

/**
 * Option model for [M3ConnectedButtonGroup].
 */
data class M3ConnectedOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val contentDescription: String? = null,
)

/**
 * Material 3 Expressive Connected Button Group (segmented toggle row):
 * - Outer ends are full pill (9999dp); inner shared edges tighten to 6dp.
 * - Selected segment smoothly morphs all 4 corners to full pill with spring physics
 *   and shifts to tonal `secondaryContainer`.
 */
@Composable
fun <T> M3ConnectedButtonGroup(
    options: List<M3ConnectedOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fillMaxWidth: Boolean = false,
    compact: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option.value == selected
            val isFirst = index == 0
            val isLast = index == options.lastIndex

            val startRadius by animateDpAsState(
                targetValue = if (isSelected || isFirst) 24.dp else ConnectedInnerCorner,
                animationSpec = M3Motion.SpatialFastDp,
                label = "connStartRadius$index",
            )
            val endRadius by animateDpAsState(
                targetValue = if (isSelected || isLast) 24.dp else ConnectedInnerCorner,
                animationSpec = M3Motion.SpatialFastDp,
                label = "connEndRadius$index",
            )
            val segmentShape = RoundedCornerShape(
                topStart = startRadius,
                bottomStart = startRadius,
                topEnd = endRadius,
                bottomEnd = endRadius,
            )

            val bgColor = when {
                !option.enabled -> cs.onSurface.copy(alpha = 0.08f)
                isSelected -> cs.secondaryContainer
                else -> cs.surfaceContainerHigh
            }
            val fgColor = when {
                !option.enabled -> cs.onSurface.copy(alpha = 0.38f)
                isSelected -> cs.onSecondaryContainer
                else -> cs.onSurfaceVariant
            }

            Surface(
                onClick = { onSelect(option.value) },
                enabled = option.enabled,
                shape = segmentShape,
                color = bgColor,
                contentColor = fgColor,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .then(if (fillMaxWidth) Modifier.weight(1f) else Modifier)
                    .then(
                        if (option.contentDescription != null) {
                            Modifier.semantics { contentDescription = option.contentDescription }
                        } else Modifier
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 12.dp else 16.dp,
                        vertical = 10.dp,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    if (option.icon != null) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                            modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                        )
                    }
                    Text(
                        text = option.label,
                        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Pure Material 3 Switch with expressive Check / Close icon inside the thumb.
 */
@Composable
fun M3ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    description: String? = null,
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val switchControl: @Composable () -> Unit = {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            thumbContent = {
                Icon(
                    imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = cs.onPrimary,
                checkedTrackColor = cs.primary,
                checkedIconColor = cs.primary,
                uncheckedThumbColor = cs.outline,
                uncheckedTrackColor = cs.surfaceContainerHighest,
                uncheckedBorderColor = cs.outline,
                uncheckedIconColor = cs.surfaceContainerLowest,
            ),
        )
    }

    if (label == null && description == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            switchControl()
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.38f),
                )
            }
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) cs.onSurfaceVariant else cs.onSurface.copy(alpha = 0.38f),
                )
            }
        }
        switchControl()
    }
}

/**
 * Tonal bento metric tile with organic mini badge and tabular-nums value.
 */
@Composable
fun M3StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
    icon: ImageVector? = null,
    shape: M3OrganicShape = M3OrganicShape.Cookie9,
    tone: M3BadgeTone = M3BadgeTone.Primary,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val contentBlock: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (icon != null) {
                    Spacer(Modifier.width(8.dp))
                    M3ShapeBadge(
                        shape = shape,
                        size = 32.dp,
                        tone = tone,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.tabularNums(),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sublabel != null) {
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = BentoTileShape,
            color = cs.surfaceContainerLow,
            tonalElevation = 0.dp,
        ) {
            contentBlock()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = BentoTileShape,
            color = cs.surfaceContainerLow,
            tonalElevation = 0.dp,
        ) {
            contentBlock()
        }
    }
}

/**
 * Expressive 28dp squircle container using pure tonal elevation stepping (zero heavy drop shadow).
 */
@Composable
fun M3SectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape: Shape = SectionCardShape,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = border,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = border,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}

/**
 * Crisp pill metadata/status badge with optional live pulse dot and tabular-nums.
 */
@Composable
fun M3PillBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: M3BadgeTone = M3BadgeTone.Primary,
    icon: ImageVector? = null,
    showPulseDot: Boolean = false,
    solid: Boolean = false,
    tabularNums: Boolean = true,
) {
    val (bgColor, fgColor) = resolveBadgeColors(tone = tone, solid = solid)
    val pulseAlpha = if (showPulseDot) rememberLiveDotAlpha().value else 1f

    Surface(
        modifier = modifier,
        shape = PillShape,
        color = bgColor,
        contentColor = fgColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showPulseDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(fgColor),
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.let {
                    if (tabularNums) it.tabularNums() else it
                }.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Expressive centered empty state featuring an organic animated badge, title, subtitle,
 * and optional pill CTA button.
 */
@Composable
fun M3EmptyState(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    shape: M3OrganicShape = M3OrganicShape.Cookie9,
    tone: M3BadgeTone = M3BadgeTone.Primary,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        M3ShapeBadge(
            shape = shape,
            morphTo = M3OrganicShape.Circle,
            size = 68.dp,
            tone = tone,
            animate = M3ShapeAnimation.Pulse,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        AnimatedVisibility(
            visible = actionLabel != null && onAction != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary,
                    ),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
