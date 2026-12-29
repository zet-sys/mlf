package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.PlayerProfile
import com.example.data.remote.StalkResponse

/**
 * Clean, dignified Material 3 Expressive player identity card with layered tonal depth,
 * crisp avatar framing, balanced metric tiles, and accessible 48dp controls.
 */
@Composable
fun PlayerIdentityHeroCard(
    response: StalkResponse,
    profile: PlayerProfile,
    fromLocalCache: Boolean,
    isFavorite: Boolean,
    showPlayerBio: Boolean,
    showLatencyBadge: Boolean,
    onToggleFavorite: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(28.dp)
    val flag = regionFlagEmoji(profile.regionCode)
    val seasonText = profile.seasonRanked?.takeIf { it.isNotBlank() }
        ?: profile.season?.takeIf { it.isNotBlank() }
    val hasBio = showPlayerBio && !profile.bio.isNullOrBlank()
    val avatarUrl = profile.avatar?.takeIf { it.isNotBlank() }
    var showAvatarPreview by remember { mutableStateOf(false) }

    if (showAvatarPreview && avatarUrl != null) {
        SaveableImagePreviewDialog(
            imageUrl = avatarUrl,
            title = "Avatar ${profile.nickname}",
            subtitle = "ID ${profile.id} (${profile.zone})",
            filePrefix = "avatar_${profile.nickname}_${profile.id}",
            shareText = "Avatar ${profile.nickname} (${profile.id} - ${profile.zone})\n$avatarUrl",
            onDismiss = { showAvatarPreview = false },
            onShowToast = onShowToast,
        )
    }

    Surface(
        shape = cardShape,
        color = cs.surfaceContainerHigh,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(
                width = 1.dp,
                color = cs.outlineVariant.copy(alpha = 0.45f),
                shape = cardShape,
            )
            .testTag("player_identity_card"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle geometric ambient glow derived strictly from active M3 palette
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            cs.primaryContainer.copy(alpha = 0.34f),
                            cs.surfaceContainerHigh,
                            cs.surfaceContainerLow,
                        ),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            cs.primary.copy(alpha = 0.14f),
                            cs.primary.copy(alpha = 0.0f),
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.08f),
                        radius = size.width * 0.62f,
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.08f),
                    radius = size.width * 0.62f,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Status & Season Top Bar
                if (profile.live || showLatencyBadge || seasonText != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            if (profile.live) {
                                Surface(
                                    shape = CircleShape,
                                    color = cs.primary,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(cs.onPrimary),
                                        )
                                        Text(
                                            text = "LIVE",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp,
                                            ),
                                            color = cs.onPrimary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            if (showLatencyBadge) {
                                Surface(
                                    shape = CircleShape,
                                    color = cs.surfaceContainerHighest.copy(alpha = 0.9f),
                                ) {
                                    Text(
                                        text = when {
                                            fromLocalCache -> "Snapshot"
                                            response.cached -> "Cached • ${formatDurationMs(response.ms)}"
                                            else -> formatDurationMs(response.ms)
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        if (seasonText != null) {
                            Surface(
                                shape = CircleShape,
                                color = cs.secondaryContainer,
                            ) {
                                Text(
                                    text = seasonText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = cs.onSecondaryContainer,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                // Main Player Identity Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(modifier = Modifier.size(80.dp)) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .border(
                                    width = 2.dp,
                                    color = cs.primary.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(24.dp),
                                )
                                .then(
                                    if (avatarUrl != null) {
                                        Modifier
                                            .clickable { showAvatarPreview = true }
                                            .testTag("hero_avatar_preview_button")
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            PlayerAvatar(
                                url = profile.avatar,
                                contentDescription = stringResource(R.string.cd_avatar),
                                modifier = Modifier.size(74.dp),
                                cornerRadiusDp = 20,
                            )
                        }
                        if (avatarUrl != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 3.dp, y = (-3).dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(cs.primary)
                                    .border(1.5.dp, cs.surfaceContainerHigh, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Simpan avatar",
                                    tint = cs.onPrimary,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        if (profile.verified) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 2.dp, y = 2.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(cs.surfaceContainerHigh)
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Terverifikasi",
                                    tint = cs.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = profile.nickname,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp,
                            ),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        // Clean single-line metadata summary
                        val metaLine = buildString {
                            append("Lv. ${profile.level}")
                            profile.region?.takeIf { it.isNotBlank() }?.let { region ->
                                append("  •  ")
                                if (flag.isNotBlank()) append("$flag ")
                                append(region)
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (profile.region.isNullOrBlank()) {
                                Text(
                                    text = metaLine,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            } else {
                                if (flag.isBlank()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                Text(
                                    text = metaLine,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        profile.squad?.takeIf { it.isNotBlank() }?.let { squad ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = squad,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Copyable ID chip with 48dp accessible touch target
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable {
                                    val idText = "${profile.id} (${profile.zone})"
                                    copyToClipboard(context, "player_id", idText)
                                    onShowToast("ID disalin: $idText")
                                }
                                .testTag("hero_copy_id_button"),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(cs.surfaceContainerHighest.copy(alpha = 0.85f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "ID",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp,
                                    ),
                                    color = cs.primary,
                                )
                                Text(
                                    text = "${profile.id} (${profile.zone})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = cs.onSurface,
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy),
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }

                // Optional Bio Quote
                if (hasBio) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.surfaceContainerLow.copy(alpha = 0.92f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hero_bio_inline"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .clip(CircleShape)
                                    .background(cs.primary),
                            )
                            Text(
                                text = "“${profile.bio}”",
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // 3-Column Metric Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IdentityMetricTile(
                        icon = Icons.Rounded.Shield,
                        value = formatCount(profile.heroes),
                        label = "Hero",
                        modifier = Modifier.weight(1f),
                    )
                    IdentityMetricTile(
                        icon = Icons.Rounded.Style,
                        value = formatCount(profile.skinsTotal),
                        label = "Skin",
                        modifier = Modifier.weight(1f),
                    )
                    IdentityMetricTile(
                        icon = Icons.Rounded.SportsEsports,
                        value = formatCompactCount(profile.matches),
                        label = "Match",
                        modifier = Modifier.weight(1f),
                    )
                }

                // Action Buttons Row (48dp height)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isFavorite) {
                        Button(
                            onClick = onToggleFavorite,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hero_favorite_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = stringResource(R.string.cd_favorite),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Difavoritkan",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onToggleFavorite,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = cs.surfaceContainerHighest,
                                contentColor = cs.onSurface,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hero_favorite_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Favorit",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            val summary = buildString {
                                appendLine("ZyeGram Tools • ${profile.nickname}")
                                appendLine("ID: ${profile.id} (${profile.zone})")
                                appendLine("Rank: ${profile.rank ?: "-"} | Tertinggi: ${profile.highestRank ?: "-"}")
                                appendLine("Hero: ${profile.heroes} | Skin: ${profile.skinsTotal} | Match: ${formatCount(profile.matches)}")
                                response.collector?.name?.takeIf { it.isNotBlank() }?.let { cName ->
                                    appendLine("Kolektor: $cName (Lv.${response.collector.level} • ${formatCount(response.collector.points)} poin)")
                                }
                                if (!profile.squad.isNullOrBlank()) appendLine("Squad: ${profile.squad}")
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, summary)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Bagikan Profil"))
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_share_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Bagikan",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IdentityMetricTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainerLow.copy(alpha = 0.94f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = cs.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
