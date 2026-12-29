package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.delay

/**
 * LiquidNavigationBar — navigasi bawah "Liquid Glass" interaktif penuh,
 * bergaya iOS 26 / VisionOS.
 *
 * Menggantikan [androidx.compose.material3.ShortNavigationBar] bawaan.
 * Tanpa dependensi baru — semua efek dibuat dari Compose standar.
 *
 * Yang membuatnya terasa seperti Liquid Glass Apple, bukan sekadar
 * bar translusen:
 *
 *  - **Kaca dengan kedalaman (VisionOS):** pil kaca berlapis — halo
 *    warna primer di belakang, gradasi highlight di atas, border
 *    putih tipis, plus fringe kromatik halus (garis cyan/magenta
 *    alpha rendah di tepi) yang meniru pembiasan cahaya di tepi lensa.
 *  - **Geser antar tab (scrub):** seret jari menyamping di atas bar,
 *    indikator cair mengikuti jari secara langsung (dengan lag
 *    spring khas cairan), tab berpindah saat jari melewati batas
 *    tab, lengkap dengan getar haptic tiap pindah tab. Lepas jari,
 *    indikator membal ke posisi tab dengan spring.
 *  - **Magnifikasi ala Dock:** ikon di dekat jari membesar, makin
 *    jauh makin kecil — seperti Dock macOS / VisionOS.
 *  - **Tekan & tahan (long-press):** tahan sebuah tab, muncul gelembung
 *    kaca di atas bar berisi ikon + nama tab, dengan getar haptic.
 *  - **Indikator cair:** pil primer meluncur dengan spring bouncy
 *    (overshoot), squash & stretch — memanjang saat bergerak, sudutnya
 *    ikut menumpul, lalu kembali membulat saat tiba.
 *  - **Specular highlight yang hidup:** kilau putih di atas kaca
 *    mengikuti posisi jari / tab aktif, dan bar sedikit membesar
 *    + bayangannya naik saat sedang diinteraksi.
 *
 * Catatan jujur soal batas: blur latar belakang *asli* (backdrop blur
 * — memburamkan konten di balik kaca) tidak didukung langsung oleh
 * Compose, jadi efek kaca di sini didapat dari translusensi +
 * highlight + border + halo, pendekatan standar di Android. Di
 * Android 12+ tampilannya paling bagus karena kompositor sistem ikut
 * menghaluskan lapisan translusen.
 */
data class LiquidNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val onClick: () -> Unit,
)

private val liquidSpring = spring<Dp>(
    dampingRatio = 0.65f, // < 1 = overshoot, terasa "cair"/kenyal
    stiffness = Spring.StiffnessMediumLow,
)

private val floatSpring = spring<Float>(
    dampingRatio = 0.65f,
    stiffness = Spring.StiffnessMediumLow,
)

@Composable
private fun liquidGlassBrush(): Brush {
    val surface = MaterialTheme.colorScheme.surfaceContainer
    return Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.32f),
            surface.copy(alpha = 0.55f),
            surface.copy(alpha = 0.80f),
        ),
    )
}

@Composable
private fun liquidIndicatorBrush(): Brush {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    return Brush.horizontalGradient(listOf(primary, primaryContainer, primary))
}

@Composable
private fun liquidHighlightBrush(): Brush = Brush.radialGradient(
    listOf(
        Color.White.copy(alpha = 0.38f),
        Color.White.copy(alpha = 0.08f),
        Color.Transparent,
    ),
)

@Composable
fun LiquidNavigationBar(
    items: List<LiquidNavItem>,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)
    val barShape = RoundedCornerShape(36.dp)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    // ── State interaktif ──────────────────────────────────────────
    var isDragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableStateOf<Float?>(null) }
    var bubbleIndex by remember { mutableStateOf<Int?>(null) }
    val itemCenters = remember { mutableStateMapOf<Int, Float>() }

    LaunchedEffect(bubbleIndex) {
        if (bubbleIndex != null) {
            delay(1600)
            bubbleIndex = null
        }
    }

    val interacting = isDragging || bubbleIndex != null
    val barScale by animateFloatAsState(
        targetValue = if (interacting) 1.02f else 1f,
        animationSpec = floatSpring,
        label = "liquid_bar_scale",
    )
    val barElevation by animateDpAsState(
        targetValue = if (interacting) 20.dp else 12.dp,
        animationSpec = liquidSpring,
        label = "liquid_bar_elevation",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_navigation_bar"),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
        ) {
            val itemWidth = maxWidth / items.size
            val itemWidthPx = with(density) { itemWidth.toPx() }
            val maxWidthPx = with(density) { maxWidth.toPx() }
            val indicatorWidth = itemWidth - 16.dp
            val indicatorWidthPx = with(density) { indicatorWidth.toPx() }
            val selectedOffset = itemWidth * selectedIndex + 8.dp

            // Target indikator: mengikuti jari saat drag, membal ke tab saat lepas.
            val dragTargetOffset = dragX?.let { x ->
                (x - indicatorWidthPx / 2f)
                    .coerceIn(0f, (maxWidthPx - indicatorWidthPx).coerceAtLeast(0f))
                    .let { with(density) { it.toDp() } }
            }
            val targetOffset = dragTargetOffset ?: selectedOffset

            val offset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = liquidSpring,
                label = "liquid_indicator_offset",
            )
            val distance = abs((targetOffset - offset).value)
            val stretch = 1f + 0.22f * min(1f, distance / 120f)
            val indicatorCorner = 24.dp - (6.dp * min(1f, (stretch - 1f) / 0.22f))
            val offsetPx = with(density) { offset.toPx() }

            // Kilau specular: mengikuti jari, atau tab aktif saat diam.
            val highlightCenterPx = dragX
                ?: itemCenters[selectedIndex]
                ?: (selectedIndex * itemWidthPx + itemWidthPx / 2f)
            val highlightOffsetPx = (highlightCenterPx - with(density) { 70.dp.toPx() })
                .coerceIn(-40f, maxWidthPx - 100f)

            // Halo kedalaman ala VisionOS di belakang bar.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .graphicsLayer { scaleX = 1.04f; scaleY = 1.18f; translationY = 6f }
                    .clip(barShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            // Latar kaca (di bawah indikator & ikon).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .graphicsLayer { scaleX = barScale; scaleY = barScale }
                    .shadow(barElevation, barShape)
                    .clip(barShape)
                    .background(liquidGlassBrush())
                    .border(1.dp, Color.White.copy(alpha = 0.22f), barShape),
            )

            // Fringe kromatik: garis tepi cyan/magenta 1dp — kesan bias lensa.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .offset { IntOffset(-1, -1) }
                    .clip(barShape)
                    .border(1.dp, Color.Cyan.copy(alpha = 0.10f), barShape),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .offset { IntOffset(1, 1) }
                    .clip(barShape)
                    .border(1.dp, Color.Magenta.copy(alpha = 0.10f), barShape),
            )

            // Kilau specular yang bergerak mengikuti jari.
            Box(
                modifier = Modifier
                    .offset { IntOffset(highlightOffsetPx.toInt(), 0) }
                    .size(140.dp, 72.dp)
                    .clip(barShape)
                    .background(liquidHighlightBrush()),
            )

            // Pil indikator cair.
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetPx.toInt(), 0) }
                    .padding(top = 12.dp)
                    .graphicsLayer {
                        scaleX = stretch
                        scaleY = 1f - 0.12f * (stretch - 1f)
                    }
                    .size(width = indicatorWidth, height = 48.dp)
                    .shadow(8.dp, RoundedCornerShape(indicatorCorner))
                    .clip(RoundedCornerShape(indicatorCorner))
                    .background(liquidIndicatorBrush()),
            )

            // Item + deteksi drag (scrub) di seluruh bar.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .pointerInput(items.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { start ->
                                isDragging = true
                                dragX = start.x
                            },
                            onDragEnd = {
                                isDragging = false
                                dragX = null
                            },
                            onDragCancel = {
                                isDragging = false
                                dragX = null
                            },
                            onHorizontalDrag = { change, _ ->
                                dragX = change.position.x
                                val idx = (change.position.x / itemWidthPx)
                                    .toInt()
                                    .coerceIn(0, items.lastIndex)
                                if (idx != selectedIndex) {
                                    items[idx].onClick()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                        )
                    },
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { idx, item ->
                    val center = itemCenters[idx]
                    // Magnifikasi ala Dock: ikon dekat jari membesar.
                    val magnify = if (dragX != null && center != null) {
                        1f + 0.28f * (1f - min(1f, abs(center - dragX!!) / (itemWidthPx * 1.1f)))
                    } else {
                        1f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .onGloballyPositioned { coords ->
                                itemCenters[idx] =
                                    coords.positionInParent().x + coords.size.width / 2f
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        LiquidNavItemContent(
                            item = item,
                            magnifyScale = magnify,
                            modifier = Modifier.fillMaxSize(),
                            onLongClick = {
                                bubbleIndex = idx
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                        )
                    }
                }
            }

            // Gelembung kaca saat long-press: ikon + nama tab di atas bar.
            AnimatedVisibility(
                visible = bubbleIndex != null,
                enter = fadeIn() + scaleIn(
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    initialScale = 0.7f,
                ),
                exit = fadeOut() + scaleOut(targetScale = 0.7f),
                modifier = Modifier.align(Alignment.TopStart),
            ) {
                bubbleIndex?.let { idx ->
                    val item = items[idx]
                    val center = itemCenters[idx]
                        ?: (idx * itemWidthPx + itemWidthPx / 2f)
                    val bubbleWidthPx = with(density) { 132.dp.toPx() }
                    // Gelembung melayang 52dp di atas bar (menggambar di luar
                    // batas bar — BoxWithConstraints tidak meng-clip anaknya).
                    val bubbleOffsetYPx = with(density) { (-52).dp.toPx().toInt() }
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (center - bubbleWidthPx / 2f).toInt()
                                        .coerceIn(0, (maxWidthPx - bubbleWidthPx).toInt().coerceAtLeast(0)),
                                    bubbleOffsetYPx,
                                )
                            }
                            .size(width = 132.dp, height = 44.dp)
                            .shadow(10.dp, RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp))
                            .background(liquidGlassBrush())
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = item.selectedIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = item.label,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                autoSize = TextAutoSize.StepBased(
                                    minFontSize = 8.sp,
                                    maxFontSize = 13.sp,
                                    stepSize = 0.5.sp,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidNavItemContent(
    item: LiquidNavItem,
    magnifyScale: Float = 1f,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.92f
            item.selected -> 1.08f
            else -> 1f
        } * magnifyScale,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "liquid_item_scale",
    )
    val iconColor by animateColorAsState(
        targetValue = if (item.selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "liquid_icon_color",
    )
    val labelColor by animateColorAsState(
        targetValue = if (item.selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "liquid_label_color",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 28.dp),
                role = Role.Tab,
                onLongClick = onLongClick,
                onClick = item.onClick,
            )
            .testTag(item.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        )
        Text(
            text = item.label,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 6.sp,
                maxFontSize = 11.sp,
                stepSize = 0.5.sp,
            ),
        )
    }
}

/**
 * LiquidNavigationRail — versi vertikal untuk layar lebar (tablet/foldable),
 * menggantikan [androidx.compose.material3.NavigationRail] bawaan.
 * Interaksi yang sama: geser vertikal (scrub), magnifikasi, long-press,
 * dan indikator cair yang meluncur ke atas/bawah.
 */
@Composable
fun LiquidNavigationRail(
    items: List<LiquidNavItem>,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)
    val railShape = RoundedCornerShape(36.dp)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var isDragging by remember { mutableStateOf(false) }
    var dragY by remember { mutableStateOf<Float?>(null) }
    var bubbleIndex by remember { mutableStateOf<Int?>(null) }
    val itemCenters = remember { mutableStateMapOf<Int, Float>() }

    LaunchedEffect(bubbleIndex) {
        if (bubbleIndex != null) {
            delay(1600)
            bubbleIndex = null
        }
    }

    val interacting = isDragging || bubbleIndex != null
    val barScale by animateFloatAsState(
        targetValue = if (interacting) 1.02f else 1f,
        animationSpec = floatSpring,
        label = "liquid_rail_scale",
    )
    val barElevation by animateDpAsState(
        targetValue = if (interacting) 20.dp else 12.dp,
        animationSpec = liquidSpring,
        label = "liquid_rail_elevation",
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxHeight(),
        ) {
            val itemHeight = maxHeight / items.size
            val itemHeightPx = with(density) { itemHeight.toPx() }
            val maxHeightPx = with(density) { maxHeight.toPx() }
            val indicatorHeight = itemHeight - 16.dp
            val indicatorHeightPx = with(density) { indicatorHeight.toPx() }
            val selectedOffset = itemHeight * selectedIndex + 8.dp

            val dragTargetOffset = dragY?.let { y ->
                (y - indicatorHeightPx / 2f)
                    .coerceIn(0f, (maxHeightPx - indicatorHeightPx).coerceAtLeast(0f))
                    .let { with(density) { it.toDp() } }
            }
            val targetOffset = dragTargetOffset ?: selectedOffset

            val offset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = liquidSpring,
                label = "liquid_rail_offset",
            )
            val distance = abs((targetOffset - offset).value)
            val stretch = 1f + 0.22f * min(1f, distance / 120f)
            val indicatorCorner = 28.dp - (7.dp * min(1f, (stretch - 1f) / 0.22f))
            val offsetPx = with(density) { offset.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(76.dp)
                    .graphicsLayer { scaleX = 1.18f; scaleY = 1.04f; translationX = -6f }
                    .clip(railShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(76.dp)
                    .graphicsLayer { scaleX = barScale; scaleY = barScale }
                    .shadow(barElevation, railShape)
                    .clip(railShape)
                    .background(liquidGlassBrush())
                    .border(1.dp, Color.White.copy(alpha = 0.22f), railShape),
            )

            Box(
                modifier = Modifier
                    .offset { IntOffset(0, offsetPx.toInt()) }
                    .padding(start = 10.dp)
                    .graphicsLayer {
                        scaleY = stretch
                        scaleX = 1f - 0.12f * (stretch - 1f)
                    }
                    .size(width = 56.dp, height = indicatorHeight)
                    .shadow(8.dp, RoundedCornerShape(indicatorCorner))
                    .clip(RoundedCornerShape(indicatorCorner))
                    .background(liquidIndicatorBrush()),
            )

            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(76.dp)
                    .pointerInput(items.size) {
                        detectVerticalDragGestures(
                            onDragStart = { start ->
                                isDragging = true
                                dragY = start.y
                            },
                            onDragEnd = {
                                isDragging = false
                                dragY = null
                            },
                            onDragCancel = {
                                isDragging = false
                                dragY = null
                            },
                            onVerticalDrag = { change, _ ->
                                dragY = change.position.y
                                val idx = (change.position.y / itemHeightPx)
                                    .toInt()
                                    .coerceIn(0, items.lastIndex)
                                if (idx != selectedIndex) {
                                    items[idx].onClick()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                        )
                    },
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items.forEachIndexed { idx, item ->
                    val center = itemCenters[idx]
                    val magnify = if (dragY != null && center != null) {
                        1f + 0.28f * (1f - min(1f, abs(center - dragY!!) / (itemHeightPx * 1.1f)))
                    } else {
                        1f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .onGloballyPositioned { coords ->
                                itemCenters[idx] =
                                    coords.positionInParent().y + coords.size.height / 2f
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        LiquidNavItemContent(
                            item = item,
                            magnifyScale = magnify,
                            modifier = Modifier.fillMaxSize(),
                            onLongClick = {
                                bubbleIndex = idx
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                        )
                    }
                }
            }
        }
    }
}
